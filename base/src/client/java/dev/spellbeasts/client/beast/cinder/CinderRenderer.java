package dev.spellbeasts.client.beast.cinder;

import dev.spellbeasts.beast.cinder.Cinder;
import dev.spellbeasts.beast.cinder.CinderModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/** Puts Old Cinder's shape, animations and textures together. Its fire goes out while it is open. */
final class CinderRenderer extends PlainBeastRenderer<Cinder> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(CinderAnimations.ALL,
            new Gait(CinderAnimations.WALK, 21, 0.56F), new Gait(CinderAnimations.RUN, 25, 0.36F));

    CinderRenderer(EntityRendererProvider.Context context) {
        super(context, CinderModule.TYPE, new BeastModel<>(context.bakeLayer(CinderClientModule.LAYER), ANIMATIONS, "neck"), 1.1F);
    }

    @Override
    protected @Nullable String glow(BeastRenderState state) {
        return state.isOpen && !state.isRare ? null : super.glow(state);
    }
}
