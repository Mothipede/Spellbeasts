package dev.spellbeasts.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.map.LairMapItem;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
    /** The game shows the enchanted glint only on the icon of a map. If another mod replaced the method, lair maps just don't shine. */
    @Inject(method = "submitMap", at = @At("TAIL"), require = 0)
    private void spellbeasts$glint(PoseStack pose, SubmitNodeCollector collector, int light, boolean isMainHand, FirstPersonHandsAndItemsRenderState state, CallbackInfo info) {
        if (LairMapItem.groupOf(isMainHand ? state.mainHandItem : state.offHandItem) == null) {
            return;
        }
        // The glint only covers what lies at exactly the same depth: the paper, and the land drawn on it.
        collector.order(1).submitCustomGeometry(pose, RenderTypes.patternedShieldGlint(), (at, vertices) -> {
            spellbeasts$quad(at, vertices, -7, 135, 0);
            spellbeasts$quad(at, vertices, 0, 128, -0.01F);
        });
    }

    @Unique
    private static void spellbeasts$quad(PoseStack.Pose at, VertexConsumer vertices, float from, float to, float z) {
        float scale = 0.5F / 128;
        vertices.addVertex(at, from, to, z).setUv(from * scale, to * scale);
        vertices.addVertex(at, to, to, z).setUv(to * scale, to * scale);
        vertices.addVertex(at, to, from, z).setUv(to * scale, from * scale);
        vertices.addVertex(at, from, from, z).setUv(from * scale, from * scale);
    }
}
