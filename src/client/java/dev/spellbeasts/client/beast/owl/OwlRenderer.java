package dev.spellbeasts.client.beast.owl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.owl.Owl;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Draws the Dreadowl on foot and in flight. */
final class OwlRenderer extends BeastRenderer<Owl, OwlRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(OwlAnimations.ALL, new Gait(OwlAnimations.WALK, 11, 0.6F));

    /** Its eyes flare up this many ticks before it strikes: just when its aim is fixed. */
    private static final int FLARE_BEFORE = 6;
    /** The tick of the stare in which its wings are spread. */
    private static final int WINGS_SPREAD = 10;

    OwlRenderer(EntityRendererProvider.Context context) {
        super(context, OwlModule.TYPE, new BeastModel<>(context.bakeLayer(OwlClientModule.LAYER), ANIMATIONS, "head"), 0.55F);
        addLayer(new FlareLayer(this));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected float flight(Owl owl, float partialTicks) {
        return owl.flight(partialTicks);
    }

    @Override
    public void extractRenderState(Owl owl, State state, float partialTicks) {
        super.extractRenderState(owl, state, partialTicks);
        Attack attack = owl.shownAttack();
        float tick = attack == null ? 0 : owl.actionAnimation.getTimeInMillis(state.ageInTicks) / 50F;
        boolean isDive = attack != null && (attack.name().equals("swoop") || attack.name().equals("snatch"));
        boolean isStare = attack != null && attack.name().equals("stare");
        state.flares = (isDive || isStare) && tick >= attack.windUp() - FLARE_BEFORE && tick < attack.windUp() + attack.active();
        state.wingsShine = isStare && tick >= WINGS_SPREAD && tick < attack.windUp() + attack.active();
    }

    /** With how much it is flying, and what lights up. */
    static final class State extends BeastRenderState {
        private boolean flares;
        private boolean wingsShine;
    }

    /**
     * What lights up in an attack, over the usual glow: its eyes, wide open, when it fixes its aim and when it blinds, and before that
     * the eyes on the wings of a rare one.
     */
    private static final class FlareLayer extends RenderLayer<State, BeastModel<State>> {
        private FlareLayer(RenderLayerParent<State, BeastModel<State>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            if (!state.flares && !state.wingsShine || state.isInvisible || state.deathTime > 0) {
                return;
            }
            // The flare of a rare one has the eyes on its wings in it: in a dive all four light up at once.
            String name = "owl" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "") + (state.flares ? "_flare" : "_spots");
            Identifier glow = Spellbeasts.id("textures/entity/owl/" + name + "_glow.png");
            collector.order(2).submitModel(getParentModel(), state, pose, RenderTypes.eyes(glow), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}
