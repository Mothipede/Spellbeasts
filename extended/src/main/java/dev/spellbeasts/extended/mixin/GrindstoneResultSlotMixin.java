package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.hammer.GrindstoneMove;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The result slot of a grindstone, which is a nameless class. */
@Mixin(targets = "net.minecraft.world.inventory.GrindstoneMenu$4")
abstract class GrindstoneResultSlotMixin {
    @Shadow
    @Final
    GrindstoneMenu this$0;

    /** Vanilla would destroy both inputs and pay experience. A move does neither, or it could be repeated for free levels. */
    @WrapMethod(method = "onTake")
    private void spellbeasts$onTake(Player player, ItemStack taken, Operation<Void> original) {
        if (!((GrindstoneMove.Menu) this$0).spellbeasts$finishMove(player)) {
            original.call(player, taken);
        }
    }
}
