package dev.spellbeasts.client.beast.riptail;

import dev.spellbeasts.beast.riptail.Riptail;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/** Draws the Riptail, with its stone under its arm or without it. */
final class RiptailRenderer extends BeastRenderer<Riptail, RiptailRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RiptailAnimations.IDLE,
            new Gait(RiptailAnimations.WALK, 9, 0.5F),
            null,
            RiptailAnimations.OPEN,
            RiptailAnimations.DEATH,
            Map.of("skip", RiptailAnimations.SKIP, "spin", RiptailAnimations.SPIN, "slap", RiptailAnimations.SLAP,
                    "bite", RiptailAnimations.BITE, "frenzy", RiptailAnimations.FRENZY, "maelstrom", RiptailAnimations.MAELSTROM),
            RiptailAnimations.EAT, null);

    private static final Set<String> USE_THE_SAW = Set.of("spin", "slap", "frenzy", "maelstrom");

    RiptailRenderer(EntityRendererProvider.Context context) {
        super(context, RiptailModule.TYPE, new Model(context.bakeLayer(RiptailClientModule.LAYER)), 0.6F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Riptail riptail, State state, float partialTicks) {
        super.extractRenderState(riptail, state, partialTicks);
        state.hasStone = riptail.hasStone();
    }

    /** Its saw, and a rare one's trident, light up while it rolls or strikes with its tail. */
    @Override
    protected @Nullable String flare(State state) {
        return state.attack != null && USE_THE_SAW.contains(state.attack) ? "saw" : null;
    }

    /** What else shows on it. */
    static final class State extends BeastRenderState {
        private boolean hasStone;
    }

    /** Swims in the water instead of walking. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation swim;
        private final ModelPart stone;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            swim = RiptailAnimations.SWIM.bake(root);
            stone = root.createPartLookup().apply("stone");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            stone.visible = state.hasStone;
            if (state.deathTime == 0 && !state.isOpen && state.attack == null && state.isInWater) {
                // Instead of standing or walking, which has been applied already.
                resetPose();
                swim.apply((long) (state.ageInTicks * 50), state.upright());
                applyCalm(state);
            }
        }
    }
}
