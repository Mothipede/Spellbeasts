package dev.spellbeasts.colosseum;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.test.Fixtures;
import java.io.IOException;
import java.io.Reader;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class ColosseumTests {
    private static final AABB EVERYTHING = new AABB(ColosseumModule.MIDDLE, ColosseumModule.MIDDLE).inflate(130);

    @GameTest(maxTicks = 400)
    public void oneArrivesOnTheRoadToTheGate(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        helper.assertTrue(player.level().dimension() == ColosseumModule.DIMENSION, "should be there");
        helper.assertTrue(player.level().getBlockState(player.blockPosition().below()).canOcclude(), "no ground at the entrance");
        helper.assertTrue(player.level().getBlockState(player.blockPosition()).isAir(), "stands in a wall");
        // The way to the middle is free, and there is nothing to hide behind.
        for (int z = 0; z <= 75; z++) {
            for (int up = 0; up < 3; up++) {
                BlockPos pos = new BlockPos(0, ColosseumModule.FLOOR + up, z);
                helper.assertTrue(player.level().getBlockState(pos).isAir(), "something is in the way at " + pos);
            }
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Also measures how long it takes, because the game stands still for that long. */
    @GameTest(maxTicks = 400)
    public void anIslandGoesAndComesBack(GameTestHelper helper) {
        ServerLevel level = colosseum(helper);
        for (Island island : Island.values()) {
            Islands.setHealth(level, island, 0.05F);
            assertThere(helper, level, island, true);
            // Once before, so that the land is there when it counts.
            Islands.setHealth(level, island, 0);
            Islands.setHealth(level, island, 1);
            long start = System.nanoTime();
            Islands.setHealth(level, island, 0);
            long gone = System.nanoTime();
            assertThere(helper, level, island, false);
            long again = System.nanoTime();
            Islands.restore(level);
            System.out.printf("COLOSSEUM %s: %d blocks, gone in %.1f ms, back in %.1f ms%n", island, island.blocks().size(),
                (gone - start) / 1e6, (System.nanoTime() - again) / 1e6);
            assertThere(helper, level, island, true);
            helper.assertTrue(Islands.of(level).health(island) == 1, "should be whole again");
        }
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, EVERYTHING).isEmpty(), "blocks dropped as items");
        helper.succeed();
    }

    private static void assertThere(GameTestHelper helper, ServerLevel level, Island island, boolean isThere) {
        for (Map.Entry<BlockPos, BlockState> block : island.blocks().entrySet()) {
            BlockState now = level.getBlockState(block.getKey());
            helper.assertTrue(isThere ? now.is(block.getValue().getBlock()) : now.isAir(), island + " has " + now + " at " + block.getKey());
        }
    }

    @GameTest(maxTicks = 400)
    public void nobodyBuildsBreaksOrPours(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        ServerLevel level = player.level();
        BlockPos floor = player.blockPosition().below().north(2);
        BlockState before = level.getBlockState(floor);
        for (Item item : new Item[] {Items.STONE, Items.WATER_BUCKET, Items.LAVA_BUCKET, Items.FLINT_AND_STEEL, Items.LADDER, Items.TNT}) {
            Fixtures.hold(player, item);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(floor));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
            player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(level.getBlockState(floor.above()).isAir(), item + " put " + level.getBlockState(floor.above()) + " there");
        }
        Fixtures.hold(player, Items.NETHERITE_PICKAXE);
        player.gameMode.destroyBlock(floor);
        level.explode(null, floor.getX(), floor.getY() + 1, floor.getZ(), 6, Level.ExplosionInteraction.BLOCK);
        helper.assertTrue(level.getBlockState(floor) == before, "the floor changed to " + level.getBlockState(floor));
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 600)
    public void nothingSpawns(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        ServerLevel level = player.level();
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(level.getEntitiesOfClass(Mob.class, EVERYTHING).isEmpty(), "mobs: " + level.getEntitiesOfClass(Mob.class, EVERYTHING));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The falls end in the air, and nothing of them runs on or stays behind when the island blows up. */
    @GameTest(maxTicks = 300)
    public void theWaterOfAnIslandStaysInPlace(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        ServerLevel level = player.level();
        // Water only flows in chunks that are kept running, and only once something has stirred it.
        keepRunning(level, true);
        Islands.setHealth(level, Island.WATER, 0);
        Islands.restore(level);
        Island.WATER.blocks().forEach((pos, state) -> {
            if (state.is(Blocks.WATER)) {
                level.scheduleTick(pos, state.getFluidState().getType(), 5);
            }
        });
        helper.runAfterDelay(150, () -> {
            assertThere(helper, level, Island.WATER, true);
            helper.assertTrue(strayWater(level) == 0, strayWater(level) + " blocks of water ran away");
            Islands.setHealth(level, Island.WATER, 0);
        });
        helper.runAfterDelay(200, () -> {
            assertThere(helper, level, Island.WATER, false);
            helper.assertTrue(strayWater(level) == 0, strayWater(level) + " blocks of water are left");
            Islands.restore(level);
            keepRunning(level, false);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void keepRunning(ServerLevel level, boolean isRunning) {
        ChunkPos middle = ChunkPos.containing(BlockPos.containing(Island.WATER.heart()));
        ChunkPos.rangeClosed(middle, 2).forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), isRunning));
    }

    /** How many blocks of water are around the island that don't belong to it. */
    private static long strayWater(ServerLevel level) {
        BlockPos heart = BlockPos.containing(Island.WATER.heart());
        return BlockPos.betweenClosedStream(heart.offset(-28, -60, -28), heart.offset(28, 15, 28))
            .filter(pos -> level.getBlockState(pos).is(Blocks.WATER) && !Island.WATER.blocks().containsKey(pos)).count();
    }

    /** Shader packs look for the sun by the angle or by the time, so both have to say sunset. */
    @GameTest(maxTicks = 100)
    public void theClockStandsStillAtSunset(GameTestHelper helper) {
        ServerLevel level = colosseum(helper);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(level.getDefaultClockTime() == Sunset.TIME, "the time is " + level.getDefaultClockTime());
            float overworldAngle = 74.5F; // where the Overworld's sun is at that time, by the game's timeline "day"
            float angle = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, ColosseumModule.MIDDLE);
            helper.assertTrue(Math.abs(angle - overworldAngle) < 0.5F, "the sun is at " + angle);
            helper.succeed();
        });
    }

    /** The test server can't read dimensions from data packs, so its world preset repeats ours. They must not drift apart. */
    @GameTest
    public void testServerUsesTheRealDimension(GameTestHelper helper) throws IOException {
        JsonObject real = read(helper, Spellbeasts.id("dimension/colosseum.json"));
        JsonObject preset = read(helper, Identifier.withDefaultNamespace("worldgen/world_preset/flat_all_dimensions.json"));
        helper.assertTrue(preset.getAsJsonObject("dimensions").getAsJsonObject("spellbeasts:colosseum").equals(real), "copy dimension/colosseum.json into the preset");
        helper.succeed();
    }

    private static JsonObject read(GameTestHelper helper, Identifier file) throws IOException {
        try (Reader reader = helper.getLevel().getServer().getResourceManager().openAsReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static ServerPlayer visitor(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.run(player, "spellbeasts colosseum");
        return player;
    }

    private static ServerLevel colosseum(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ColosseumModule.DIMENSION);
    }
}
