package dev.spellbeasts.client.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.lightning.Lightning;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * A crooked bolt in pixels as large as those of the blocks: pieces of one picture above each other, always turned to the
 * viewer. It flashes thick, then thins out and breaks up. The picture comes from {@code art/kit/Marks}.
 */
final class BoltRenderer extends EntityRenderer<Lightning.Bolt, EntityRenderState> {
    private static final RenderType BOLT = RenderTypes.entityCutout(Spellbeasts.id("textures/entity/ground_mark/bolt_from_above.png"));
    /** The picture holds three stages beside each other, and an empty quarter. */
    private static final int STAGES = 4;
    private static final int TICKS_A_STAGE = 3;
    private static final float WIDTH = 2;
    private static final float HEIGHT = 4;
    private static final int PIECES = 14;

    BoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    /** It is far taller than its box. */
    @Override
    protected boolean affectedByCulling(Lightning.Bolt bolt) {
        return false;
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int stage = Math.min((int) state.ageInTicks / TICKS_A_STAGE, STAGES - 1);
        double angle = Mth.atan2(state.x - camera.pos.x, camera.pos.z - state.z);
        float x = (float) Math.cos(angle) * WIDTH / 2;
        float z = (float) Math.sin(angle) * WIDTH / 2;
        // Different for each bolt, but the same in each frame.
        long turns = Double.hashCode(state.x * 31 + state.z);
        collector.submitCustomGeometry(poseStack, BOLT, (pose, buffer) -> {
            for (int i = 0; i < PIECES; i++) {
                boolean isTurned = (turns >> i & 1) == 0;
                float left = (stage + (isTurned ? 1F : 0)) / STAGES;
                float right = (stage + (isTurned ? 0 : 1F)) / STAGES;
                vertex(pose, buffer, -x, i * HEIGHT, -z, left, 1);
                vertex(pose, buffer, x, i * HEIGHT, z, right, 1);
                vertex(pose, buffer, x, (i + 1) * HEIGHT, z, right, 0);
                vertex(pose, buffer, -x, (i + 1) * HEIGHT, -z, left, 0);
            }
        });
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
