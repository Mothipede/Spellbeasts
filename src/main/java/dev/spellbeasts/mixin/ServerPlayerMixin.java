package dev.spellbeasts.mixin;

import dev.spellbeasts.power.AirMoves;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    /** The client has sent which keys are down. Before the player's old keys are forgotten. */
    @Inject(method = "setLastClientInput", at = @At("HEAD"))
    private void spellbeasts$onInput(Input input, CallbackInfo info) {
        AirMoves.onInput((ServerPlayer) (Object) this, input);
    }
}
