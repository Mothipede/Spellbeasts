package dev.spellbeasts.client.beast.rockbeetle;

import dev.spellbeasts.beast.rockbeetle.BeetleStone;
import dev.spellbeasts.client.BlockThingRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws a stone of the Gritbeetle as a small block that tumbles, or a big one that shakes and falls. */
final class BeetleStoneRenderer extends BlockThingRenderer<BeetleStone> {
    private static final float SMALL = 0.45F;
    private static final float BIG = 0.9F;

    BeetleStoneRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.25F;
    }

    @Override
    public void extractRenderState(BeetleStone stone, State state, float partialTicks) {
        super.extractRenderState(stone, state, partialTicks);
        tumble(state, stone.getDeltaMovement(), stone.turned(partialTicks));
        float size = stone.falls() ? BIG : SMALL;
        show(state, stone.stone(), size, size / 2);
    }
}
