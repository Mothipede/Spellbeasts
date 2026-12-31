package dev.spellbeasts.client.beast.squid;

import dev.spellbeasts.beast.squid.Squid;
import dev.spellbeasts.beast.squid.SquidModule;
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
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Draws the Inkhook, on its arms or swimming. */
final class SquidRenderer extends BeastRenderer<Squid, SquidRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(SquidAnimations.ALL, new Gait(SquidAnimations.WALK, 14, 0.5F));
    /** Which of its lights go on in which attack: those on the part that it is about to strike with. */
    private static final Map<String, String> FLARES = Map.of("lash", "club", "bite", "club", "jet", "hood", "dart", "hood", "ink_rain", "hood",
            "whirl", "arms", "grasp", "arms", "crush", "arms");
    /** In these it has six arms free to swim with. */
    private static final Set<String> SWIMS_ON = Set.of("lash", "bite", "jet", "ink_rain");
    /** How much further than its arms the tentacle reaches, in blocks. */
    private static final double TENTACLE = 5;

    SquidRenderer(EntityRendererProvider.Context context) {
        super(context, SquidModule.TYPE, new Model(context.bakeLayer(SquidClientModule.LAYER)), 0.7F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Squid squid, State state, float partialTicks) {
        super.extractRenderState(squid, state, partialTicks);
        state.isAfloat = squid.isAfloat();
    }

    @Override
    protected @Nullable String flare(State state) {
        return state.attack == null ? null : FLARES.get(state.attack);
    }

    /** Someone who looks only at the end of the tentacle must still see it. */
    @Override
    protected AABB getBoundingBoxForCulling(Squid squid, float partialTicks) {
        return super.getBoundingBoxForCulling(squid, partialTicks).inflate(TENTACLE, 0, TENTACLE);
    }

    /** What else shows on it. */
    static final class State extends BeastRenderState {
        private boolean isAfloat;
    }

    /** Swims where the water is deep. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation swim;
        private final KeyframeAnimation paddle;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "body");
            swim = SquidAnimations.SWIM.bake(root);
            paddle = SquidAnimations.PADDLE.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (!state.isAfloat || state.deathTime > 0 || state.isOpen) {
                return;
            }
            if (state.attack == null) {
                // Instead of standing or walking, which has been applied already.
                resetPose();
                swim.apply((long) (state.ageInTicks * 50), 1);
            } else if (SWIMS_ON.contains(state.attack)) {
                paddle.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}
