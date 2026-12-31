package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.Breakout;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.power.PowerEvents;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    /** In the colosseum no item does anything to a block. Eating, drawing a bow and raising a shield still work, because they come after this. */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$placeNothingInColosseum(UseOnContext context, CallbackInfoReturnable<InteractionResult> info) {
        if (context.getPlayer() != null && ColosseumModule.isUntouchable(context.getLevel(), context.getPlayer())) {
            info.setReturnValue(InteractionResult.PASS);
        }
    }

    /** Lets beasts save durability, after Unbreaking has had its say. */
    @ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
    private int spellbeasts$onDurabilityLoss(int amount) {
        return amount > 0 ? PowerEvents.onDurabilityLoss((ItemStack) (Object) this, amount) : amount;
    }

    /** The item has just broken. An Anvilback in it would have prevented that. */
    @Inject(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void spellbeasts$onBreak(int damage, @Nullable ServerPlayer player, Consumer<ItemStack> onBreak, CallbackInfo info) {
        if (player != null) {
            Breakout.onItemBreak(player, (ItemStack) (Object) this);
        }
    }

    // The Anvilback keeps its item from breaking. Worn out, the item does nothing until it is repaired.

    /** Here and not where durability is lost, because other mods set the damage of their items themselves. */
    @ModifyVariable(method = "setDamageValue", at = @At("HEAD"), argsOnly = true)
    private int spellbeasts$limitWear(int value) {
        return AnvilbackPower.limitWear((ItemStack) (Object) this, value);
    }

    @Inject(method = "applyDamage", at = @At("HEAD"))
    private void spellbeasts$onWear(int damage, @Nullable ServerPlayer player, Consumer<ItemStack> onBreak, CallbackInfo info) {
        if (player != null) {
            AnvilbackPower.onWear(player, (ItemStack) (Object) this, damage);
        }
    }

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float spellbeasts$wornOutIsSlow(float speed) {
        return speed > 1 && AnvilbackPower.isWornOut((ItemStack) (Object) this) ? 1 : speed;
    }

    @ModifyReturnValue(method = "isCorrectToolForDrops", at = @At("RETURN"))
    private boolean spellbeasts$wornOutHarvestsNothing(boolean correct) {
        return correct && !AnvilbackPower.isWornOut((ItemStack) (Object) this);
    }

    /** No attack damage and no armour. */
    @Inject(method = {
            "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Lorg/apache/commons/lang3/function/TriConsumer;)V",
            "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"
    }, at = @At("HEAD"), cancellable = true)
    private void spellbeasts$wornOutHasNoAttributes(CallbackInfo info) {
        if (AnvilbackPower.isWornOut((ItemStack) (Object) this)) {
            info.cancel();
        }
    }

    /** No blocking, shooting, throwing, fishing or tilling. */
    @Inject(method = {"use", "useOn", "interactLivingEntity"}, at = @At("HEAD"), cancellable = true)
    private void spellbeasts$wornOutCantBeUsed(CallbackInfoReturnable<InteractionResult> info) {
        if (AnvilbackPower.refusesUse((ItemStack) (Object) this)) {
            info.setReturnValue(InteractionResult.PASS);
        }
    }
}
