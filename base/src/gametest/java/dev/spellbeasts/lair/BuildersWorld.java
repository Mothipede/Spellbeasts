package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.binder.CampPiece;
import dev.spellbeasts.binder.HoldPiece;
import dev.spellbeasts.test.Sheet;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/**
 * A flat creative world to build in, with one of each lair, a camp and the Keymaster's hold: {@code -Pbeast=builders_world} makes
 * {@code build/pictures/builders_world.zip}. Signs at the start lead to each of them. No beasts, no Binders, nothing grows or moves.
 * What somebody changed there can be told from a world that is made anew in the same way.
 */
public final class BuildersWorld implements FabricClientGameTest {
    /** The lowest free height of the land, and of the caves for lairs that are deep down. */
    private static final int LAND = 1;
    private static final int CAVE = -34;
    private static final int APART = 144;
    private static final int COLUMNS = 4;

    /** @param in where one stands to go in, and which way one looks then */
    private record Site(String name, BlockPos in, Direction ahead) {
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("builders_world")) {
            return;
        }
        Path save;
        Sheet sheet = new Sheet(context, "builders_world", 640, 400);
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("Spellbeasts builder's world");
            settings.setGenerateStructures(false);
            settings.setAllowCommands(true);
            settings.updateDimensions((registries, dimensions) -> dimensions.replaceOverworldGenerator(registries, new FlatLevelSource(
                    new FlatLevelGeneratorSettings(Optional.empty(), registries.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS), List.of())
                            .withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.BEDROCK), new FlatLayerInfo(60, Blocks.STONE),
                                    new FlatLayerInfo(3, Blocks.DIRT), new FlatLayerInfo(1, Blocks.GRASS_BLOCK)),
                                    Optional.empty(), registries.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS)))));
        }).create()) {
            for (String command : List.of("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule random_tick_speed 0",
                    "gamerule fire_spread_radius_around_player 0", "gamerule mob_griefing false", "difficulty peaceful", "time set 5000", "weather clear", "gamemode creative @a", "setworldspawn 0 1 0 180 0")) {
                world.getServer().runCommand(command);
            }
            List<Site> sites = world.getServer().computeOnServer(server -> build(server.overworld()));
            for (int i = 0; i < sites.size(); i++) {
                sign(world, i, sites.get(i));
            }
            context.runOnClient(client -> {
                client.options.renderDistance().set(6);
                client.options.broadcastOptions();
            });
            world.getServer().runCommand("effect give @a night_vision infinite 0 true");
            for (Site site : sites) {
                BlockPos from = site.in.relative(site.ahead, -6).above(6);
                BlockPos to = site.in.relative(site.ahead, 20);
                look(context, world, from, to);
                sheet.shoot(site.name);
            }
            look(context, world, new BlockPos(0, LAND, 0), new BlockPos(0, LAND + 1, -5));
            sheet.shoot("start");
            tryASign(world, sites.getFirst());
            world.getServer().runCommand("tp @p 0 1 0 180 0");
            context.waitTicks(20);
            save = world.getWorldSave().getSaveDirectory();
        }
        sheet.save();
        pack(save, Path.of(System.getProperty("spellbeasts.pictures")).resolve("builders_world.zip"));
    }

    private static List<Site> build(ServerLevel level) {
        List<Site> sites = new ArrayList<>();
        for (LairDesign design : Lairs.all()) {
            BeastGroup group = design.group();
            boolean isBelow = group == BeastGroup.CAVES || group == BeastGroup.DEEP_CAVES || group == BeastGroup.NETHER;
            BlockPos door = spot(sites.size()).atY(isBelow ? CAVE : LAND);
            Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + group.getSerializedName()));
            // From the signs to the north, so that one always comes from the south.
            List<LairPiece> pieces = design.pieces(door, Direction.NORTH, structure.biomes().get(0));
            BoundingBox box = StructurePiece.createBoundingBox(pieces.stream().map(StructurePiece.class::cast));
            if (isBelow) {
                Block rock = group == BeastGroup.NETHER ? Blocks.NETHERRACK : group == BeastGroup.DEEP_CAVES ? Blocks.DEEPSLATE : Blocks.STONE;
                fill(level, box.inflatedBy(4), rock);
                fill(level, new BoundingBox(door.getX() - 14, door.getY(), door.getZ() + 1, door.getX() + 14, door.getY() + 9, box.maxZ() + 12), Blocks.AIR);
            } else if (group == BeastGroup.WATER) {
                BoundingBox sea = box.inflatedBy(24);
                fill(level, new BoundingBox(sea.minX(), LAND - 13, sea.minZ(), sea.maxX(), LAND - 13, sea.maxZ()), Blocks.SAND);
                fill(level, new BoundingBox(sea.minX(), LAND - 12, sea.minZ(), sea.maxX(), LAND - 1, sea.maxZ()), Blocks.WATER);
            }
            for (LairPiece piece : pieces) {
                build(level, piece, box, door);
            }
            BlockPos in = isBelow ? pieces.getFirst().inWorld(pieces.getFirst().entrance()) : new BlockPos(door.getX(), LAND, box.maxZ() + 4);
            if (group == BeastGroup.WATER) {
                fill(level, new BoundingBox(in.below()).inflatedBy(4, 0, 4), Blocks.OAK_PLANKS);
            }
            sites.add(new Site(group.getSerializedName().replace('_', ' ') + " lair", in, Direction.NORTH));
        }
        for (boolean isCamp : new boolean[] {true, false}) {
            BlockPos corner = spot(sites.size()).atY(LAND);
            StructurePiece piece = isCamp ? new CampPiece(corner, Direction.NORTH, 0, false) : new HoldPiece(corner, Direction.NORTH);
            build(level, piece, piece.getBoundingBox(), corner);
            sites.add(new Site(isCamp ? "Binder camp" : "Keymaster's hold", new BlockPos(piece.getBoundingBox().getCenter().getX(), LAND, piece.getBoundingBox().maxZ() + 4), Direction.NORTH));
        }
        List<Entity> entities = new ArrayList<>();
        level.getAllEntities().forEach(entities::add);
        entities.stream().filter(entity -> !(entity instanceof Player)).forEach(Entity::discard);
        return sites;
    }

    /** They stand to the north of the start. */
    private static BlockPos spot(int number) {
        return new BlockPos((number % COLUMNS) * APART - (COLUMNS - 1) * APART / 2, 0, -60 - number / COLUMNS * APART);
    }

    private static void build(ServerLevel level, StructurePiece piece, BoundingBox box, BlockPos at) {
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box, ChunkPos.containing(at), at);
    }

    private static void fill(ServerLevel level, BoundingBox box, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), Math.max(box.minY(), level.getMinY() + 1), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** One at the start that takes somebody there with a click, and one there that leads back. */
    private static void sign(TestSingleplayerContext world, int number, Site site) {
        String go = "tp @s %d %d %d 180 0".formatted(site.in.getX(), site.in.getY(), site.in.getZ() + 3);
        put(world, number % 7 * 2 - 6, LAND + 1 + number / 7, -5, "To the", site.name, go);
        BlockPos back = site.in.offset(3, 0, 3);
        world.getServer().runOnServer(server -> server.overworld().getChunk(back));
        world.getServer().runCommand("setblock %d %d %d minecraft:stone_bricks".formatted(back.getX(), back.getY(), back.getZ() - 1));
        put(world, back.getX(), back.getY(), back.getZ(), "Back to", "the start", "tp @s 0 1 0 180 0");
    }

    private static void put(TestSingleplayerContext world, int x, int y, int z, String first, String second, String command) {
        if (y > LAND) {
            world.getServer().runCommand("setblock %d %d %d minecraft:stone_bricks".formatted(x, y, z - 1));
            world.getServer().runCommand("setblock %d %d %d minecraft:stone_bricks".formatted(x, LAND, z - 1));
        }
        world.getServer().runCommand(String.format(Locale.ROOT, "setblock %d %d %d minecraft:oak_wall_sign[facing=south]{is_waxed:1b,allow_op_features:1b,front_text:{messages:["
                + "{text:\"\"},{text:\"%s\",click_event:{action:\"run_command\",command:\"%s\"}},{text:\"%s\"},{text:\"(right-click)\"}]}}",
                x, y, z, first, command, second.replace("'", "\\u0027")));
    }

    private static void tryASign(TestSingleplayerContext world, Site site) {
        BlockPos at = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BlockPos sign = new BlockPos(-6, LAND + 1, -5);
            ((SignBlockEntity) server.overworld().getBlockEntity(sign)).executeClickCommandsIfPresent(server.overworld(), player, sign, SignTextSlot.FRONT);
            return player.blockPosition();
        });
        if (!at.closerThan(site.in, 8)) {
            throw new AssertionError("The sign to the " + site.name + " leads to " + at);
        }
    }

    private static void look(ClientGameTestContext context, TestSingleplayerContext world, BlockPos from, BlockPos to) {
        world.getServer().runCommand("tp @p %d %d %d facing %d %d %d".formatted(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ()));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(true, 20 * 60);
        context.waitTicks(10);
    }

    private static void pack(Path save, Path zip) {
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip)); Stream<Path> files = Files.walk(save)) {
            for (Path file : files.filter(Files::isRegularFile).filter(file -> !file.endsWith("session.lock")).toList()) {
                out.putNextEntry(new ZipEntry("Spellbeasts builders world/" + save.relativize(file).toString().replace('\\', '/')));
                Files.copy(file, out);
                out.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
