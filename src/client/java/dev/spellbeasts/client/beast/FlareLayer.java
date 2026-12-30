package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * A second glow over the usual one that comes and goes with what the beast does: heat that flares up in an attack, venom that
 * runs out of a stinger. Drawn like the first, so shader packs treat it the same way.
 */
public final class FlareLayer<S extends BeastRenderState> extends RenderLayer<S, BeastModel<S>> {
    /** Fainter than this it can't be seen, so it isn't drawn. */
    private static final double FAINTEST = 0.02;

    /** How long it takes to fade after the blow, and after it was opened. */
    private static final float FADE = 10;
    /** How much of it stays while the beast is open. */
    private static final float WHILE_OPEN = 0.25F;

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

    /** The usual course of it: rises through the wind-up, is there in full for the blow, and fades. */
    public static float strength(Fighter fighter, float partialTicks) {
        float ticks = fighter.actionAnimation.getTimeInMillis(fighter.tickCount + partialTicks) / 50F;
        if (fighter.isOpen()) {
            return Math.max(WHILE_OPEN, 1 - ticks / FADE);
        }
        Attack attack = fighter.shownAttack();
        if (attack == null) {
            return 0;
        }
        float after = ticks - attack.windUp() - attack.active();
        return after > 0 ? Math.max(0, 1 - after / FADE) : Math.min(1, Mth.square(ticks / attack.windUp()));
    }

    /** The file name of the flare for this look, after the pattern of the other textures: {@code <id>_rare_b_flare.png}. */
    public static String name(String id, BeastRenderState state) {
        return id + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "") + "_flare";
    }
}
