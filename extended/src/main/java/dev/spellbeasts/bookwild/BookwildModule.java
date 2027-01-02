package dev.spellbeasts.bookwild;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.gate.GateTravel;
import java.util.Locale;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * The Bookwild: its blocks, items and terrain features. The portal that leads there is in {@code dev.spellbeasts.gate}.
 *
 * <p>The shape of the land, the biomes and the ores are plain data in {@code data/spellbeasts}. Code only does what data
 * can't: the caves ({@link CaveFeature}), the landmarks ({@link LandmarkFeature}) and the small sights ({@link SmallFindFeature}).
 *
 * <p>For features that build on it:
 * <ul>
 * <li>Is this the Bookwild? {@code level.dimension() == BookwildModule.DIMENSION}. It is always late afternoon there, so nothing
 *     may wait for night or noon.
 * <li>Beasts and camps: use the biome keys below, or list the biomes in a {@code spellbeasts:spawns/<id>} tag. The biomes
 *     have no vanilla mob spawns. Beasts never go through a page.
 * <li>Arenas: add them as structures with {@code "terrain_adaptation"}; the terrain already honours it. The
 *     golden plains are the flattest land.
 * <li>Moving players: {@link GateTravel#visit} takes them in from any position and always leaves a way back.
 * </ul>
 */
public final class BookwildModule {
    /** The dimension. Compare with {@code level.dimension()} to know whether something is in the Bookwild. */
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, Spellbeasts.id("bookwild"));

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
        WoodSet.register();
        RuinBlocks.register();
        CaveSpores.register();
        BookwildItems.register();
        // Their names in older versions.
        BuiltInRegistries.BLOCK.addAlias(Spellbeasts.id("thorny_black_log"), Spellbeasts.id("thorny_bleached_log"));
        BuiltInRegistries.ITEM.addAlias(Spellbeasts.id("thorny_black_log"), Spellbeasts.id("thorny_bleached_log"));
        BuiltInRegistries.BLOCK.addAlias(Spellbeasts.id("inkcap"), Spellbeasts.id("firecap"));
        BuiltInRegistries.ITEM.addAlias(Spellbeasts.id("inkcap"), Spellbeasts.id("firecap"));
        // One root made one stick, so nobody loses anything.
        BuiltInRegistries.ITEM.addAlias(Spellbeasts.id("runeroot_stick"), Spellbeasts.id("runeroot"));
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("caves"), CaveFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("small_find"), SmallFindFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("living_or_dead_tree"), LivingOrDeadTreeFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Spellbeasts.id("landmark"), LandmarkFeature.CODEC);
        Registry.register(BuiltInRegistries.TREE_DECORATOR_TYPE, Spellbeasts.id("thorny_ends"), ThornyEndsDecorator.TYPE);
        // Joins the core's /spellbeasts, which has the same permission.
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                Commands.literal(Spellbeasts.MOD_ID)
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(tour("rune_wilds"))
                        // Its name in the code, and in the first try-outs.
                        .then(tour("bookwild"))));
    }

    /** {@code /spellbeasts rune_wilds}, and {@code /spellbeasts rune_wilds red_forest} for every place in {@link BookwildTour}. */
    private static LiteralArgumentBuilder<CommandSourceStack> tour(String name) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(name).executes(context -> travel(context.getSource()));
        for (BookwildTour stop : BookwildTour.values()) {
            command.then(Commands.literal(stop.name().toLowerCase(Locale.ROOT)).executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                if (player.level().dimension() == DIMENSION) {
                    stop.visit(player);
                } else {
                    // By the usual way first, so that there is a way home.
                    GateTravel.visit(player, () -> stop.visit(player));
                }
                return 1;
            }));
        }
        // It has a dimension of its own, but whoever looks around will look for it here.
        return command.then(Commands.literal("colosseum").executes(context -> ColosseumModule.visit(context.getSource())));
    }

    /** {@code /spellbeasts rune_wilds}: goes there without a portal, or back home if used there. */
    private static int travel(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.level().dimension() == DIMENSION) {
            GateTravel.goHome(player);
        } else {
            GateTravel.visit(player, () -> { });
        }
        return 1;
    }

    private static ResourceKey<Biome> biome(String name) {
        return ResourceKey.create(Registries.BIOME, Spellbeasts.id(name));
    }
}
