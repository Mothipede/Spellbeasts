package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.shapeshifter.Founder;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Draws The Founder: a shapeshifter with the six tablets in a ring behind it. Before it turns into a boss, what it has of that boss grows
 * out of it. When it fights as itself it has something of all six.
 */
final class FounderRenderer extends BeastRenderer<Founder, FounderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            ShapeshifterAnimations.IDLE,
            new Gait(ShapeshifterAnimations.WALK, 24, 1),
            null,
            ShapeshifterAnimations.OPEN,
            ShapeshifterAnimations.DEATH,
            Map.of("cuts", ShapeshifterAnimations.CUTS, "sweep", ShapeshifterAnimations.SWEEP,
                    "rain", ShapeshifterAnimations.RAIN, "slam", ShapeshifterAnimations.SLAM));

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
        state.isItself = founder.isItself() || founder.deathTime > 0;
        state.next = founder.lands();
        state.changing = founder.changing() == 0 ? 0 : founder.changing() + partialTicks;
        // It stands in its own light, like a super rare boss.
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    /** What it has of each boss, by the lands that the boss is from. */
    static Map<Lands, ModelPart> bossParts(ModelPart root) {
        Function<String, ModelPart> parts = root.createPartLookup();
        return Arrays.stream(Lands.values()).collect(Collectors.toMap(lands -> lands, lands -> parts.apply("as_" + lands.getSerializedName())));
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        private boolean isItself;
        /** For how many ticks it has been changing into the boss of these lands, or 0. */
        private float changing;
        private @Nullable Lands next;
    }

    private static final class Model extends BeastModel<State> {
        private static final int GROWS_FROM = 32;
        private static final int GROWS_FOR = 14;
        /** How much larger the tablet of the next boss gets. */
        private static final float STANDS_OUT = 0.4F;

        private final KeyframeAnimation wait;
        private final KeyframeAnimation change;
        private final ModelPart halo;
        private final Map<Lands, ModelPart> bosses;
        private final Function<String, ModelPart> parts;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            wait = ShapeshifterAnimations.WAIT.bake(root);
            change = ShapeshifterAnimations.CHANGE.bake(root);
            parts = root.createPartLookup();
            halo = parts.apply("halo");
            bosses = bossParts(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            bosses.values().forEach(part -> part.visible = state.isItself);
            if (state.isItself) {
                return;
            }
            float turned = halo.yRot;
            resetPose();
            halo.yRot = turned;
            if (state.changing == 0 || state.next == null) {
                wait.apply((long) (state.ageInTicks * 50), 1);
                return;
            }
            change.apply((long) (state.changing * 50), 1);
            float grown = Mth.smoothstep(Math.clamp((state.changing - GROWS_FROM) / GROWS_FOR, 0, 1));
            ModelPart part = bosses.get(state.next);
            part.visible = grown > 0;
            part.xScale = part.yScale = part.zScale = grown;
            ModelPart tablet = parts.apply("shard_" + (state.next.ordinal() + 1) + "_turn");
            tablet.xScale = tablet.yScale = tablet.zScale = 1 + STANDS_OUT * grown;
        }
    }
}
