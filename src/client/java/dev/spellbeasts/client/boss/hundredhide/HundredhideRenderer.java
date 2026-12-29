package dev.spellbeasts.client.boss.hundredhide;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.hundredhide.Hundredhide;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.beast.anvilback.AnvilbackAnimations;
import dev.spellbeasts.client.beast.anvilback.OnItsBack;
import dev.spellbeasts.client.boss.longthunder.LongThunderAnimations;
import dev.spellbeasts.client.boss.oldcinder.OldCinderAnimations;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Draws Hundredhide with the renderer of the shape it has now, and folds one shape away before the next one unfolds. */
final class HundredhideRenderer extends EntityRenderer<Hundredhide, HundredhideRenderer.State> {
    private static final BeastAnimations WOLF = new BeastAnimations(
            OldCinderAnimations.IDLE,
            new Gait(OldCinderAnimations.WALK, 21, 0.56F),
            new Gait(OldCinderAnimations.RUN, 25, 0.36F),
            OldCinderAnimations.OPEN,
            OldCinderAnimations.DEATH,
            Map.of("fold_leap", HundredhideWolfAnimations.FOLD_LEAP, "run_through", HundredhideWolfAnimations.RUN_THROUGH,
                    "swipe", OldCinderAnimations.SWIPE));
    private static final BeastAnimations TORTOISE = new BeastAnimations(
            AnvilbackAnimations.IDLE,
            new Gait(AnvilbackAnimations.WALK, 8, 0.7F),
            null,
            AnvilbackAnimations.OPEN,
            AnvilbackAnimations.DEATH,
            // The covers of its shell clap shut for both.
            Map.of("page_stamp", HundredhideTortoiseAnimations.PAGE_STAMP, "slam_shut", HundredhideTortoiseAnimations.SLAM_SHUT,
                    "torn_pages", HundredhideTortoiseAnimations.SLAM_SHUT));
    private static final BeastAnimations HERON = new BeastAnimations(
            LongThunderAnimations.IDLE,
            new Gait(LongThunderAnimations.WALK, 22, 0.6F),
            null,
            LongThunderAnimations.OPEN,
            LongThunderAnimations.DEATH,
            // It writes with its beak for both.
            Map.of("quill_fan", HundredhideHeronAnimations.QUILL_FAN, "ink_bolt", HundredhideHeronAnimations.INK_BOLT,
                    "lined_paper", HundredhideHeronAnimations.INK_BOLT));

    /** When the change between two phases folds one shape away and unfolds the next one, in ticks. */
    private static final int PHASE_FOLDS_OUT = 10;
    private static final int PHASE_FOLDS_IN = 34;

    private final Map<Hundredhide.Shape, ShapeRenderer> renderers = new EnumMap<>(Hundredhide.Shape.class);

    HundredhideRenderer(EntityRendererProvider.Context context) {
        super(context);
        renderers.put(Hundredhide.Shape.WOLF, new ShapeRenderer(context, Hundredhide.Shape.WOLF, "hundredhide_wolf",
                new Model(context.bakeLayer(HundredhideClientModule.WOLF), WOLF, "neck",
                        HundredhideWolfAnimations.FOLD_OUT, HundredhideWolfAnimations.FOLD_IN), 1.1F));
        renderers.put(Hundredhide.Shape.TORTOISE, new ShapeRenderer(context, Hundredhide.Shape.TORTOISE, "hundredhide_tortoise",
                new Model(context.bakeLayer(HundredhideClientModule.TORTOISE), TORTOISE, "neck",
                        HundredhideTortoiseAnimations.FOLD_OUT, HundredhideTortoiseAnimations.FOLD_IN), 1.4F));
        renderers.put(Hundredhide.Shape.HERON, new ShapeRenderer(context, Hundredhide.Shape.HERON, "hundredhide_heron",
                new Model(context.bakeLayer(HundredhideClientModule.HERON), HERON, "neck_1",
                        HundredhideHeronAnimations.FOLD_OUT, HundredhideHeronAnimations.FOLD_IN), 0.9F));
    }

    /** What only this boss has to show. */
    static final class State extends BeastRenderState {
        private Hundredhide.Shape shape = Hundredhide.Shape.WOLF;
        /** Ticks since it began to fold away or to unfold, or below 0. */
        private float foldsOut;
        private float foldsIn;
        /** It is folded away completely. */
        private boolean isGone;
        /** How far the tortoise lies on its back, 0 to 1. */
        private float rolled;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Hundredhide beast, State state, float partialTicks) {
        state.shape = beast.shape();
        renderers.get(state.shape).extractRenderState(beast, state, partialTicks);
        state.rolled = beast.rolled(partialTicks);
        state.foldsOut = -1;
        state.foldsIn = -1;
        state.isGone = false;
        float ticks = state.action.getTimeInMillis(state.ageInTicks) / 50F;
        if ("fold".equals(state.attack)) {
            fold(state, ticks, 0, Hundredhide.FOLDED_AT);
        } else if (Boss.PHASE_CHANGE.name().equals(state.attack)) {
            fold(state, ticks, PHASE_FOLDS_OUT, PHASE_FOLDS_IN);
            // While it wakes, there is nothing yet that could be folded away.
            state.isGone |= beast.phase() == 0;
        }
    }

    /** The animations of the attacks don't know about folding, so the attack is taken out and the folding put in. */
    private static void fold(State state, float ticks, int out, int in) {
        state.attack = null;
        if (ticks >= in) {
            state.foldsIn = ticks - in;
        } else if (ticks >= out) {
            state.foldsOut = ticks - out;
            state.isGone = state.foldsOut >= HundredhideWolfAnimations.FOLD_OUT.lengthInSeconds() * 20;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.isGone) {
            renderers.get(state.shape).submit(state, poseStack, collector, camera);
        }
    }

    @Override
    protected float getShadowRadius(State state) {
        return state.isGone ? 0 : renderers.get(state.shape).getShadowRadius(state);
    }

    /** One shape with its textures, {@code textures/entity/<id>/<id>.png}. */
    private static final class ShapeRenderer extends BeastRenderer<Hundredhide, State> {
        private ShapeRenderer(EntityRendererProvider.Context context, Hundredhide.Shape shape, String id, Model model, float shadow) {
            super(context, Spellbeasts.id(id), shape.attacks(), model, shadow);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        /** Only so that the renderer around it may ask. */
        @Override
        protected float getShadowRadius(State state) {
            return super.getShadowRadius(state);
        }
    }

    /** A shape that can be folded up. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation foldOut;
        private final KeyframeAnimation foldIn;
        private final ModelPart whole;

        private Model(ModelPart root, BeastAnimations animations, String lookPart, AnimationDefinition foldOut, AnimationDefinition foldIn) {
            super(root, animations, lookPart);
            this.foldOut = foldOut.bake(root);
            this.foldIn = foldIn.bake(root);
            whole = root.getChild("whole");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.foldsOut >= 0) {
                foldOut.apply((long) (state.foldsOut * 50), 1);
            } else if (state.foldsIn >= 0) {
                foldIn.apply((long) (state.foldsIn * 50), 1);
            }
            if (state.shape == Hundredhide.Shape.TORTOISE) {
                OnItsBack.pose(whole, state, state.rolled);
            }
        }
    }
}
