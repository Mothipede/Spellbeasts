package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws a shapeshifter as itself: an empty hooded robe, white with the colour of its lands. */
final class ShapeshifterRenderer extends BeastRenderer<Shapeshifter, ShapeshifterRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            ShapeshifterAnimations.IDLE,
            new Gait(ShapeshifterAnimations.WALK, 24, 1),
            null,
            ShapeshifterAnimations.OPEN,
            ShapeshifterAnimations.DEATH,
            Map.of());

    ShapeshifterRenderer(EntityRendererProvider.Context context) {
        super(context, ShapeshifterModule.SHAPESHIFTER, new Model(context.bakeLayer(ShapeshifterClientModule.SHAPESHIFTER)), 0.5F);
    }

    @Override
    protected String skin(State state) {
        return "shapeshifter_" + state.lands.getSerializedName();
    }

    @Override
    protected String glow(State state) {
        return skin(state) + "_glow";
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Shapeshifter shapeshifter, State state, float partialTicks) {
        super.extractRenderState(shapeshifter, state, partialTicks);
        Lands lands = shapeshifter.lands();
        state.lands = lands == null ? Lands.WHITE_GROVE : lands;
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        private Lands lands;
    }

    private static final class Model extends BeastModel<State> {
        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            // Only The Founder has these.
            root.createPartLookup().apply("ring").visible = false;
            FounderRenderer.bossParts(root).values().forEach(part -> part.visible = false);
        }
    }
}
