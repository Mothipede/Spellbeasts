package dev.spellbeasts.client.beast.mockmonkey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.mockmonkey.MonkeyFruit;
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

/** Draws the fruit in the air, tumbling. It looks like the one in the monkey's hand. */
final class MonkeyFruitRenderer extends EntityRenderer<MonkeyFruit, EntityRenderState> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/mockmonkey/mockmonkey.png");
    /** Degrees a tick. */
    private static final float SPIN = 25;
    /** Bigger than in the hand, so that it is easy to see against leaves. */
    private static final float SCALE = 1.5F;

    private final ModelPart fruit;

    MonkeyFruitRenderer(EntityRendererProvider.Context context) {
        super(context);
        fruit = context.bakeLayer(MockmonkeyClientModule.FRUIT_LAYER);
        shadowRadius = 0.15F;
    }

    /** The box of {@code fruit_l} in {@link MockmonkeyShape}, around its middle. */
    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("fruit", CubeListBuilder.create().texOffs(82, 8).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 32);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0, 0.15F, 0);
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.rotateDegrees(Axis.XP, state.ageInTicks * SPIN);
        poseStack.rotateDegrees(Axis.ZP, state.ageInTicks * SPIN / 2);
        collector.submitModelPart(fruit, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
