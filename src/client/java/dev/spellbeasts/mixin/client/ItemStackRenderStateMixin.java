package dev.spellbeasts.mixin.client;

import dev.spellbeasts.client.HotItems;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hot items glow: full light, and the red that the game lays over hurt mobs. Shader packs know both. */
@Mixin(ItemStackRenderState.class)
abstract class ItemStackRenderStateMixin {

    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int spellbeasts$hotLight(int light) {
        return spellbeasts$isHot() ? LightCoordsUtil.FULL_BRIGHT : light;
    }

    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int spellbeasts$hotColour(int overlay) {
        return spellbeasts$isHot() ? OverlayTexture.pack(0, OverlayTexture.v(true)) : overlay;
    }

    @Unique
    private boolean spellbeasts$isHot() {
        return ((ItemStackRenderState) (Object) this).getDataOrDefault(HotItems.HOT, false);
    }
}
