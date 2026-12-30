package dev.spellbeasts.extended.mixin.client;

import dev.spellbeasts.client.HotItems;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hot items glow: full light, and the red that the game lays over hurt mobs. Shader packs know both. They don't shimmer, because
 * the purple shimmer of a beast or an enchantment would turn the red pink.
 */
@Mixin(ItemStackRenderState.class)
abstract class ItemStackRenderStateMixin {
    @Shadow
    private int activeLayerCount;

    @Shadow
    private ItemStackRenderState.LayerRenderState[] layers;

    @Inject(method = "submit", at = @At("HEAD"))
    private void spellbeasts$hotDoesNotShimmer(CallbackInfo info) {
        if (spellbeasts$isHot()) {
            for (int i = 0; i < activeLayerCount; i++) {
                layers[i].setFoilType(ItemStackRenderState.FoilType.NONE);
            }
        }
    }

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
