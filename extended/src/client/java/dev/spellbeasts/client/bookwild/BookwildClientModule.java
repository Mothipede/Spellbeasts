package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.particle.FallingLeavesParticle;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;

/** What only the client needs for the Bookwild: how ink looks and how paper scraps fall. The rest is models and textures. */
public final class BookwildClientModule {
    private BookwildClientModule() {
    }

    public static void register() {
        // The ordinary fluid renderer, so shader packs treat ink like any other fluid.
        FluidRenderingRegistry.register(BookwildBlocks.INK_FLUID, new FluidModel.Unbaked(
            new Material(Spellbeasts.id("block/ink_still")), new Material(Spellbeasts.id("block/ink_flow")), null, null));
        RunesilverLayer.register();
        // Scraps tumble down the way cherry petals do.
        ParticleProviderRegistry.getInstance().register(BookwildModule.PAGE_SCRAP, FallingLeavesParticle.CherryProvider::new);
    }
}
