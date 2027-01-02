package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.WoodSet;
import java.util.List;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.object.boat.BoatModel;
import net.minecraft.client.particle.FallingLeavesParticle;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.block.Block;

/** What only the client needs for the Bookwild: how ink looks and how paper scraps fall. The rest is models and textures. */
public final class BookwildClientModule {
    private BookwildClientModule() {
    }

    public static void register() {
        ToxicAir.register();
        ToxicFog.register();
        RunesilverTridentModel.register();
        // The ordinary fluid renderer, so shader packs treat ink like any other fluid.
        FluidRenderingRegistry.register(BookwildBlocks.INK_FLUID, new FluidModel.Unbaked(
            new Material(Spellbeasts.id("block/ink_still")), new Material(Spellbeasts.id("block/ink_flow")), null, null));
        // Scraps tumble down the way cherry petals do.
        ParticleProviderRegistry.getInstance().register(BookwildModule.PAGE_SCRAP, FallingLeavesParticle.CherryProvider::new);
        // The game's leaf litter is grey and gets its colour from here. Our items have the same colours in their files.
        litter(BookwildBlocks.CRIMSON_LITTER, 0xFFD23A33);
        litter(BookwildBlocks.WHITE_LITTER, 0xFFFFFBF4);
        litter(BookwildBlocks.GOLDEN_LITTER, 0xFFF2B93C);
        for (WoodSet wood : WoodSet.ALL) {
            boat(wood.boat, "boat/" + wood.name, BoatModel::createBoatModel);
            boat(wood.chestBoat, "chest_boat/" + wood.name, BoatModel::createChestBoatModel);
        }
    }

    private static void litter(Block block, int colour) {
        BlockColorRegistry.register(List.of(BlockTintSources.constant(colour)), block);
    }

    /** The name of the model also says where its picture is. */
    private static void boat(EntityType<? extends AbstractBoat> type, String model, ModelLayerRegistry.TexturedLayerDefinitionProvider shape) {
        ModelLayerLocation layer = new ModelLayerLocation(Spellbeasts.id(model), "main");
        ModelLayerRegistry.registerModelLayer(layer, shape);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type, context -> new BoatRenderer(context, layer));
    }
}
