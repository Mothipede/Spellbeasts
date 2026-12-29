package dev.spellbeasts.client.beast.rockbeetle;

import dev.spellbeasts.beast.rockbeetle.RockBeetle;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Gritbeetle's shape, animations and textures together, and lights up its belly while its mouth is full. */
final class RockBeetleRenderer extends BeastRenderer<RockBeetle, RockBeetleRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RockBeetleAnimations.IDLE,
            new Gait(RockBeetleAnimations.WALK, 9, 0.6F),
            null,
            RockBeetleAnimations.OPEN,
            RockBeetleAnimations.DEATH,
            Map.of("bite", RockBeetleAnimations.BITE, "spew", RockBeetleAnimations.SPEW, "rush", RockBeetleAnimations.RUSH,
                    "rockfall", RockBeetleAnimations.ROCKFALL, "rampage", RockBeetleAnimations.RAMPAGE, "shatter", RockBeetleAnimations.SHATTER));

    RockBeetleRenderer(EntityRendererProvider.Context context) {
        super(context, RockBeetleModule.TYPE, new BeastModel<>(context.bakeLayer(RockBeetleClientModule.LAYER), ANIMATIONS, "head"), 0.9F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RockBeetle beetle, State state, float partialTicks) {
        super.extractRenderState(beetle, state, partialTicks);
        state.isFull = beetle.isFull();
    }

    /** Not {@code _rare_glow}, the usual name: that one would be drawn whatever it has in its belly. */
    @Override
    protected String glow(State state) {
        return "rock_beetle" + (state.isRare ? "_crystal" : "") + (state.isFull ? "_full" : "") + "_glow";
    }

    /** Adds whether it has just eaten. */
    static final class State extends BeastRenderState {
        private boolean isFull;
    }
}
