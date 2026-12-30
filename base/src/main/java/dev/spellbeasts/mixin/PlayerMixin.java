package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.power.Swing;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** Remembers the charge and the target of an attack, which the damage itself doesn't tell. */
    @WrapMethod(method = "attack")
    private void spellbeasts$aroundAttack(Entity target, Operation<Void> original) {
        if ((Object) this instanceof ServerPlayer player) {
            Swing.around(player, target, () -> original.call(target));
        } else {
            original.call(target);
        }
    }
}
