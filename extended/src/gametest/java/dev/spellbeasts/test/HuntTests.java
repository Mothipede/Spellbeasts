package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.util.Daytime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** Where beasts that roam appear, that none does at home, and the command. */
public final class HuntTests {
    @GameTest(maxTicks = 1200)
    public void surfaceSpotsAreFreeAndFarEnough(GameTestHelper helper) {
        Field field = new Field(helper, 0, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (int i = 0; i < 20; i++) {
                BlockPos pos = Hunts.surfaceNear(player, 40, 80);
                helper.assertTrue(pos != null, "No spot on an empty field");
                double distance = Math.sqrt(pos.distToCenterSqr(player.getX(), pos.getY(), player.getZ()));
                helper.assertTrue(distance > 39 && distance < 81, "A spot " + distance + " blocks away");
                helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "Not free");
                helper.assertFalse(helper.getLevel().isEmptyBlock(pos.below()), "Nothing to stand on");
            }
            field.close(player);
        }).thenSucceed();
    }

    /** Only in the Bookwild do beasts roam, and {@code BookwildWorldTests} looks at those. */
    @GameTest(environment = "spellbeasts_test:night", maxTicks = 1200)
    public void nothingRoamsAtHome(GameTestHelper helper) {
        Field field = new Field(helper, 1, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (int i = 0; i < 30; i++) {
                helper.assertTrue(Hunts.start(player) == null, "A beast came at night");
            }
            field.close(player);
        }).thenSucceed();
    }

    /** A beast that can't come down is no hunt. */
    @GameTest(maxTicks = 1200)
    public void beastsDontAppearOnPillars(GameTestHelper helper) {
        Field field = new Field(helper, 9, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (int x = 0; x < 88; x += 2) {
                for (int z = -88; z < 88; z += 2) {
                    helper.getLevel().setBlockAndUpdate(field.at(x, z).above(5), Blocks.STONE.defaultBlockState());
                }
            }
            for (int i = 0; i < 60; i++) {
                BlockPos pos = Hunts.surfaceNear(player, 40, 80);
                helper.assertTrue(pos != null, "No spot, though half of the field is free");
                helper.assertValueEqual(pos.getY(), field.at(0, 0).getY(), "height");
            }
            field.close(player);
        }).thenSucceed();
    }

    @GameTest(maxTicks = 1200)
    public void nobodyFindsABeastBesideThem(GameTestHelper helper) {
        Field field = new Field(helper, 3, 6);
        ServerPlayer player = field.player(0, 0);
        ServerPlayer other = field.player(60, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            for (BlockPos pos : field.spots(player, 30)) {
                double distance = Math.sqrt(other.distanceToSqr(Vec3.atBottomCenterOf(pos)));
                helper.assertTrue(distance > 38, "Only " + distance + " blocks from somebody else");
            }
            field.close(player, other);
        }).thenSucceed();
    }

    @GameTest(maxTicks = 1200)
    public void beastsStayOutOfTheLight(GameTestHelper helper) {
        Field field = new Field(helper, 4, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> {
            // Lights half of the plains.
            for (int x = 0; x <= 88; x += 8) {
                for (int z = -88; z <= -4; z += 8) {
                    helper.getLevel().setBlockAndUpdate(field.at(x, z), Blocks.LIGHT.defaultBlockState());
                }
            }
        }).thenWaitUntil(() -> {
            // Light is worked out in the background, chunk by chunk.
            for (int x = 0; x <= 88; x += 8) {
                for (int z = -84; z < -8; z += 8) {
                    helper.assertTrue(helper.getLevel().getBrightness(LightLayer.BLOCK, field.at(x, z)) > 7, "Still dark");
                }
            }
        }).thenExecute(() -> {
            for (BlockPos pos : field.spots(player, 30)) {
                int light = helper.getLevel().getBrightness(LightLayer.BLOCK, pos);
                helper.assertTrue(light <= 7, "It came in light " + light);
            }
            field.close(player);
        }).thenSucceed();
    }

    /**
     * A flat piece of the test world for one test alone, because hunts need more room than a test normally has.
     */
    static final class Field {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final BlockPos middle;
        private final int chunks;

        /** @param chunks how far it reaches in each direction */
        Field(GameTestHelper helper, int number, int chunks) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.chunks = chunks;
            // The test world stays for the next run, but each run has its tests elsewhere, so nobody has been here before. The
            // ground ends at 3.
            ChunkPos chunk = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
            middle = new BlockPos(chunk.getMinBlockX() + number * 512, 4, chunk.getMinBlockZ() + 2048);
            // A chunk only comes to life once those around it are there. Waiting for them could take longer than the test may.
            for (int x = -chunks - 2; x < chunks + 2; x++) {
                for (int z = -chunks - 2; z < chunks + 2; z++) {
                    level.getChunk((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z);
                }
            }
            force(true);
            fill(Biomes.PLAINS, 0);
        }

        /** Makes this the biome from here to the eastern edge. */
        private void fill(ResourceKey<Biome> key, int fromX) {
            Holder<Biome> biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
            for (int x = fromX; x < chunks * 16; x += 16) {
                for (int z = -chunks * 16; z < chunks * 16; z += 16) {
                    FillBiomeCommand.fill(level, middle.offset(x, -4, z), middle.offset(x + 15, 12, z + 15), biome);
                }
            }
        }

        private void force(boolean loaded) {
            for (int x = -chunks; x < chunks; x++) {
                for (int z = -chunks; z < chunks; z++) {
                    level.setChunkForced((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z, loaded);
                }
            }
        }

        /** Chunks take a moment until something can live in them. The rain of the test before stops slowly, and Emberwolves stay away from it. */
        void assertReady() {
            helper.assertFalse(level.isRaining(), "Still raining");
            int edge = chunks * 16 - 1;
            // Every chunk, because a hunt looks for its spot only once.
            boolean isLoaded = ChunkPos.rangeClosed(ChunkPos.containing(at(-edge, -edge)), ChunkPos.containing(at(edge, edge)))
                    .allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()));
            Fixtures.assertInTime(helper, isLoaded, "Not loaded yet");
        }

        /** The block on the ground, this far from the middle. */
        BlockPos at(int x, int z) {
            return middle.offset(x, 0, z);
        }

        Vec3 middle(int x, int z) {
            return Vec3.atBottomCenterOf(at(x, z));
        }

        ServerPlayer player(int x, int z) {
            return Fixtures.player(level, middle(x, z), new GameProfile(UUID.randomUUID(), "tester"));
        }

        List<BeastEntity> beasts() {
            return level.getEntitiesOfClass(BeastEntity.class, new AABB(middle).inflate(chunks * 16));
        }

        /** Places where a beast could appear for this player. */
        private List<BlockPos> spots(ServerPlayer player, int count) {
            return Stream.generate(() -> Hunts.surfaceNear(player, 40, 80)).limit(count)
                    .peek(pos -> helper.assertTrue(pos != null, "No place for a beast")).toList();
        }

        /** Lets go of its players and chunks. */
        void close(ServerPlayer... players) {
            beasts().forEach(BeastEntity::discard);
            for (ServerPlayer player : players) {
                Fixtures.leave(player);
            }
            force(false);
        }
    }

    @GameTest
    public void timesOfDay(GameTestHelper helper) {
        long now = helper.getLevel().getDefaultClockTime() % 24000;
        helper.assertTrue(Daytime.isBetween(helper.getLevel(), (int) now, (int) now + 1), "Now is now");
        helper.assertFalse(Daytime.isBetween(helper.getLevel(), (int) now + 1, (int) now), "All day but now");
        helper.succeed();
    }

    @GameTest
    public void commandIsOnlyForOperators(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "spellbeasts kit");
        helper.assertValueEqual(player.getInventory().countItem(Items.NETHERITE_SWORD), 0, "swords");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void commandSummonsAndGivesAKit(GameTestHelper helper) {
        Fixtures.floor(helper);
        // At the edge, because the beast comes six blocks ahead, and outside the test the world may not be loaded.
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -3));
        Fixtures.run(player, "spellbeasts summon emberwolf 5");
        BeastEntity beast = helper.getLevel().getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(9)).getFirst();
        helper.assertValueEqual(beast.beastLevel(), 5, "level of the summoned beast");
        beast.discard();
        Fixtures.run(player, "spellbeasts kit");
        helper.assertValueEqual(player.getInventory().countItem(Items.NETHERITE_SWORD), 1, "swords");
        Fixtures.leave(player);
        helper.succeed();
    }
}
