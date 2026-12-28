package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * The Bookwild: its blocks, items, terrain features and the page that leads there.
 *
 * <p>The shape of the land, the biomes and the ores are plain data in {@code data/spellbeasts}. Code only does what data
 * can't: dressing the cliffs as bookcases ({@link BookcaseFeature}) and the small sights ({@link SmallFindFeature}).
 */
public final class BookwildModule {
    /** The dimension. Compare with {@code level.dimension()} to know whether something is in the Bookwild. */
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, Spellbeasts.id("bookwild"));

    public static final ResourceKey<Biome> SHELF_CLIFFS = biome("shelf_cliffs");
    public static final ResourceKey<Biome> PAPER_FOREST = biome("paper_forest");
    public static final ResourceKey<Biome> INK_FEN = biome("ink_fen");
    public static final ResourceKey<Biome> BLANK_PAGE = biome("blank_page");

    /** A torn scrap of paper that drifts down from page leaves and through the air. */
    public static final SimpleParticleType PAGE_SCRAP = FabricParticleTypes.simple();

    private BookwildModule() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("page_scrap"), PAGE_SCRAP);
        BookwildSounds.register();
        BookwildBlocks.register();
        BookwildItems.register();
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("bookcases"), BookcaseFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("small_find"), SmallFindFeature.CODEC);
        Doorways.register();
    }

    private static ResourceKey<Biome> biome(String name) {
        return ResourceKey.create(Registries.BIOME, Spellbeasts.id(name));
    }
}