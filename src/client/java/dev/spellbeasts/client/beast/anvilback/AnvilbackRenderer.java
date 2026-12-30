package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.anvilback.Anvilback;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.beast.FlareLayer;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Puts the Anvilback's shape, animations and textures together, and rolls it onto its back and up again. */
final class AnvilbackRenderer extends BeastRenderer<Anvilback, AnvilbackRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            AnvilbackAnimations.IDLE,
            new Gait(AnvilbackAnimations.WALK, 8, 0.7F),
            null,
            AnvilbackAnimations.OPEN,
            AnvilbackAnimations.DEATH,
            Map.of("stamp", AnvilbackAnimations.STAMP, "butt", AnvilbackAnimations.BUTT, "boulder", AnvilbackAnimations.BOULDER,
                    "spin", AnvilbackAnimations.SPIN, "quake", AnvilbackAnimations.QUAKE, "rockslide", AnvilbackAnimations.ROCKSLIDE),
            AnvilbackAnimations.EAT, AnvilbackAnimations.SLEEP);

    private static final Identifier HOT = Spellbeasts.id("textures/entity/anvilback/anvilback_rare_hot.png");
    private static final Identifier HOT_B = Spellbeasts.id("textures/entity/anvilback/anvilback_rare_b_hot.png");
    /** The ticks of its three blows in the animation: the first, and from one to the next. */
    private static final int QUAKE_LANDS = 34;
    private static final int QUAKE_EVERY = 14;

    AnvilbackRenderer(EntityRendererProvider.Context context) {
        super(context, AnvilbackModule.TYPE, new Model(context.bakeLayer(AnvilbackClientModule.LAYER)), 0.9F);
        addLayer(new FlareLayer<>(this, state -> state.isSecond ? HOT_B : HOT, state -> state.isRare ? heat(state) : 0));
    }

    /** How far the fire in a rare one flares up, 0 to 1. The ticks are those of the animations. */
    private static double heat(State state) {
        double now = FlareLayer.ticks(state);
        double heat = switch (state.attack) {
            case "spin" -> FlareLayer.ramp(now, 8, 24) * FlareLayer.ramp(now, 108, 92);
            case "butt" -> FlareLayer.ramp(now, 3, 14) * FlareLayer.ramp(now, 30, 17);
            case "rockslide" -> FlareLayer.ramp(now, 11, 26) * FlareLayer.ramp(now, 54, 30);
            case "quake" -> quakeHeat(now);
            case null, default -> 0;
        };
        // A blow makes it spark up for a moment.
        return Math.max(heat, 0.7 * state.ringing);
    }

    /** Each blow drives the hammer deeper and lets more of the fire out. In between it dies down a little. */
    private static double quakeHeat(double now) {
        if (now < QUAKE_LANDS) {
            return 0.25 * now / QUAKE_LANDS;
        }
        int blow = Math.min((int) ((now - QUAKE_LANDS) / QUAKE_EVERY), 2);
        double since = now - QUAKE_LANDS - blow * QUAKE_EVERY;
        double most = (blow + 1) / 3.0;
        return blow < 2 ? most * (1 - 0.4 * since / QUAKE_EVERY) : FlareLayer.ramp(since, 28, 6);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Anvilback beast, State state, float partialTicks) {
        super.extractRenderState(beast, state, partialTicks);
        state.rolled = beast.rolled(partialTicks);
        state.ringing = beast.ringing(partialTicks);
    }

    /** Adds how far it lies on its back, and how much its shell rings from a blow. */
    static final class State extends BeastRenderState {
        private float rolled;
        private float ringing;
    }

    private static final class Model extends BeastModel<State> {
        /** How far and how fast a ringing shell shakes, in radians and radians a tick. */
        private static final float SHAKES = 0.06F;
        private static final float SHAKE_SPEED = 2.6F;

        private final ModelPart whole;
        private final ModelPart body;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck");
            whole = root.getChild("whole");
            body = whole.getChild("body");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            OnItsBack.pose(whole, state, state.rolled);
            body.zRot += Mth.sin(state.ageInTicks * SHAKE_SPEED) * SHAKES * state.ringing;
        }
    }
}
