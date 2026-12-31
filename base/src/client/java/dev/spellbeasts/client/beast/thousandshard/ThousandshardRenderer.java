package dev.spellbeasts.client.beast.thousandshard;

import dev.spellbeasts.beast.thousandshard.Thousandshard;
import dev.spellbeasts.beast.thousandshard.ThousandshardModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Puts the shape, animations and textures of Thousandshard together, and lets the back of its body follow the front. */
final class ThousandshardRenderer extends BeastRenderer<Thousandshard, ThousandshardRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(ThousandshardAnimations.ALL, new Gait(ThousandshardAnimations.WALK, 13, 0.5F));
    /** The first piece that follows, the pieces after it, and all pieces of its body. */
    private static final int FIRST = 5;
    private static final int PIECES = 6;
    private static final int BODY = 11;
    private static final int MOST_CRYSTALS = 2;
    private static final double LONG = 3;

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        /** How far each piece is turned away from the one before it, in degrees. */
        private final float[] bends = new float[PIECES];
        private boolean isBare;
        private boolean isUnderground;
    }

    ThousandshardRenderer(EntityRendererProvider.Context context) {
        super(context, ThousandshardModule.TYPE, new Model(context.bakeLayer(ThousandshardClientModule.LAYER)), 1);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Thousandshard beast, State state, float partialTicks) {
        super.extractRenderState(beast, state, partialTicks);
        float ahead = state.bodyRot;
        for (int i = 0; i < PIECES; i++) {
            float yaw = beast.trail.yaw(i, partialTicks);
            state.bends[i] = Mth.wrapDegrees(yaw - ahead);
            ahead = yaw;
        }
        state.isBare = beast.isBare();
        state.isUnderground = beast.isUnderground();
    }

    /** Nothing in the ground throws one on it. */
    @Override
    protected float getShadowRadius(State state) {
        return state.isUnderground ? 0 : super.getShadowRadius(state);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Thousandshard beast, float partialTicks) {
        return super.getBoundingBoxForCulling(beast, partialTicks).inflate(LONG, 0, LONG);
    }

    private static final class Model extends BeastModel<State> {
        private final ModelPart middle;
        private final List<ModelPart> pieces;
        private final List<ModelPart> crystals;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            var find = root.createPartLookup();
            middle = find.apply("seg_4");
            pieces = IntStream.range(FIRST, FIRST + PIECES).mapToObj(i -> find.apply("seg_" + i)).toList();
            crystals = IntStream.range(0, BODY * MOST_CRYSTALS).mapToObj(i -> find.apply("crystal_" + i / MOST_CRYSTALS + "_" + i % MOST_CRYSTALS))
                    .filter(Objects::nonNull).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.deathTime == 0) {
                // A piece that hangs on one that points up or down can't bend sideways without breaking off.
                float down = middle.xRot;
                for (int i = 0; i < PIECES; i++) {
                    pieces.get(i).yRot += state.bends[i] * Mth.DEG_TO_RAD * Math.max(0, Mth.cos(down));
                    down += pieces.get(i).xRot;
                }
            }
            crystals.forEach(crystal -> crystal.visible = !state.isBare);
        }
    }
}
