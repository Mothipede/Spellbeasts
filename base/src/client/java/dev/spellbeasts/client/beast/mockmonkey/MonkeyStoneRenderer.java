package dev.spellbeasts.client.beast.mockmonkey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.mockmonkey.MonkeyStone;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Draws the stone in the air, tumbling, or the arrow, point first. They look like those in the monkey's hand. */
final class MonkeyStoneRenderer extends EntityRenderer<MonkeyStone, MonkeyStoneRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/mockmonkey/mockmonkey.png");
    /** Degrees a tick. */
    private static final float SPIN = 25;
    /** Bigger than in the hand, so that it is easy to see against leaves. */
    private static final float SCALE = 1.3F;

    private final ModelPart stone;
    private final ModelPart arrow;

    MonkeyStoneRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MockmonkeyClientModule.STONE_LAYER);
        stone = root.getChild("stone");
        arrow = root.getChild("arrow");
        shadowRadius = 0.15F;
    }

    /** The boxes of {@code stone_l} and {@code spear_l} in {@link MockmonkeyShape}, around their middle. */
    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("stone", CubeListBuilder.create().texOffs(110, 22).addBox(-2, -2, -2, 4, 4, 4), PartPose.ZERO);
        // Points along +z, with two crossed vanes at its end.
        mesh.getRoot().addOrReplaceChild("arrow", CubeListBuilder.create().texOffs(42, 14).addBox(-0.5F, -0.5F, -4.5F, 1, 1, 9)
                .texOffs(94, 24).addBox(0, -1.5F, -5, 0, 3, 4), PartPose.ZERO);
        mesh.getRoot().getChild("arrow").addOrReplaceChild("vane", CubeListBuilder.create().texOffs(94, 24).addBox(0, -1.5F, -5, 0, 3, 4),
                PartPose.rotation(0, 0, (float) Math.PI / 2));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MonkeyStone stone, State state, float partialTicks) {
        super.extractRenderState(stone, state, partialTicks);
        state.isArrow = stone.isArrow();
        Vec3 way = stone.getDeltaMovement();
        state.yRot = (float) Math.toDegrees(Math.atan2(way.x, way.z));
        state.xRot = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
    }

    /** What it is, and which way an arrow points, in degrees. */
    static final class State extends EntityRenderState {
        private boolean isArrow;
        private float yRot;
        private float xRot;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0, 0.15F, 0);
        poseStack.scale(SCALE, SCALE, SCALE);
        if (state.isArrow) {
            poseStack.rotateDegrees(Axis.YP, state.yRot);
            poseStack.rotateDegrees(Axis.XP, state.xRot);
        } else {
            poseStack.rotateDegrees(Axis.XP, state.ageInTicks * SPIN);
            poseStack.rotateDegrees(Axis.ZP, state.ageInTicks * SPIN / 2);
        }
        collector.submitModelPart(state.isArrow ? arrow : stone, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
