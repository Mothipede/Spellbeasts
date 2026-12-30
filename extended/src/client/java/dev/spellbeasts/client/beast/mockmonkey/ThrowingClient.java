package dev.spellbeasts.client.beast.mockmonkey;

import dev.spellbeasts.beast.mockmonkey.GhostShot;
import dev.spellbeasts.beast.mockmonkey.ThrowPayload;
import dev.spellbeasts.beast.mockmonkey.ThrownWeapon;
import dev.spellbeasts.client.Shown;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;

/** Shows what a player with a Mockmonkey throws, and notices when they swing a weapon at nothing. */
public final class ThrowingClient {
    public static void register() {
        Shown.entity(ThrownWeapon.TYPE, ThrownWeaponRenderer::new);
        Shown.entity(GhostShot.TYPE, GhostShotRenderer::new);
        ClientPreAttackCallback.EVENT.register(ThrowingClient::throwWeapon);
    }

    /** @return whether this was a throw, so that the game does nothing more with the click */
    private static boolean throwWeapon(Minecraft minecraft, LocalPlayer player, int clicks) {
        // No clicks means that the button is only held down.
        if (clicks == 0 || minecraft.hitResult == null || minecraft.hitResult.getType() != HitResult.Type.MISS || player.isHandsBusy()
                || !ThrownWeapon.canThrow(player)) {
            return false;
        }
        ClientPlayNetworking.send(new ThrowPayload());
        // What the game does for a swing at nothing. A spear would stab instead.
        player.resetAttackStrengthTicker();
        player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
        return true;
    }

    private ThrowingClient() {
    }
}
