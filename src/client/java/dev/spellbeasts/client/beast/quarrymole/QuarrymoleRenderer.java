package dev.spellbeasts.client.beast.quarrymole;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.quarrymole.Quarrymole;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.beast.FlareLayer;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Draws the Quarrymole, and hides it in the rock until it bursts out. The shovels in the back of a rare one rattle when it is hit,
 * stick out of the ground while it dives, and are in its hands while it splits the ground with them.
 */
final class QuarrymoleRenderer extends BeastRenderer<Quarrymole, QuarrymoleRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            QuarrymoleAnimations.IDLE,
            new Gait(QuarrymoleAnimations.WALK, 8, 0.52F),
            null,
            QuarrymoleAnimations.OPEN,
            QuarrymoleAnimations.DEATH,
            Map.of("burst", QuarrymoleAnimations.BURST, "rake", QuarrymoleAnimations.RAKE, "rake_left", QuarrymoleAnimations.RAKE_LEFT,
                    "mound_run", QuarrymoleAnimations.MOUND_RUN, "dig_in", QuarrymoleAnimations.DIG_IN, "dig_out", QuarrymoleAnimations.DIG_OUT,
                    "fissure", QuarrymoleAnimations.FISSURE, "upheaval", QuarrymoleAnimations.UPHEAVAL),
            QuarrymoleAnimations.EAT, null);

    /** The wind-up of the burst, and how long it then takes to slide out of the rock. */
    private static final float IN_ROCK_TICKS = 20;
    private static final float SLIDE_TICKS = 2;
    /** How deep its middle is in the rock, so that only the claws come through the cracks. */
    private static final float DEPTH = 0.7F;
    /** When its hands close round the shovels in its back during a fissure, and when they let go of them there. */
    private static final float HAS_SHOVELS = 9;
    private static final float PUTS_THEM_BACK = 62;
    /** The middle of its body above its feet. */
    private static final float MIDDLE = 0.4F;

    QuarrymoleRenderer(EntityRendererProvider.Context context) {
        super(context, QuarrymoleModule.TYPE,
                new Model(context.bakeLayer(QuarrymoleClientModule.LAYER)), 0.5F);
        addLayer(new FlareLayer<>(this, state -> Spellbeasts.id("textures/entity/quarrymole/" + FlareLayer.name("quarrymole", state) + ".png"),
                state -> state.flare));
    }

    /** How far it is still in the rock, and behind which side of a block. */
    static final class State extends BeastRenderState {
        /** 1 is all the way in, 0 is out. */
        float inRock;
        Direction face = Direction.UP;
        /** How bright the ore in its fur is, 0 to 1. */
        float flare;
        /** Whether it has two of the shovels from its back in its hands. */
        boolean holdsShovels;
    }

    /** The usual movements, and the shovels. */
    private static final class Model extends BeastModel<State> {
        private final List<ModelPart> inItsBack;
        private final List<ModelPart> inItsHands;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            Function<String, @Nullable ModelPart> parts = root.createPartLookup();
            inItsBack = List.of(parts.apply("rare_1"), parts.apply("rare_2"));
            // The one in the right hand is the mirror image of number 4.
            inItsHands = List.of(parts.apply("rare_4"), parts.apply("rare_16"));
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            inItsBack.forEach(shovel -> shovel.visible = state.isRare && !state.holdsShovels);
            inItsHands.forEach(shovel -> shovel.visible = state.isRare && state.holdsShovels);
            if (state.hasRedOverlay) {
                float rattle = 0.16F * Mth.sin(state.ageInTicks * 2.4F);
                inItsBack.getFirst().zRot += rattle;
                inItsBack.getLast().zRot -= rattle;
            }
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Nothing is drawn while it is hidden, except the claws in the cracks, and the shafts in the back of a rare one that dives. */
    @Override
    public boolean shouldRender(Quarrymole mole, Frustum culler, double camX, double camY, double camZ, float partialTicks) {
        // Weak, it cracks three spots at once. Claws would give away the real one.
        String attack = mole.shownAttack() == null ? "" : mole.shownAttack().name();
        boolean showsSomething = attack.equals("burst") && !mole.isWeak() || attack.equals("upheaval");
        return (!mole.isHidden() || showsSomething) && super.shouldRender(mole, culler, camX, camY, camZ, partialTicks);
    }

    @Override
    public void extractRenderState(Quarrymole mole, State state, float partialTicks) {
        super.extractRenderState(mole, state, partialTicks);
        state.face = mole.burstFace();
        float ticks = state.action.getTimeInMillis(state.ageInTicks) / 50F;
        // Ore lights up when it is struck, too, as redstone does.
        state.flare = Math.max(state.hasRedOverlay ? 1 : 0, FlareLayer.strength(mole, partialTicks));
        state.holdsShovels = "fissure".equals(state.attack) && ticks >= HAS_SHOVELS && ticks < PUTS_THEM_BACK;
        state.inRock = "burst".equals(state.attack) ? Math.clamp(1 - (ticks - IN_ROCK_TICKS) / SLIDE_TICKS, 0, 1) : 0;
    }

    /** In the ground it is dark, but what sticks out of it is not. */
    @Override
    protected int getSkyLightLevel(Quarrymole mole, BlockPos pos) {
        return super.getSkyLightLevel(mole, mole.isHidden() ? pos.above() : pos);
    }

    @Override
    protected int getBlockLightLevel(Quarrymole mole, BlockPos pos) {
        return super.getBlockLightLevel(mole, mole.isHidden() ? pos.above() : pos);
    }

    /** Its shadow grows as it comes out. In the rock it would lie in the air in front of it. */
    @Override
    protected float getShadowRadius(State state) {
        return super.getShadowRadius(state) * (1 - state.inRock);
    }

    /** Pushes it behind the cracked side of the block, turned so that it comes out head first. */
    @Override
    protected void setupRotations(State state, PoseStack poseStack, float bodyRot, float entityScale) {
        boolean wall = state.face.getAxis().isHorizontal();
        super.setupRotations(state, poseStack, wall ? Mth.rotLerp(state.inRock, bodyRot, state.face.toYRot()) : bodyRot, entityScale);
        if (state.inRock == 0) {
            return;
        }
        // From here on -z is the way it looks. The entity stands in the middle of the free block in front of the rock.
        if (wall) {
            poseStack.translate(0, 0, state.inRock * (0.5F + DEPTH));
        } else {
            int up = state.face.getStepY();
            float feet = up > 0 ? -DEPTH : 1 + DEPTH;
            poseStack.translate(0, state.inRock * feet, state.inRock * -up * MIDDLE);
            poseStack.rotateDegrees(Axis.XP, state.inRock * up * 90);
        }
    }
}