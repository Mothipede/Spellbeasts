package dev.spellbeasts.bestiary;

import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.mixin.ItemFrameAccessor;
import java.util.Set;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import org.jspecify.annotations.Nullable;

/**
 * A loose page that an Archivist wrote. Whoever takes it has it in their {@link Bestiary}, and the page is used up. Which one it is
 * shows only then: always the next that this player doesn't have, so that nobody finds the same one twice.
 */
public final class LorePageItem extends Item {
    /** How many different ones there are. Their texts are {@code spellbeasts.lore.<number>}. */
    public static final int PAGES = 4;
    public static final Item ITEM = ModItems.register("lore_page", LorePageItem::new, new Item.Properties().stacksTo(16));

    private LorePageItem(Properties properties) {
        super(properties);
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> output.accept(ITEM));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player.isSpectator() || !(entity instanceof ItemFrame desk) || !desk.isInvisible() || !desk.getItem().is(ITEM)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer reader && addTo(reader)) {
                desk.discard();
            }
            return InteractionResult.SUCCESS;
        });
    }

    /** Lays one flat on top of this block, until somebody takes it. An invisible item frame holds it there. */
    public static void lie(WorldGenLevel level, BlockPos desk, int turn) {
        ItemFrame page = new ItemFrame(level.getLevel(), desk.above(), Direction.UP);
        page.setInvisible(true);
        ((ItemFrameAccessor) page).spellbeasts$setFixed(true);
        page.setItem(new ItemStack(ITEM), false);
        page.setRotation(turn);
        level.addFreshEntity(page);
    }

    /** However it got there: thrown by a friend, or from the creative inventory. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof ServerPlayer player && next(player) <= PAGES && addTo(player)) {
            stack.shrink(1);
        }
    }

    /** @return false if the player has all of them already, and is told so */
    private static boolean addTo(ServerPlayer player) {
        int page = next(player);
        if (page > PAGES) {
            player.sendOverlayMessage(Component.translatable("spellbeasts.lore.all"));
            return false;
        }
        Bestiary.note(player, Set.of(Bestiary.lorePage(page)));
        player.sendOverlayMessage(Component.translatable("spellbeasts.lore.found", page, PAGES, Component.translatable("spellbeasts.lore." + page + ".title")));
        return true;
    }

    /** The number of the first page that the player doesn't have, or one more than there are. */
    private static int next(ServerPlayer player) {
        int page = 1;
        while (page <= PAGES && Bestiary.of(player).knows(Bestiary.lorePage(page))) {
            page++;
        }
        return page;
    }
}
