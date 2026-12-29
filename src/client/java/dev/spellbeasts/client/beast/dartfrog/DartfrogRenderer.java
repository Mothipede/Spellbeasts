package dev.spellbeasts.client.beast.dartfrog;

import dev.spellbeasts.beast.dartfrog.Dartfrog;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** Draws the Dartfrog. Its throat lights up while it is full, its tongue is as long as it has to be, and a rare one has claws of bone. */
final class DartfrogRenderer extends BeastRenderer<Dartfrog, DartfrogRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            DartfrogAnimations.IDLE,
            // It hops, so no foot slides over the ground. These numbers make one hop 3 blocks long.
            new Gait(DartfrogAnimations.WALK, 24, 0.5F),
            null,
            DartfrogAnimations.OPEN,
            DartfrogAnimations.DEATH,
            Map.of("darts", DartfrogAnimations.DARTS, "leap", DartfrogAnimations.LEAP, "lash", DartfrogAnimations.LASH,
                    "barrage", DartfrogAnimations.BARRAGE, "claws", DartfrogAnimations.CLAWS, "spines", DartfrogAnimations.SPINES,
                    "tongue", DartfrogAnimations.TONGUE, "kick", DartfrogAnimations.KICK));

    DartfrogRenderer(EntityRendererProvider.Context context) {
        super(context, DartfrogModule.TYPE, new Model(context.bakeLayer(DartfrogClientModule.LAYER)), 0.6F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Dartfrog frog, State state, float partialTicks) {
        super.extractRenderState(frog, state, partialTicks);
        state.isSwollen = frog.isSwollen();
        state.tongue = frog.tongue(partialTicks) / frog.getScale();
    }

    /** Not named {@code _rare_glow}, because then the shared renderer would always use that one, even with a full throat. */
    @Override
    protected String glow(State state) {
        return "dart_frog" + (state.isRare ? "_bones" : "") + (state.isSecond ? "_b" : "") + (state.isSwollen ? "_swollen" : "") + "_glow";
    }

    /** Also knows whether the throat is full, and how far the tongue is out, in blocks from its middle. */
    static final class State extends BeastRenderState {
        private boolean isSwollen;
        private float tongue;
    }

    /** Leaves out the claws of an ordinary one. They are mirrored with the hands, so they can't be named like other rare parts. */
    private static final class Model extends BeastModel<State> {
        /** In the model, in pixels: how far the root of the tongue lies before the middle, and how long the tongue is. */
        private static final float TONGUE_ROOT = 6;
        private static final float TONGUE_LENGTH = 6.4F;
        /** So much thicker when it shoots out, or it would be a mere thread in the distance. */
        private static final float TONGUE_THICK = 1.7F;

        private final List<ModelPart> claws;
        /** Everything that the tongue hangs on, from the whole frog to its head. */
        private final List<ModelPart> bearers;
        private final ModelPart tongue;
        private final ModelPart tongueTip;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            claws = Stream.of("claws_l", "claws_r").map(root.createPartLookup()).toList();
            bearers = Stream.of("whole", "body", "neck", "head").map(root.createPartLookup()).toList();
            tongue = root.createPartLookup().apply("tongue");
            tongueTip = root.createPartLookup().apply("tongue_tip");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            claws.forEach(claw -> claw.visible = state.isRare);
            if (state.tongue > 0) {
                stretchTongue(state.tongue * 16 - TONGUE_ROOT);
            }
        }

        /** Straight ahead and level, however the head is held, because that is where it strikes. */
        private void stretchTongue(float length) {
            float level = 0;
            for (ModelPart bearer : bearers) {
                level -= bearer.xRot;
            }
            tongue.xRot = level;
            tongue.zScale = Math.max(1, length / TONGUE_LENGTH);
            tongue.xScale = tongue.yScale = TONGUE_THICK;
            tongueTip.xScale = tongueTip.yScale = tongueTip.zScale = TONGUE_THICK;
            tongueTip.xRot = level;
            tongueTip.y = tongue.y + Mth.sin(level) * length;
            tongueTip.z = tongue.z - Mth.cos(level) * length;
        }
    }
}
