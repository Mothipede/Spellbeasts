package dev.spellbeasts.client.boss.longthunder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.longthunder.BallLightning;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws a ball of lightning: a white core in a blue glow, each a few cubes that turn through each other. */
final class BallLightningRenderer extends EntityRenderer<BallLightning, EntityRenderState> {
    /** The same layer and plain white picture as the ring of a bolt. */
    private static final RenderType LIGHT = RenderTypes.eyes(Spellbeasts.id("textures/entity/bolt_ring.png"));
    private static final int CORE_COLOR = 0xFFF2FBFF;
    private static final int GLOW_COLOR = 0x706FC7F2;
    private static final int CUBES = 3;

    BallLightningRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, LIGHT, (pose, buffer) -> {
            for (int i = 0; i < CUBES; i++) {
                Quaternionf turn = new Quaternionf().rotationYXZ(state.ageInTicks * 0.11F + i, state.ageInTicks * 0.07F + i * 2, i);
                cube(pose, buffer, turn, 0.17F, CORE_COLOR);
                cube(pose, buffer, turn, 0.32F, GLOW_COLOR);
            }
        });
    }

    private static void cube(PoseStack.Pose pose, VertexConsumer buffer, Quaternionf turn, float half, int color) {
        for (Direction side : Direction.values()) {
            // One corner of this side after the other, seen from outside.
            Quaternionf face = new Quaternionf(turn).mul(side.getRotation());
            corner(pose, buffer, face, -half, half, half, color);
            corner(pose, buffer, face, half, half, half, color);
            corner(pose, buffer, face, half, half, -half, color);
            corner(pose, buffer, face, -half, half, -half, color);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Quaternionf face, float x, float y, float z, int color) {
        Vector3f at = face.transform(new Vector3f(x, y, z));
        buffer.addVertex(pose, at.x, at.y, at.z).setColor(color).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
