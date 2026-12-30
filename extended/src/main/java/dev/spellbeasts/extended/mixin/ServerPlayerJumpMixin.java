package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.boss.longthunder.SkyLeap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerJumpMixin {
    /** The server notices a jump here, from the way the player moves. */
    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void spellbeasts$onJump(CallbackInfo info) {
        SkyLeap.onJump((ServerPlayer) (Object) this);
    }
}
