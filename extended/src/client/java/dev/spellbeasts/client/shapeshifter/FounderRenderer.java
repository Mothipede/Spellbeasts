package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.shapeshifter.Founder;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Draws The Founder, who crumbles without end. Before it turns into a boss, its rune becomes that of the boss's lands and it flies to
 * pieces, and after the boss it comes back out of them.
 */
final class FounderRenderer extends BeastRenderer<Founder, FounderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            FounderAnimations.IDLE,
            new Gait(FounderAnimations.WALK, 24, 1),
            null,
            FounderAnimations.OPEN,
            FounderAnimations.DEATH,
            Map.of("cuts", FounderAnimations.CUTS, "sweep", FounderAnimations.SWEEP,
                    "rain", FounderAnimations.RAIN, "slam", FounderAnimations.SLAM));

    /** So many skins, {@code founder_gone_1} and so on, lead from whole to gone. */
    private static final int GONE = 6;
    private static final int FLIES_APART_FOR = 14;
    private static final float DIES_FOR = 20;

    FounderRenderer(EntityRendererProvider.Context context) {
        super(context, ShapeshifterModule.FOUNDER, new Model(context.bakeLayer(ShapeshifterClientModule.FOUNDER)), 0.5F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Founder founder, State state, float partialTicks) {
        super.extractRenderState(founder, state, partialTicks);
        state.next = founder.lands();
        state.changing = founder.changing() == 0 ? 0 : founder.changing() + partialTicks;
        state.gone = gone(state, Math.min(founder.backFor() + partialTicks, Founder.COMES_BACK_FOR));
        // It stands in its own light, like a super rare boss.
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    /** How much of it has come off, from 0 to 1. */
    private static float gone(State state, float backFor) {
        float dies = state.deathTime / DIES_FOR;
        float comesBack = 1 - backFor / Founder.COMES_BACK_FOR;
        float fliesApart = state.changing == 0 ? 0 : 1 - (Founder.CHANGES_FOR - state.changing) / FLIES_APART_FOR;
        return Math.clamp(Math.max(dies, Math.max(comesBack, fliesApart)), 0, 1);
    }

    @Override
    protected String skin(State state) {
        int gone = Math.round(state.gone * GONE);
        return gone == 0 ? "founder" : "founder_gone_" + gone;
    }

    @Override
    protected String glow(State state) {
        return skin(state) + "_glow";
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        /** For how many ticks it has been changing into the boss of these lands, or 0. */
        private float changing;
        private Lands next;
        private float gone;
    }

    private static final class Model extends BeastModel<State> {
        private static final int SCRAPS = 40;
        /** Ticks until a scrap is gone and the next one breaks off in its place. */
        private static final float SCRAP_LIVES = 50;
        /** Spreads them evenly over that time, however many there are, so that they never come all at once. */
        private static final float GOLDEN_RATIO = 0.618034F;
        /** When the rune begins to change, and when it is that of the next boss. */
        private static final int RUNE_TURNS = 14;
        private static final int RUNE_STOPS = 42;
        private static final float RUNE_SLOWS = 90;

        private final KeyframeAnimation change;
        private final ModelPart ownRune;
        /** In the order of {@link Lands}. */
        private final List<ModelPart> runes;
        private final List<ModelPart> scraps;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            change = FounderAnimations.CHANGE.bake(root);
            Function<String, ModelPart> parts = root.createPartLookup();
            ownRune = parts.apply("rune_own");
            runes = IntStream.rangeClosed(1, Lands.values().length).mapToObj(i -> parts.apply("rune_" + i)).toList();
            scraps = IntStream.rangeClosed(1, SCRAPS).mapToObj(i -> parts.apply("scrap_" + i)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.changing > 0) {
                resetPose();
                change.apply((long) (state.changing * 50), 1);
            }
            int shown = rune(state);
            ownRune.visible = shown < 0;
            for (int i = 0; i < runes.size(); i++) {
                runes.get(i).visible = i == shown;
            }
            for (int i = 0; i < SCRAPS; i++) {
                float age = state.ageInTicks / SCRAP_LIVES + i * GOLDEN_RATIO;
                breakOff(scraps.get(i), age - Mth.floor(age), i, state);
            }
        }

        /** Runs through the runes, slower and slower, up to that of the next boss. -1 stands for its own. */
        private int rune(State state) {
            if (state.changing < RUNE_TURNS) {
                return -1;
            }
            float left = Math.max(0, RUNE_STOPS - state.changing);
            return Math.floorMod(state.next.ordinal() - (int) (left * left / RUNE_SLOWS), runes.size());
        }

        /** Up and away from its broken side, and behind it when it moves. @param done from 0, still on the robe, to 1, gone */
        private static void breakOff(ModelPart scrap, float done, int number, State state) {
            float far = done * (1 + 2 * state.gone);
            scrap.x -= far * (4 + number % 5 * 2);
            scrap.y -= far * (8 + number % 4 * 3);
            scrap.z += far * ((number % 3 - 1) * 4 + 16 * state.walkAnimationSpeed);
            scrap.xRot += done * 2;
            scrap.zRot += done * 3;
            scrap.xScale = scrap.yScale = Math.min(1, Math.min(done * 10, (1 - done) * 3)) * (1 + 0.5F * state.gone);
        }
    }
}
