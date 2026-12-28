package dev.spellbeasts.hammer;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** A boss's hammer. One blow on an anvil, smithing table, enchanting table or grindstone improves all of that kind. */
public final class HammerItem extends Item {
    /** Whether one blow raises all four kinds, as Hundredhide's hammer does. */
    private final boolean raisesAll;

    HammerItem(Properties properties, boolean raisesAll) {
        super(properties);
        this.raisesAll = raisesAll;
    }

    /** Called before the block gets the click, because it would open its screen instead. */
    static InteractionResult strike(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        TieredBlock struck = TieredBlock.of(level.getBlockState(hit.getBlockPos()));
        if (!(stack.getItem() instanceof HammerItem hammer) || struck == null || player.isSpectator() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            hammer.strike(player, serverLevel, stack, struck, hit.getBlockPos());
        }
        return InteractionResult.SUCCESS;
    }

    private void strike(Player player, ServerLevel level, ItemStack stack, TieredBlock struck, BlockPos pos) {
        List<TieredBlock> rising = (raisesAll ? Arrays.stream(TieredBlock.values()) : Arrays.stream(new TieredBlock[]{struck}))
                .filter(kind -> kind.tier() < TieredBlock.MAX_TIER).toList();
        if (rising.isEmpty()) {
            player.sendOverlayMessage(Component.translatable(raisesAll ? "spellbeasts.hammer.all_finished" : "spellbeasts.hammer.finished"));
            return;
        }
        PlayerList everyone = level.getServer().getPlayerList();
        everyone.broadcastSystemMessage(Component.translatable("spellbeasts.hammer.struck", player.getDisplayName(), stack.getDisplayName())
                .withStyle(ChatFormatting.GOLD), false);
        for (TieredBlock kind : rising) {
            int tier = kind.tier() + 1;
            BlockTiers.set(level.getServer(), kind, tier);
            everyone.broadcastSystemMessage(Component.translatable("spellbeasts.hammer.raised", kind.title(tier), kind.effect(tier)), false);
        }
        stack.consume(1, player);
        level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 30, 0.3, 0.1, 0.3, 0.3);
        everyone.getPlayers().forEach(HammerItem::ring);
    }

    /** Lets this player hear the blow, wherever they are. */
    private static void ring(ServerPlayer player) {
        Holder<SoundEvent> sound = Holder.direct(SoundEvents.ANVIL_USE);
        player.connection.send(new ClientboundSoundPacket(sound, SoundSource.BLOCKS, player.getX(), player.getY(), player.getZ(),
                1, 0.5F, player.getRandom().nextLong()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable(raisesAll ? "spellbeasts.hammer.use_all" : "spellbeasts.hammer.use").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("spellbeasts.hammer.for_everyone").withStyle(ChatFormatting.GRAY));
        for (TieredBlock kind : TieredBlock.values()) {
            int tier = kind.tier();
            lines.accept(kind.title(tier).copy().withStyle(ChatFormatting.YELLOW));
            Component next = tier < TieredBlock.MAX_TIER
                    ? Component.translatable("spellbeasts.hammer.next", kind.shortEffect(tier + 1))
                    : Component.translatable("spellbeasts.hammer.done");
            lines.accept(Component.literal(" ").append(next).withStyle(ChatFormatting.GRAY));
        }
    }
}
