package dev.spellbeasts.client.beast.razorback;

import dev.spellbeasts.beast.razorback.Razorback;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Puts the Razorback's shape, animations and textures together, and shows how deep the razors of a rare one are in its hide. */
final class RazorbackRenderer extends BeastRenderer<Razorback, RazorbackRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(RazorbackAnimations.ALL, new Gait(RazorbackAnimations.WALK, 8, 0.6F));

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
        state.razorDepth = boar.razorDepth(partialTicks);
    }

    /** Also knows how deep the razors are, see {@link Razorback#razorDepth}. */
    static final class State extends BeastRenderState {
        private float razorDepth;
    }

    /** Pushes the razors in or pulls them out, each along its own blade. */
    private static final class Model extends BeastModel<State> {
        private static final int RAZORS = 3;
        /** In pixels, for a depth of 1. */
        private static final float DEEPEST = 3;

        private final List<ModelPart> razors;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            razors = IntStream.rangeClosed(1, RAZORS).mapToObj(i -> root.createPartLookup().apply("rare_" + i)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.razorDepth == 0) {
                return;
            }
            for (ModelPart razor : razors) {
                // Down in the model, and turned the way the game turns a part.
                Vector3f inwards = new Quaternionf().rotationZYX(razor.zRot, razor.yRot, razor.xRot).transform(new Vector3f(0, 1, 0));
                inwards.mul(DEEPEST * state.razorDepth);
                razor.x += inwards.x;
                razor.y += inwards.y;
                razor.z += inwards.z;
            }
        }
    }
}
