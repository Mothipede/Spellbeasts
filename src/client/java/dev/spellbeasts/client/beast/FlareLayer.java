package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * A second glow over the usual one that comes and goes with what the beast does: heat that flares up in an attack, venom that
 * runs out of a stinger. Drawn like the first, so shader packs treat it the same way.
 */
public final class FlareLayer<S extends BeastRenderState> extends RenderLayer<S, BeastModel<S>> {
    /** Fainter than this it can't be seen, so it isn't drawn. */
    private static final double FAINTEST = 0.02;

    private final Function<S, Identifier> texture;
    private final ToDoubleFunction<S> brightness;

    /** @param brightness from 0, not there, to 1 */
    public FlareLayer(RenderLayerParent<S, BeastModel<S>> renderer, Function<S, Identifier> texture, ToDoubleFunction<S> brightness) {
        super(renderer);
        this.texture = texture;
        this.brightness = brightness;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        float bright = state.isInvisible || state.isAsleep() || state.deathTime > 0 ? 0 : (float) Math.clamp(brightness.applyAsDouble(state), 0, 1);
        if (bright > FAINTEST) {
            collector.order(2).submitModel(getParentModel(), state, pose, RenderTypes.eyes(texture.apply(state)), light, OverlayTexture.NO_OVERLAY,
                    ARGB.white(bright), null, state.outlineColor);
        }
    }

    /** How long the attack or the open state that is shown has been going, in ticks. */
    public static double ticks(BeastRenderState state) {
        return state.action.getTimeInMillis(state.ageInTicks) / 50.0;
    }

    /** Rises evenly from 0 to 1 between two moments, and falls if the first is the later one. */
    public static double ramp(double now, double from, double to) {
        return Math.clamp((now - from) / (to - from), 0, 1);
    }
}
