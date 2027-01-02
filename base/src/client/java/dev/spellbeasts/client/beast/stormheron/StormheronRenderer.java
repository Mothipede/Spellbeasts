package dev.spellbeasts.client.beast.stormheron;

import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import dev.spellbeasts.client.boss.longthunder.LongThunderAnimations;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/**
 * Puts the Storm Heron's shape, animations and textures together. Its quills light up while it calls. It has the shape and the
 * movements of Long Thunder, and its own for what it does in its fight.
 */
final class StormheronRenderer extends PlainBeastRenderer<Stormheron> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            LongThunderAnimations.IDLE,
            new Gait(LongThunderAnimations.WALK, 22 * StormheronClientModule.SCALE, 0.6F),
            null,
            LongThunderAnimations.OPEN,
            LongThunderAnimations.DEATH,
            StormheronAnimations.ALL,
            StormheronAnimations.EAT, StormheronAnimations.SLEEP);

    StormheronRenderer(EntityRendererProvider.Context context) {
        super(context, StormheronModule.TYPE,
                new BeastModel<>(context.bakeLayer(StormheronClientModule.LAYER), ANIMATIONS, "neck_1"), 0.7F);
    }

    @Override
    protected @Nullable String flare(BeastRenderState state) {
        // What it has called is still in it when it dives.
        return state.attack != null && (state.attack.startsWith("call") || state.attack.equals("dive")) ? "calling" : null;
    }
}
