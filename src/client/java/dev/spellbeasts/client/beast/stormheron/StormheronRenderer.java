package dev.spellbeasts.client.beast.stormheron;

import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/** Puts the Stormheron's shape, animations and textures together. Its crest and neck light up while it calls. */
final class StormheronRenderer extends BeastRenderer<Stormheron, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            StormheronAnimations.IDLE,
            new Gait(StormheronAnimations.WALK, 12, 0.6F),
            null,
            StormheronAnimations.OPEN,
            StormheronAnimations.DEATH,
            Map.of("call", StormheronAnimations.CALL, "call_triple", StormheronAnimations.CALL_TRIPLE, "spear", StormheronAnimations.SPEAR,
                    "call_cage", StormheronAnimations.CALL_CAGE, "call_march", StormheronAnimations.CALL_MARCH, "dive", StormheronAnimations.DIVE),
            StormheronAnimations.EAT, StormheronAnimations.SLEEP);

    StormheronRenderer(EntityRendererProvider.Context context) {
        super(context, StormheronModule.TYPE,
                new BeastModel<>(context.bakeLayer(StormheronClientModule.LAYER), ANIMATIONS, "head"), 0.5F);
    }

    @Override
    protected @Nullable String flare(BeastRenderState state) {
        // What it has called is still in it when it dives.
        return state.attack != null && (state.attack.startsWith("call") || state.attack.equals("dive")) ? "calling" : null;
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}