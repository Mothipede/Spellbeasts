package dev.spellbeasts.client.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

/** Draws all three Binders. They share one texture. */
final class BinderRenderer<T extends Binder> extends BeastRenderer<T, BinderRenderState> {
    /** @param kind {@code catcher}, {@code guard} or {@code scribe} */
    BinderRenderer(EntityRendererProvider.Context context, String kind, List<Attack> attacks, BeastAnimations animations) {
        super(context, Spellbeasts.id("binder"), attacks,
                new BinderModel(context.bakeLayer(BinderClientModule.BINDER), kind, animations), 0.5F);
    }

    @Override
    public BinderRenderState createRenderState() {
        return new BinderRenderState();
    }

    @Override
    public void extractRenderState(T binder, BinderRenderState state, float partialTicks) {
        super.extractRenderState(binder, state, partialTicks);
        // As for the beasts: one that is called "B" shows the second skin.
        state.isSecond = Component.literal("B").equals(binder.getCustomName());
        if (binder instanceof Guard guard) {
            state.jammed.copyFrom(guard.jammedAnimation);
        }
    }
}
