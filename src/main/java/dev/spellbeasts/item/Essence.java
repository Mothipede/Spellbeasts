package dev.spellbeasts.item;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.journal.JournalKeeper;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** What a cold kill leaves of a beast. Click it onto an item with the same beast in it to raise that beast's level. */
public final class Essence extends Item {
    /** The cost of level II, III, IV and V. */
    private static final int[] COST = {4, 8, 14, 22};

    Essence(Properties properties) {
        super(properties);
    }

    public static ItemStack of(BeastType<?> type, int count) {
        ItemStack stack = new ItemStack(ModItems.BEAST_ESSENCE, count);
        stack.set(ModComponents.ESSENCE_OF, type.id());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, type.itemTint());
        return stack;
    }

    /** Whether this is essence of this beast. */
    public static boolean isOf(ItemStack stack, BeastType<?> type) {
        return type.id().equals(stack.get(ModComponents.ESSENCE_OF));
    }

    @Override
    public Component getName(ItemStack stack) {
        Identifier id = stack.get(ModComponents.ESSENCE_OF);
        BeastType<?> type = id == null ? null : BeastTypes.get(id);
        return type == null ? super.getName(stack) : Component.translatable("item.spellbeasts.beast_essence.of", type.displayName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
                                TooltipFlag flag) {
        lines.accept(Component.translatable("spellbeasts.tooltip.essence", COST[0], COST[1], COST[2], COST[3])
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack essence, Slot slot, ClickAction click, Player player) {
        Identifier id = essence.get(ModComponents.ESSENCE_OF);
        ItemStack holder = slot.getItem();
        BoundBeast beast = id == null ? null : BeastItems.get(holder, id);
        // Books are left out: a beast there isn't yours to wear yet.
        if (click != ClickAction.PRIMARY || beast == null || !BeastItems.canHold(holder) || !slot.allowModification(player)
                || beast.elder() || beast.level() >= BoundBeast.MAX_MERGED_LEVEL) {
            return false;
        }
        int cost = COST[beast.level() - 1];
        if (essence.getCount() < cost) {
            return false;
        }
        essence.shrink(cost);
        BoundBeast grown = new BoundBeast(beast.type(), beast.level() + 1, false);
        BeastItems.put(holder, grown);
        slot.setChanged();
        player.playSound(SoundEvents.GENERIC_EAT.value(), 0.6F, 1.4F);
        player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1);
        if (player instanceof ServerPlayer serverPlayer) {
            JournalKeeper.fed(serverPlayer, holder, grown);
        }
        return true;
    }
}
