package dev.spellbeasts.client.beast.kitefox;

import dev.spellbeasts.beast.kitefox.Kitefox;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Kitefox on foot and on the wind. */
final class KitefoxRenderer extends BeastRenderer<Kitefox, KitefoxRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(KitefoxAnimations.ALL, new Gait(KitefoxAnimations.WALK, 15, 0.48F));

    KitefoxRenderer(EntityRendererProvider.Context context) {
        super(context, KitefoxModule.TYPE, new BeastModel<>(context.bakeLayer(KitefoxClientModule.LAYER), ANIMATIONS, "neck"), 0.7F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected float flight(Kitefox fox, float partialTicks) {
        return fox.flight(partialTicks);
    }

    @Override
    public void extractRenderState(Kitefox fox, State state, float partialTicks) {
        super.extractRenderState(fox, state, partialTicks);
        state.wind = fox.wind();
    }

    /** The veins in its skins show how much wind is in them, so you see it fill up and let go. */
    @Override
    protected String shownGlow(State state) {
        return "kitefox" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "")
                + (state.wind == 2 ? "_charged_glow" : state.wind == 1 ? "_wind_glow" : "_glow");
    }

    /** With how much it is gliding, and {@link Kitefox#wind}. */
    static final class State extends BeastRenderState {
        private int wind;
    }
}
