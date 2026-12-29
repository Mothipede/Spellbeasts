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
 * What lights up on a beast only while it strikes, over its usual glow: a second glowing texture that fades in and out. That
 * way eye spots open wide and embers flare up, and a player can read from it how near the blow is.
 */
public final class FlareLayer<S extends BeastRenderState> extends RenderLayer<S, BeastModel<S>> {
    /** How long it takes to fade after the blow, and after it was opened. */
    private static final float FADE = 10;
    /** How much of it stays while the beast is open. */
    private static final float WHILE_OPEN = 0.25F;

    private final Function<S, Identifier> texture;
    private final ToDoubleFunction<S> strength;

    /**
     * @param texture  the glowing texture for this look
     * @param strength 0 to 1, usually from {@link #strength}
     */
    public FlareLayer(RenderLayerParent<S, BeastModel<S>> renderer, Function<S, Identifier> texture, ToDoubleFunction<S> strength) {
        super(renderer);
        this.texture = texture;
        this.strength = strength;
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

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        float shown = (float) strength.applyAsDouble(state);
        if (shown > 0 && !state.isInvisible && state.deathTime == 0) {
            collector.order(2).submitModel(getParentModel(), state, poseStack, RenderTypes.eyes(texture.apply(state)), light,
                    OverlayTexture.NO_OVERLAY, ARGB.white(shown), null, state.outlineColor);
        }
    }
}
