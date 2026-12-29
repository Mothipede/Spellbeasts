package dev.spellbeasts.client.beast.mockmonkey;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.mockmonkey.ThrowPayload;
import dev.spellbeasts.beast.mockmonkey.ThrownWeapon;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;

/** Shows the Mockmonkey and everything it throws, and notices when the player swings a weapon at nothing. */
public final class MockmonkeyClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("mockmonkey"), "main");
    static final ModelLayerLocation FRUIT_LAYER = new ModelLayerLocation(Spellbeasts.id("mockmonkey"), "fruit");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, MockmonkeyShape::createLayer);
        ModelLayerRegistry.registerModelLayer(FRUIT_LAYER, MonkeyFruitRenderer::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MockmonkeyModule.TYPE.entity(), MockmonkeyRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MockmonkeyModule.FRUIT, MonkeyFruitRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MockmonkeyModule.THROWN_WEAPON, ThrownWeaponRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MockmonkeyModule.GHOST_SHOT, GhostShotRenderer::new);
        ClientPreAttackCallback.EVENT.register(MockmonkeyClientModule::throwWeapon);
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

    private MockmonkeyClientModule() {
    }
}
