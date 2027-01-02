package dev.spellbeasts.client.beast.mockmonkey;

import dev.spellbeasts.beast.mockmonkey.Mockmonkey;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** Puts the Mockmonkey's shape, animations and textures together. Its shoulders light up while it copies the player. */
final class MockmonkeyRenderer extends BeastRenderer<Mockmonkey, MockmonkeyRenderer.State> {
    private static final String HOP_ON_VINE = "swing_over";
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
                    Map.entry("frenzy", MockmonkeyAnimations.FRENZY), Map.entry("swing", MockmonkeyAnimations.SWING),
                    // A hop on a liana.
                    Map.entry(HOP_ON_VINE, MockmonkeyAnimations.SWING_OVER),
                    // It has the arrow in its hand instead of a stone, and throws it the same way.
                    Map.entry("catch", MockmonkeyAnimations.STONE)),
            MockmonkeyAnimations.EAT, null);
    private static final Set<String> WITH_STONE = Set.of("stone", "three");
    private static final Set<String> COPYING = Set.of("slip", "jump");

    /** The part of its swing in which it hangs in the air, in ticks. */
    private static final int SWING_FROM = 14;
    private static final int SWING_TO = 34;

    MockmonkeyRenderer(EntityRendererProvider.Context context) {
        super(context, MockmonkeyModule.TYPE, new Model(context.bakeLayer(MockmonkeyClientModule.LAYER)), 0.3F);
    }

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        private boolean sneaks;
        private int arrows;
        /** From its feet to where its liana hangs from, in pixels of the model. */
        private float vine;
        /** How far it leans on its liana, in radians. */
        private float lean;
        private boolean isSwinging;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Mockmonkey monkey, State state, float partialTicks) {
        super.extractRenderState(monkey, state, partialTicks);
        state.sneaks = monkey.isShiftKeyDown();
        state.arrows = monkey.arrows();
        state.vine = monkey.vine() * 16 / monkey.getScale();
        if ("hop".equals(state.attack) && state.vine > 0) {
            state.attack = HOP_ON_VINE;
        }
        float ticks = monkey.actionAnimation.getTimeInMillis(state.ageInTicks) / 50F;
        state.isSwinging = "swing".equals(state.attack) && ticks >= SWING_FROM && ticks <= SWING_TO;
        state.lean = monkey.swingAngle(ticks);
    }

    @Override
    protected String glow(State state) {
        boolean copies = state.sneaks || state.attack != null && COPYING.contains(state.attack);
        // Not named "_rare_glow", because then the shared renderer would always use that one, even while it copies.
        return "mockmonkey" + (state.isRare ? "_grey" : "") + (state.isSecond ? "_b" : "") + (copies ? "_copying" : "") + "_glow";
    }

    /** The usual movements, sneaking, and stone that is only there while it throws. */
    private static final class Model extends BeastModel<State> {
        /** One cycle of sneaking, in the game's walk position, which goes up by 4 for each block. */
        private static final float SNEAK_CYCLE = 5 / 0.7F / 16 * 4;
        /** In the model, in pixels: how high over the ground its liana begins, and how long it is. */
        private static final float VINE_FROM = 21;
        private static final float VINE_LENGTH = 120;

        private final KeyframeAnimation sneak;
        private final ModelPart head;
        private final ModelPart leftStone;
        private final ModelPart rightStone;
        /** The arrows in the back of a rare one, in the order in which it pulls them out. */
        private final List<ModelPart> arrows;
        private final List<ModelPart> spears;
        private final ModelPart whole;
        private final ModelPart vine;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            sneak = MockmonkeyAnimations.SNEAK.bake(root);
            head = root.createPartLookup().apply("head");
            leftStone = root.createPartLookup().apply("stone_l");
            rightStone = root.createPartLookup().apply("stone_r");
            arrows = Stream.of("rare_2", "rare_1", "rare_3", "rare_4").map(root.createPartLookup()).toList();
            spears = Stream.of("spear_l", "spear_r").map(root.createPartLookup()).toList();
            whole = root.createPartLookup().apply("whole");
            vine = root.createPartLookup().apply("vine");
        }

        @Override
        public void setupAnim(State state) {
            boolean hasStone = state.attack != null && WITH_STONE.contains(state.attack);
            leftStone.visible = hasStone;
            rightStone.visible = hasStone;
            spears.forEach(spear -> spear.visible = "barrage".equals(state.attack));
            vine.visible = "swing".equals(state.attack) || HOP_ON_VINE.equals(state.attack);
            if (!state.sneaks || state.attack != null || state.isOpen || state.deathTime > 0) {
                super.setupAnim(state);
                showArrows(state);
                if (state.isSwinging) {
                    whole.xRot = state.lean;
                }
                if (vine.visible) {
                    vine.yScale *= Math.max(0, state.vine - VINE_FROM) / VINE_LENGTH;
                }
                return;
            }
            resetPose();
            showArrows(state);
            // Stands still in the middle of a step, as a sneaking player does.
            sneak.apply((long) (state.walkAnimationPos / SNEAK_CYCLE * MockmonkeyAnimations.SNEAK.lengthInSeconds() * 1000), 1);
            head.yRot += Math.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
            head.xRot += Math.clamp(state.xRot, -40, 40) * Mth.DEG_TO_RAD;
        }

        private void showArrows(State state) {
            for (int i = 0; i < arrows.size(); i++) {
                arrows.get(i).visible = state.isRare && i >= arrows.size() - state.arrows;
            }
        }
    }
}
