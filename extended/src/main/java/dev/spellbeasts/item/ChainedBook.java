package dev.spellbeasts.item;

import dev.spellbeasts.beast.ThrownChainedBook;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * An empty book. Thrown at a weak beast it becomes a {@link BeastBook}. Taken out of play on 1 January 2027: it has no recipe and is in
 * no chest, and only {@code /give} still has it. To bring it back, take back the commit that says so.
 */
public final class ChainedBook extends Item {
    ChainedBook(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack books = player.getItemInHand(hand);
        level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5F, 0.6F);
        if (level instanceof ServerLevel server) {
            Projectile.spawnProjectileFromRotation(ThrownChainedBook::new, server, books, player, 0, 1.5F, 1);
        }
        books.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
                                TooltipFlag flag) {
        lines.accept(Component.translatable("spellbeasts.tooltip.chained_book").withStyle(ChatFormatting.GRAY));
    }
}
