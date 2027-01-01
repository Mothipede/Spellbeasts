package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnFluidBlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** While a boss is awake, nobody can break or place blocks in its arena. Only the switches of its trick can be used. */
public final class ArenaRules {
    /** Blocks that players may use during a fight. Only their {@code useWithoutItem} is called. */
    private static final TagKey<Block> SWITCHES = TagKey.create(Registries.BLOCK, Spellbeasts.id("arena_switches"));

    static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) ->
                isProtected(level, pos) ? refuse(player) : InteractionResult.PASS);
        // Also asked for blocks that a power breaks.
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !isProtected(level, pos));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (!isProtected(level, pos) && !isProtected(level, pos.relative(hit.getDirection()))) {
                return InteractionResult.PASS;
            }
            BlockState state = level.getBlockState(pos);
            // The game asks again for the other hand if nothing came of the first, as with a sneaking player.
            // Used from here, and never the item in the hand: a block would be placed when the switch doesn't react.
            boolean reacts = hand == InteractionHand.MAIN_HAND && state.is(SWITCHES) && !player.isSpectator() && state.useWithoutItem(level, player, hit).consumesAction();
            showHand(player);
            return reacts ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        });
        // These look for their own place, so the game doesn't report a block for them.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            boolean places = stack.getItem() instanceof BucketItem || stack.getItem() instanceof PlaceOnFluidBlockItem
                    || stack.getItem() instanceof BoatItem;
            return places && (isProtected(level, player.blockPosition()) || looksAtProtected(player)) ? refuse(player) : InteractionResult.PASS;
        });
        // In singleplayer the next world must not know the arenas of the last one.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ArenaLecternBlockEntity.AWAKE.clear());
    }

    /** Whether a bucket would be emptied into an arena, for example through the bars from outside. */
    private static boolean looksAtProtected(Player player) {
        // Aimed as the bucket does it. Player.pick follows the head, which on the server turns a tick later.
        Vec3 eye = player.getEyePosition();
        Vec3 reach = eye.add(Player.calculateViewVector(player.getXRot(), player.getYRot()).scale(player.blockInteractionRange()));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, reach, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return isProtected(player.level(), hit.getBlockPos()) || isProtected(player.level(), hit.getBlockPos().relative(hit.getDirection()));
    }

    private static boolean isProtected(Level level, BlockPos pos) {
        // Clients aren't told which boss is awake. The server corrects what they show.
        return !level.isClientSide() && ArenaLecternBlockEntity.AWAKE.stream()
                .anyMatch(lectern -> lectern.getLevel() == level && lectern.arena().owns(pos));
    }

    /** Takes the blocks of arenas whose boss is awake out of the list of what an explosion destroys. */
    public static void spare(Level level, List<BlockPos> exploded) {
        exploded.removeIf(pos -> isProtected(level, pos));
    }

    private static InteractionResult refuse(Player player) {
        showHand(player);
        return InteractionResult.FAIL;
    }

    /** The client may have placed the block already, and has to be shown that it is still in the hand. */
    private static void showHand(Player player) {
        player.containerMenu.sendAllDataToRemote();
    }

    private ArenaRules() {
    }
}
