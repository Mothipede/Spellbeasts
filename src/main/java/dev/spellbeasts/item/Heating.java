package dev.spellbeasts.item;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.journal.JournalKeeper;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** How items get red hot and cool down again. What a hot item does to its victim is in {@code PowerEvents}. */
public final class Heating {
    /** Every how many seconds rain takes heat away, and how much. Seldom, because each change makes the hand bob. */
    private static final int RAIN_INTERVAL = 5;
    private static final int RAIN_TAKES = 30 * 20;

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, level, hand));
        // Lava alone isn't a block that can be clicked, so then the game only reports the use of the item.
        UseItemCallback.EVENT.register(Heating::use);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) {
                boolean rainCounts = server.getTickCount() / 20 % RAIN_INTERVAL == 0;
                server.getPlayerList().getPlayers().forEach(player -> cool(player, rainCounts));
            }
        });
    }

    /** Sneaking and using an item on something hot heats it. */
    private static InteractionResult use(Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!SpellbeastsConfig.isExtended() || !player.isSecondaryUseActive() || player.isSpectator() || !BeastItems.canHold(stack)) {
            return InteractionResult.PASS;
        }
        BlockHitResult fire = fireAhead(player);
        if (fire == null) {
            return InteractionResult.PASS;
        }
        // The game repeats this while the button is held; once a second is enough.
        if (level instanceof ServerLevel server
                && BeastItems.heatLeft(stack, level) < SpellbeastsConfig.get().heatSeconds * 20 - 20) {
            BeastItems.heat(stack, level);
            Vec3 at = fire.getLocation();
            server.playSound(null, at.x, at.y, at.z, ModSounds.ITEM_HEAT, SoundSource.PLAYERS, 1, 1);
            server.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0);
            JournalKeeper.heated((ServerPlayer) player);
        }
        return InteractionResult.SUCCESS;
    }

    /** The spot the player looks at if something there is hot enough to heat an item, or null. */
    public static @Nullable BlockHitResult fireAhead(Player player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult look = player.level().clip(new ClipContext(eye,
                eye.add(player.getLookAngle().scale(player.blockInteractionRange())),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        return isHeatSource(player.level().getBlockState(look.getBlockPos())) ? look : null;
    }

    private static boolean isHeatSource(BlockState state) {
        return CampfireBlock.isLitCampfire(state) || state.getBlock() instanceof BaseFireBlock
                || state.is(Blocks.LAVA_CAULDRON) || state.getFluidState().is(FluidTags.LAVA);
    }

    /** Once a second for each player: water cools everything they carry, rain slowly, and time does in the end. */
    static void cool(ServerPlayer player, boolean rainCounts) {
        ServerLevel level = player.level();
        boolean inWater = player.isInWater();
        boolean inRain = rainCounts && !inWater && player.isInWaterOrRain();
        boolean wentCold = false;
        for (ItemStack stack : player.getInventory()) {
            if (!stack.has(ModComponents.HEAT)) {
                continue;
            }
            if (inWater || !BeastItems.isHot(stack, level)) {
                BeastItems.quench(stack);
                wentCold = true;
            } else if (inRain) {
                wentCold |= BeastItems.coolBy(stack, level, RAIN_TAKES);
            }
        }
        if (wentCold) {
            hiss(player);
        }
    }

    /** Everything that the player carries goes cold at once. */
    public static void quenchAll(ServerPlayer player) {
        boolean wentCold = false;
        for (ItemStack stack : player.getInventory()) {
            if (stack.has(ModComponents.HEAT)) {
                BeastItems.quench(stack);
                wentCold = true;
            }
        }
        if (wentCold) {
            hiss(player);
        }
    }

    private static void hiss(ServerPlayer player) {
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), ModSounds.ITEM_QUENCH, SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.6), player.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
    }

    private Heating() {
    }
}
