package dev.spellbeasts.client.boss.slowwinter;

import dev.spellbeasts.boss.slowwinter.IceKerb;
import dev.spellbeasts.client.BlockThingRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.level.block.Blocks;

/** Draws a piece of the kerb as a block of ice that shoots up out of the floor. */
final class IceKerbRenderer extends BlockThingRenderer<IceKerb> {
    private static final float RISES_IN = 3;

    IceKerbRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void extractRenderState(IceKerb kerb, State state, float partialTicks) {
        super.extractRenderState(kerb, state, partialTicks);
        // The pieces of a slanting kerb overlap. At the same size their faces would flicker.
        float size = 1 - 0.015F * Math.floorMod(kerb.getId(), 5);
        float risen = Math.min(1, state.ageInTicks / RISES_IN);
        show(state, Blocks.PACKED_ICE.defaultBlockState(), size, (risen - 0.5F) * size);
    }
}
