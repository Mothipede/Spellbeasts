package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.hammer.AnvilRules;
import dev.spellbeasts.rune.Runes;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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
    /** The enchantment that this combination may take a level past its limit. */
    @Unique
    private @Nullable Holder<Enchantment> spellbeasts$pastLimit;

    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    @Inject(method = "createResult", at = @At("HEAD"))
    private void spellbeasts$findPastLimit(CallbackInfo info) {
        spellbeasts$pastLimit = AnvilRules.pastLimit(inputSlots.getItem(0), inputSlots.getItem(1));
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

    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int spellbeasts$raiseLimit(int limit, @Local Enchantment enchantment) {
        return spellbeasts$pastLimit != null && spellbeasts$pastLimit.value() == enchantment ? limit + 1 : limit;
    }

    /** The third 40 in the method is the one that takes the result away. The others price stacks and cap renaming. */
    @ModifyExpressionValue(method = "createResult", at = @At(value = "CONSTANT", args = "intValue=40", ordinal = 2))
    private int spellbeasts$costLimit(int limit) {
        return AnvilRules.costLimit(inputSlots.getItem(0));
    }

    /** Before the result is shown to anyone: takes it away if making it would destroy something. */
    @Inject(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AnvilMenu;broadcastChanges()V"))
    private void spellbeasts$refuse(CallbackInfo info) {
        if (AnvilRules.refusal(inputSlots.getItem(0), inputSlots.getItem(1), player.hasInfiniteMaterials()) != null) {
            resultSlots.setItem(0, ItemStack.EMPTY);
            cost.set(0);
        }
    }
}
