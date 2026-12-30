package dev.spellbeasts.client.beast.rimehare;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rimehare.RimePlate;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Draws one plate of the track: it grows, shivers and shines while it is lit, and falls to pieces. */
final class RimePlateRenderer extends EntityRenderer<RimePlate, RimePlateRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/rime_plate/rime_plate.png");
    private static final Identifier LIT = Spellbeasts.id("textures/entity/rime_plate/rime_plate_lit_glow.png");

    private static final Identifier RARE = Spellbeasts.id("textures/entity/rime_plate/rime_plate_rare.png");
    private static final Identifier RARE_LIT = Spellbeasts.id("textures/entity/rime_plate/rime_plate_rare_lit_glow.png");

    private final Model model;

    RimePlateRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(RimehareClientModule.PLATE_LAYER));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RimePlate plate, State state, float partialTicks) {
        super.extractRenderState(plate, state, partialTicks);
        state.yRot = plate.getYRot();
        state.isLit = plate.isLit() && !plate.isShattered();
        state.isRare = plate.isRare();
        state.piercing.copyFrom(plate.piercing);
        state.shattering.copyFrom(plate.shattering);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        // The same steps that turn the model of any mob the right way up.
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, state.isRare ? RARE : TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        if (state.isLit) {
            // Like the glow of the beasts, see BeastRenderer.
            collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(state.isRare ? RARE_LIT : LIT), state.lightCoords, OverlayTexture.NO_OVERLAY,
                    state.outlineColor);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about a plate in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isLit;
        private boolean isRare;
        private final AnimationState piercing = new AnimationState();
        private final AnimationState shattering = new AnimationState();
    }

    /** Its movements, one at a time. The thorns are hidden until they grow. */
    private static final class Model extends EntityModel<State> {
        private static final int GROWS_IN = (int) (RimePlateAnimations.GROW.lengthInSeconds() * 20);

        private final KeyframeAnimation grow;
        private final KeyframeAnimation shiver;
        private final KeyframeAnimation pierce;
        private final KeyframeAnimation shatter;
        private final ModelPart thorn;

        private Model(ModelPart root) {
            super(root);
            grow = RimePlateAnimations.GROW.bake(root);
            shiver = RimePlateAnimations.IDLE.bake(root);
            pierce = RimePlateAnimations.PIERCE.bake(root);
            thorn = root.getChild("whole").getChild("thorn");
            shatter = RimePlateAnimations.SHATTER.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            thorn.visible = state.piercing.isStarted();
            if (state.shattering.isStarted()) {
                shatter.apply(state.shattering, state.ageInTicks);
            } else if (state.piercing.isStarted()) {
                pierce.apply(state.piercing, state.ageInTicks);
            } else if (state.ageInTicks < GROWS_IN) {
                grow.apply((long) (state.ageInTicks * 50), 1);
            } else if (state.isLit) {
                shiver.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}
