package dev.spellbeasts.client.beast.razorback;

import dev.spellbeasts.beast.razorback.Razorback;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Puts the Razorback's shape, animations and textures together, and shows how deep the swords of a rare one are in its back. */
final class RazorbackRenderer extends BeastRenderer<Razorback, RazorbackRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RazorbackAnimations.IDLE,
            new Gait(RazorbackAnimations.WALK, 8, 0.6F),
            null,
            RazorbackAnimations.OPEN,
            RazorbackAnimations.DEATH,
            Map.of("charge", RazorbackAnimations.CHARGE, "sweep", RazorbackAnimations.SWEEP,
                    "wallow_left", RazorbackAnimations.WALLOW_LEFT, "wallow_right", RazorbackAnimations.WALLOW_RIGHT,
                    "rampage", RazorbackAnimations.RAMPAGE, "quake", RazorbackAnimations.QUAKE, "sword_spin", RazorbackAnimations.SWORD_SPIN),
            RazorbackAnimations.EAT, RazorbackAnimations.SLEEP);

    RazorbackRenderer(EntityRendererProvider.Context context) {
        super(context, RazorbackModule.TYPE, new Model(context.bakeLayer(RazorbackClientModule.LAYER)), 0.7F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Razorback boar, State state, float partialTicks) {
        super.extractRenderState(boar, state, partialTicks);
        state.swordDepth = boar.swordDepth(partialTicks);
    }

    /** Also knows how deep the swords are, see {@link Razorback#swordDepth}. */
    static final class State extends BeastRenderState {
        private float swordDepth;
    }

    /** Pushes the swords in or pulls them out, each along its own blade. */
    private static final class Model extends BeastModel<State> {
        private static final int SWORDS = 9;
        /** In pixels, for a depth of 1. More than this, and the guards would vanish in the hide. */
        private static final float DEEPEST = 3;

        private final List<ModelPart> swords;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            swords = IntStream.rangeClosed(1, SWORDS).mapToObj(i -> root.createPartLookup().apply("rare_" + i)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            // They are swords for people, so they don't grow with it.
            for (ModelPart sword : swords) {
                sword.xScale /= RazorbackModule.TYPE.rareScale();
                sword.yScale /= RazorbackModule.TYPE.rareScale();
                sword.zScale /= RazorbackModule.TYPE.rareScale();
            }
            if (state.swordDepth == 0) {
                return;
            }
            for (ModelPart sword : swords) {
                // Down in the model, and turned the way the game turns a part.
                Vector3f inwards = new Quaternionf().rotationZYX(sword.zRot, sword.yRot, sword.xRot).transform(new Vector3f(0, 1, 0));
                inwards.mul(DEEPEST * state.swordDepth);
                sword.x += inwards.x;
                sword.y += inwards.y;
                sword.z += inwards.z;
            }
        }
    }
}
