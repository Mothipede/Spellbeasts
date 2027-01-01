package dev.spellbeasts.client.beast.lureangler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.lureangler.LureAngler;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the Lure Angler, with a soft light round the eye on its rod. */
final class LureAnglerRenderer extends PlainBeastRenderer<LureAngler> {
    LureAnglerRenderer(EntityRendererProvider.Context context, ModelPart root, BeastAnimations animations) {
        super(context, LureAnglerModule.TYPE, new Model(root, animations), 0.4F);
        addLayer(new ShineLayer(this));
    }

    /** Knows the way to the eye on its rod. */
    private static final class Model extends BeastModel<BeastRenderState> {
        private final ModelPart[] toEye;

        private Model(ModelPart root, BeastAnimations animations) {
            super(root, animations, "face");
            ModelPart whole = root.getChild("whole");
            ModelPart body = whole.getChild("body");
            ModelPart rod = body.getChild("rod");
            ModelPart middle = rod.getChild("rod_mid");
            toEye = new ModelPart[] {root, whole, body, rod, middle, middle.getChild("lure")};
        }

        private ModelPart eye() {
            return toEye[toEye.length - 1];
        }
    }

    /** One flat picture that always faces whoever looks. */
    private static final class ShineLayer extends RenderLayer<BeastRenderState, BeastModel<BeastRenderState>> {
        private static final Identifier SHINE = Spellbeasts.id("textures/entity/shine.png");
        private static final int COLOUR = 0xFF9A3C;
        /** How far it reaches, in blocks. */
        private static final float RADIUS = 0.55F;
        private static final float BRIGHT = 0.5F;
        /** It swells and fades a little, in this many ticks. */
        private static final float BREATH = 50;

        private ShineLayer(RenderLayerParent<BeastRenderState, BeastModel<BeastRenderState>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, BeastRenderState state, float yRot, float xRot) {
            if (state.isInvisible || state.deathTime > 0) {
                return;
            }
            Model model = (Model) getParentModel();
            poseStack.pushPose();
            for (ModelPart part : model.toEye) {
                part.translateAndRotate(poseStack);
            }
            Vector3f middle = poseStack.last().pose().transformPosition(new Vector3f());
            poseStack.popPose();
            // The eye swells when it stares and is squashed once it is put out, and its light with it.
            float size = RADIUS * state.scale * model.eye().yScale;
            float bright = BRIGHT * Math.min(1, model.eye().yScale) * (1 + 0.15F * Mth.sin(state.ageInTicks * Mth.TWO_PI / BREATH));
            int colour = ARGB.color((int) (255 * bright), COLOUR);
            Quaternionf camera = Minecraft.getInstance().gameRenderer.mainCamera().rotation();
            Vector3f across = camera.transform(new Vector3f(size, 0, 0));
            Vector3f up = camera.transform(new Vector3f(0, size, 0));
            collector.order(2).submitCustomGeometry(new PoseStack(), RenderTypes.eyes(SHINE), (pose, buffer) -> {
                vertex(pose, buffer, new Vector3f(middle).sub(across).sub(up), 0, 1, colour);
                vertex(pose, buffer, new Vector3f(middle).add(across).sub(up), 1, 1, colour);
                vertex(pose, buffer, new Vector3f(middle).add(across).add(up), 1, 0, colour);
                vertex(pose, buffer, new Vector3f(middle).sub(across).add(up), 0, 0, colour);
            });
        }

        private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int colour) {
            buffer.addVertex(pose, at.x, at.y, at.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }
}
