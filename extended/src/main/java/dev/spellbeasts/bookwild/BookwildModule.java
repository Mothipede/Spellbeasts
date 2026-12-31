package dev.spellbeasts.bookwild;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;

/**
 * The Bookwild: its blocks, items, terrain features and the page that leads there.
 *
 * <p>The shape of the land, the biomes and the ores are plain data in {@code data/spellbeasts}. Code only does what data
 * can't: dressing the cliffs as bookcases ({@link BookcaseFeature}) and the small sights ({@link SmallFindFeature}).
 *
 * <p>For features that build on it:
 * <ul>
 * <li>Is this the Bookwild? {@code level.dimension() == BookwildModule.DIMENSION}. It is always late afternoon there, so nothing
 *     may wait for night or noon.
 * <li>Beasts and camps: use the four biome keys below, or list the biomes in a {@code spellbeasts:spawns/<id>} tag. The biomes
 *     have no vanilla mob spawns. Beasts never go through a page.
 * <li>Fortresses and arenas: add them as structures with {@code "terrain_adaptation"}; the terrain already honours it. Cases stand
 *     on y 47 and the ground before them is one step lower. The whole Blank Page biome is flat, and you stand at y 54.
 * <li>Moving players: {@link Doorways#enter} gives the trip in from any position and always leaves a way back.
 * </ul>
 */
public final class BookwildModule {
    /** The dimension. Compare with {@code level.dimension()} to know whether something is in the Bookwild. */
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, Spellbeasts.id("bookwild"));

    public static final ResourceKey<Biome> SHELF_CLIFFS = biome("shelf_cliffs");
    public static final ResourceKey<Biome> PAPER_FOREST = biome("paper_forest");
    public static final ResourceKey<Biome> INK_FEN = biome("ink_fen");
    public static final ResourceKey<Biome> BLANK_PAGE = biome("blank_page");
    public static final ResourceKey<Biome> BLACK_SPIRES = biome("black_spires");
    public static final ResourceKey<Biome> GOLDEN_PLAINS = biome("golden_plains");

    /** A torn scrap of paper that drifts down from page leaves and through the air. */
    public static final SimpleParticleType PAGE_SCRAP = FabricParticleTypes.simple();

    private BookwildModule() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("page_scrap"), PAGE_SCRAP);
        BookwildSounds.register();
        BookwildBlocks.register();
        CaveBlocks.register();
        CaveSpores.register();
        BookwildItems.register();
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("bookcases"), BookcaseFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("caves"), CaveFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("small_find"), SmallFindFeature.CODEC);
        Doorways.register();
        // Joins the core's /spellbeasts, which has the same permission.
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                Commands.literal(Spellbeasts.MOD_ID)
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("bookwild").executes(context -> travel(context.getSource())))));
    }

    /** {@code /spellbeasts bookwild}: goes there without bookshelves, or back home if used there. */
    private static int travel(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();
        if (level.dimension() == DIMENSION) {
            move(player, Doorways.leave(level, player, player.blockPosition()));
            return 1;
        }
        // Without a page there was no time yet to make the land, so the player waits here until it is ready.
        Doorways.prepareArrival(level, player.blockPosition()).thenRunAsync(() -> {
            if (player.level() == level && !player.hasDisconnected()) {
                move(player, Doorways.enter(level, player, player.blockPosition()));
            }
        }, level.getServer());
        return 1;
    }

    private static void move(ServerPlayer player, @Nullable TeleportTransition trip) {
        if (trip != null) {
            player.teleport(trip);
        }
    }

    private static ResourceKey<Biome> biome(String name) {
        return ResourceKey.create(Registries.BIOME, Spellbeasts.id(name));
    }
}
