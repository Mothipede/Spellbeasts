package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.binder.KeymasterAnimations;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws a shapeshifter as itself: the shape of the Keymaster without his keys, in white robes with the colour of its lands. */
final class ShapeshifterRenderer extends BeastRenderer<Shapeshifter, ShapeshifterRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            KeymasterAnimations.IDLE,
            new Gait(KeymasterAnimations.WALK, 16, 0.56F),
            null,
            KeymasterAnimations.OPEN,
            KeymasterAnimations.DEATH,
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
            Function<String, ModelPart> parts = root.createPartLookup();
            List.of("keys", "great_key", "chain_a").forEach(part -> parts.apply(part).visible = false);
        }
    }
}
