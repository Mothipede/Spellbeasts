package dev.spellbeasts.client.beast.gonecat;

import dev.spellbeasts.beast.gonecat.GoneCat;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.jspecify.annotations.Nullable;

/** Draws the Gone Cat, and nothing of it but its eyes while it is unseen. */
final class GoneCatRenderer extends BeastRenderer<GoneCat, GoneCatRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            GoneCatAnimations.IDLE,
            new Gait(GoneCatAnimations.WALK, 12, 0.58F),
            new Gait(GoneCatAnimations.RUN, 13, 0.32F),
            GoneCatAnimations.OPEN,
            GoneCatAnimations.DEATH,
            Map.of("pounce", GoneCatAnimations.POUNCE, "rake", GoneCatAnimations.RAKE));
    private static final float SHADOW = 0.35F;

    GoneCatRenderer(EntityRendererProvider.Context context) {
        super(context, GoneCatModule.TYPE,
                new BeastModel<>(context.bakeLayer(GoneCatClientModule.LAYER), ANIMATIONS, "neck"), SHADOW);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GoneCat cat, State state, float partialTicks) {
        super.extractRenderState(cat, state, partialTicks);
        state.unseen = cat.isUnseen();
        if (state.unseen) {
            // Not vanilla's kind of invisible, which hides the glowing parts too and shows a ghost to spectators.
            state.isInvisible = false;
            state.displayFireAnimation = false;
            state.outlineColor = 0;
            state.nameTag = null;
            state.scoreText = null;
        }
    }

    @Override
    protected @Nullable RenderType getRenderType(State state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
        return state.unseen ? null : super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
    }

    @Override
    protected float getShadowRadius(State state) {
        return state.unseen ? 0 : super.getShadowRadius(state);
    }

    @Override
    protected @Nullable String glow(State state) {
        // The glow is only its eyes, which open before a pounce.
        return state.unseen && !"pounce".equals(state.attack) ? null : super.glow(state);
    }

    static final class State extends BeastRenderState {
        private boolean unseen;
    }
}
