package dev.spellbeasts.client.beast.emberwolf;

import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Emberwolf's shape, animations and textures together. */
final class EmberwolfRenderer extends BeastRenderer<Emberwolf, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            EmberwolfAnimations.IDLE,
            new Gait(EmberwolfAnimations.WALK, 9, 0.55F),
            new Gait(EmberwolfAnimations.RUN, 11, 0.34F),
            EmberwolfAnimations.OPEN,
            EmberwolfAnimations.DEATH,
            Map.of("lunge", EmberwolfAnimations.LUNGE, "snap", EmberwolfAnimations.SNAP));

    EmberwolfRenderer(EntityRendererProvider.Context context) {
        super(context, EmberwolfModule.TYPE,
                new BeastModel<>(context.bakeLayer(EmberwolfClientModule.LAYER), ANIMATIONS, "neck"), 0.5F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}
