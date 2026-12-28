package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.beast.clinger.Grip;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    /** An item with a Clinger comes back when it is thrown away. */
    @WrapMethod(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;")
    private @Nullable ItemEntity spellbeasts$onDrop(ItemStack stack, boolean thrownFromHand, Prediction prediction, Operation<ItemEntity> original) {
        return Grip.refusesToDrop((ServerPlayer) (Object) this, stack) ? null : original.call(stack, thrownFromHand, prediction);
    }
}
