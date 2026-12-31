package dev.spellbeasts.bestiary;

import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The book that shows the {@link Bestiary} of whoever reads it. The client opens the screen by itself. Used on a player, it shares. */
public final class BestiaryItem extends Item {
    public static final Item ITEM = ModItems.register("bestiary", BestiaryItem::new, new Item.Properties().stacksTo(1));

    private BestiaryItem(Properties properties) {
        super(properties);
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> output.prepend(ITEM));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer from && target instanceof ServerPlayer to) {
            Bestiary.share(from, to);
        }
        return InteractionResult.SUCCESS;
    }
}
