package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.hammer.AnvilRules;
import dev.spellbeasts.runesilver.Runesilver;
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

    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    /** Lets improved anvils go one past the limit, and keeps the higher levels of runesilver. */
    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int spellbeasts$raiseLimit(int limit, @Local(ordinal = 0) Holder<Enchantment> enchantment) {
        return AnvilRules.limit(inputSlots.getItem(0), inputSlots.getItem(1), enchantment, limit);
    }

    /** On runesilver, enchantments that clash go together. */
    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;areCompatible(Lnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)Z"))
    private boolean spellbeasts$mix(Holder<Enchantment> one, Holder<Enchantment> other, Operation<Boolean> original) {
        return original.call(one, other) || Runesilver.mixes(inputSlots.getItem(0), one, other);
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
