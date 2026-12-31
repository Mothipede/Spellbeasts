package dev.spellbeasts.client.beast.leadtoad;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.leadtoad.Leadtoad;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.beast.GroundMarkShape;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

/** Puts the Leadtoad's shape, animations and textures together, and draws its shadow far below it during a high hop. */
final class LeadtoadRenderer extends BeastRenderer<Leadtoad, LeadtoadRenderer.State> {
    /** As big as a boar. The model is smaller. */
    private static final float SCALE = 1.5F;
    private static final float SHADOW_STRENGTH = 0.9F;
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(LeadtoadAnimations.ALL,
            // It hops, so no foot slides over the ground. These numbers make one hop 2 blocks long, about twice its own length.
            new Gait(LeadtoadAnimations.WALK, 16, 0.5F));

    LeadtoadRenderer(EntityRendererProvider.Context context) {
        super(context, LeadtoadModule.TYPE,
                new BeastModel<>(context.bakeLayer(LeadtoadClientModule.LAYER), ANIMATIONS, "head"), 0.6F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Leadtoad toad, State state, float partialTicks) {
        super.extractRenderState(toad, state, partialTicks);
        state.blazes = toad.blazes();
        double height = toad.shadowHeight();
        state.markHeight = Double.isNaN(height) ? Float.NaN : (float) (height - state.y);
        if (!Double.isNaN(height)) {
            state.mark.extract(toad.level(), GroundMark.Style.LEAD, state.x, height, state.z, Leadtoad.HIGH_HOP_RADIUS,
                    toad.landingFilled(partialTicks), state.ageInTicks);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (!Float.isNaN(state.markHeight)) {
            poseStack.pushPose();
            poseStack.translate(0, state.markHeight, 0);
            state.mark.submit(poseStack, collector);
            poseStack.popPose();
        }
    }

    @Override
    protected String glowEnding(State state) {
        return state.isRare && state.blazes ? "_hot" : "";
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected void finalizeRenderState(Leadtoad toad, State state) {
        super.finalizeRenderState(toad, state);
        double height = toad.shadowHeight();
        if (!Double.isNaN(height)) {
            layShadow(toad, state, height);
        }
    }

    /** Puts a shadow as wide as the coming blow on the ground at about this height, one piece for each block. */
    private static void layShadow(Leadtoad toad, BeastRenderState state, double height) {
        float radius = Leadtoad.HIGH_HOP_RADIUS;
        state.shadowPieces.clear();
        state.shadowRadius = radius;
        for (int x = Mth.floor(state.x - radius); x <= Mth.floor(state.x + radius); x++) {
            for (int z = Mth.floor(state.z - radius); z <= Mth.floor(state.z + radius); z++) {
                double ground = Leadtoad.groundHeight(toad.level(), x + 0.5, height + 2, z + 0.5, 4);
                if (!Double.isNaN(ground)) {
                    state.shadowPieces.add(new EntityRenderState.ShadowPiece((float) (x - state.x), (float) (ground - state.y),
                            (float) (z - state.z), Shapes.block(), SHADOW_STRENGTH));
                }
            }
        }
    }

    /** With the shadow, which can be seen when the toad itself is high above the screen. */
    @Override
    protected AABB getBoundingBoxForCulling(Leadtoad toad, float partialTicks) {
        AABB box = super.getBoundingBoxForCulling(toad, partialTicks);
        double height = toad.shadowHeight();
        return Double.isNaN(height) ? box : box.inflate(Leadtoad.HIGH_HOP_RADIUS, 0, Leadtoad.HIGH_HOP_RADIUS).setMinY(height);
    }

    /** Adds whether the metal in it blazes up, and the mark far below it during a high hop. */
    static final class State extends BeastRenderState {
        private boolean blazes;
        private final GroundMarkShape mark = new GroundMarkShape();
        /** Seen from the toad. Not a number when there is none. */
        private float markHeight = Float.NaN;
    }
}
