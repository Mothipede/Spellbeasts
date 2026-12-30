package dev.spellbeasts.client.beast.riptail;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.riptail.RiptailStone;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

/** Draws the thrown stone: it spins as it skips, and bobs where it waits to be taken. */
final class RiptailStoneRenderer extends ThingRenderer<RiptailStone, RiptailStoneRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/riptail_stone/riptail_stone.png");

    RiptailStoneRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(RiptailClientModule.STONE_LAYER), RiptailStoneRenderer::movements));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RiptailStone stone, State state, float partialTicks) {
        super.extractRenderState(stone, state, partialTicks);
        state.isFlying = stone.isFlying();
    }

    @Override
    protected Identifier skin(State state) {
        return TEXTURE;
    }

    /** What the renderer needs to know about a stone in one frame. */
    static final class State extends EntityRenderState {
        private boolean isFlying;
    }

    /** Its two movements, one at a time. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation bob = RiptailStoneAnimations.IDLE.bake(root);
        KeyframeAnimation fly = RiptailStoneAnimations.FLY.bake(root);
        return state -> (state.isFlying ? fly : bob).apply(age(state), 1);
    }
}
