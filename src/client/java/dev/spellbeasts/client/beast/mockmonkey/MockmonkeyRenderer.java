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
            Map.ofEntries(
                    Map.entry("stone", MockmonkeyAnimations.STONE), Map.entry("three", MockmonkeyAnimations.THREE),
                    Map.entry("drop", MockmonkeyAnimations.DROP), Map.entry("hop", MockmonkeyAnimations.HOP),
                    Map.entry("slip", MockmonkeyAnimations.HOP), Map.entry("jump", MockmonkeyAnimations.HOP),
                    Map.entry("wobble", MockmonkeyAnimations.WOBBLE), Map.entry("rage", MockmonkeyAnimations.RAGE),
                    Map.entry("pounce", MockmonkeyAnimations.POUNCE), Map.entry("rake", MockmonkeyAnimations.RAKE),
                    Map.entry("barrage", MockmonkeyAnimations.BARRAGE), Map.entry("slam", MockmonkeyAnimations.SLAM),
                    Map.entry("frenzy", MockmonkeyAnimations.FRENZY),
                    // It has the arrow in its hand instead of a stone, and throws it the same way.
                    Map.entry("catch", MockmonkeyAnimations.STONE)),
            MockmonkeyAnimations.EAT, null);
    private static final Set<String> WITH_STONE = Set.of("stone", "three", "barrage");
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

    /** The usual movements, sneaking, and stone that is only there while it throws. */
    private static final class Model extends BeastModel<State> {
        /** One cycle of sneaking, in the game's walk position, which goes up by 4 for each block. */
        private static final float SNEAK_CYCLE = 5 / 0.7F / 16 * 4;

        private final KeyframeAnimation sneak;
        private final ModelPart head;
        private final ModelPart leftStone;
        private final ModelPart rightStone;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            sneak = MockmonkeyAnimations.SNEAK.bake(root);
            head = root.createPartLookup().apply("head");
            leftStone = root.createPartLookup().apply("stone_l");
            rightStone = root.createPartLookup().apply("stone_r");
        }

        @Override
        public void setupAnim(State state) {
            boolean hasStone = state.attack != null && WITH_STONE.contains(state.attack);
            leftStone.visible = hasStone;
            rightStone.visible = hasStone;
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
