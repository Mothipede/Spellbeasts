package dev.spellbeasts.client.beast.razorback;

import dev.spellbeasts.beast.razorback.Razorback;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Razorback's shape, animations and textures together. */
final class RazorbackRenderer extends BeastRenderer<Razorback, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RazorbackAnimations.IDLE,
            new Gait(RazorbackAnimations.WALK, 8, 0.6F),
            null,
            RazorbackAnimations.OPEN,
            RazorbackAnimations.DEATH,
            Map.of("charge", RazorbackAnimations.CHARGE, "sweep", RazorbackAnimations.SWEEP, "kick", RazorbackAnimations.KICK,
                    "rampage", RazorbackAnimations.RAMPAGE, "quake", RazorbackAnimations.QUAKE, "sword_spin", RazorbackAnimations.SWORD_SPIN),
            RazorbackAnimations.EAT, RazorbackAnimations.SLEEP);

    RazorbackRenderer(EntityRendererProvider.Context context) {
        super(context, RazorbackModule.TYPE,
                new BeastModel<>(context.bakeLayer(RazorbackClientModule.LAYER), ANIMATIONS, "head"), 0.7F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}
