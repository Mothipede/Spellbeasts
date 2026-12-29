package dev.spellbeasts.client.beast.mockmonkey;

import dev.spellbeasts.beast.mockmonkey.Mockmonkey;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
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
import net.minecraft.util.Mth;

/** Puts the Mockmonkey's shape, animations and textures together. Its shoulders light up while it copies the player. */
final class MockmonkeyRenderer extends BeastRenderer<Mockmonkey, MockmonkeyRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            MockmonkeyAnimations.IDLE,
            new Gait(MockmonkeyAnimations.WALK, 9, 0.5F),
            null,
            MockmonkeyAnimations.OPEN,
            MockmonkeyAnimations.DEATH,
            Map.of("fruit", MockmonkeyAnimations.FRUIT, "three", MockmonkeyAnimations.THREE, "drop", MockmonkeyAnimations.DROP,
                    "hop", MockmonkeyAnimations.HOP, "slip", MockmonkeyAnimations.HOP, "jump", MockmonkeyAnimations.HOP,
                    "wobble", MockmonkeyAnimations.WOBBLE, "laugh", MockmonkeyAnimations.LAUGH,
                    // It has the arrow in its hand instead of a fruit, and throws it the same way.
                    "catch", MockmonkeyAnimations.FRUIT),
            MockmonkeyAnimations.EAT, null);
    private static final Set<String> WITH_FRUIT = Set.of("fruit", "three");
    private static final Set<String> COPYING = Set.of("slip", "jump");

    MockmonkeyRenderer(EntityRendererProvider.Context context) {
        super(context, MockmonkeyModule.TYPE, new Model(context.bakeLayer(MockmonkeyClientModule.LAYER)), 0.3F);
    }

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        private boolean sneaks;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Mockmonkey monkey, State state, float partialTicks) {
        super.extractRenderState(monkey, state, partialTicks);
        state.sneaks = monkey.isShiftKeyDown();
    }

    @Override
    protected String glow(State state) {
        return state.sneaks || state.attack != null && COPYING.contains(state.attack) ? "mockmonkey_copying_glow" : super.glow(state);
    }

    /** The usual movements, sneaking, and fruit that is only there while it throws. */
    private static final class Model extends BeastModel<State> {
        /** One cycle of sneaking, in the game's walk position, which goes up by 4 for each block. */
        private static final float SNEAK_CYCLE = 5 / 0.7F / 16 * 4;

        private final KeyframeAnimation sneak;
        private final ModelPart head;
        private final ModelPart leftFruit;
        private final ModelPart rightFruit;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            sneak = MockmonkeyAnimations.SNEAK.bake(root);
            head = root.createPartLookup().apply("head");
            leftFruit = root.createPartLookup().apply("fruit_l");
            rightFruit = root.createPartLookup().apply("fruit_r");
        }

        @Override
        public void setupAnim(State state) {
            boolean hasFruit = state.attack != null && WITH_FRUIT.contains(state.attack);
            leftFruit.visible = hasFruit;
            rightFruit.visible = hasFruit;
            if (!state.sneaks || state.attack != null || state.isOpen || state.deathTime > 0) {
                super.setupAnim(state);
                return;
            }
            resetPose();
            // Stands still in the middle of a step, as a sneaking player does.
            sneak.apply((long) (state.walkAnimationPos / SNEAK_CYCLE * MockmonkeyAnimations.SNEAK.lengthInSeconds() * 1000), 1);
            head.yRot += Math.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
            head.xRot += Math.clamp(state.xRot, -40, 40) * Mth.DEG_TO_RAD;
        }
    }
}
