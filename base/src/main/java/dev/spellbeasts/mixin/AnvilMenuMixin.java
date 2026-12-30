package dev.spellbeasts.mixin;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.Runes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow
    @Final
    private DataSlot cost;
    /** How many of the second item are used up. */
    @Shadow
    private int repairItemCountCost;

    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    /** A rune on an item: a fixed price, whatever is on the item, and nothing that makes later repairs dearer. */
    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$applyRune(CallbackInfo info) {
        ItemStack runed = Runes.onAnvil(inputSlots.getItem(0), inputSlots.getItem(1));
        if (runed != null) {
            resultSlots.setItem(0, runed);
            // Without a price the game doesn't hand it out.
            cost.set(runed.isEmpty() ? 0 : SpellbeastsConfig.get().runeCost);
            repairItemCountCost = 1;
            broadcastChanges();
            info.cancel();
        }
    }
}
