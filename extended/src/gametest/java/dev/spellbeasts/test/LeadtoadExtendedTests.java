package dev.spellbeasts.test;

import net.minecraft.world.phys.Vec3;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.leadtoad.Leadtoad;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link LeadtoadTests}. */
public final class LeadtoadExtendedTests {
    // What it leaves, where it lives, and how it helps

    @GameTest
    public void leavesNuggetsAndCream(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, LeadtoadTests.leadtoad(helper, MIDDLE));
        helper.assertValueInBetween(3, Fixtures.count(helper, Items.IRON_NUGGET), 7, "iron nuggets");
        helper.assertValueInBetween(1, Fixtures.count(helper, Items.MAGMA_CREAM), 2, "magma cream");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void aHuntBringsItInTheNether(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        // The Nether of the test server is flat: basalt deltas everywhere, with the ground at 4.
        BlockPos at = new BlockPos(1000, 4, 1000);
        // Beasts appear up to 40 blocks away, but only where creatures move. On the test server that is just the player's own chunk.
        ChunkPos middle = ChunkPos.containing(at);
        List<ChunkPos> land = ChunkPos.rangeClosed(middle, 3).toList();
        land.forEach(chunk -> nether.setChunkForced(chunk.x(), chunk.z(), true));
        // Stops the clock until it has loaded, however busy the computer is.
        nether.waitForEntities(middle, 3);
        // And it has no roof. Without one nothing counts as a cave, and in the Nether beasts only come in caves.
        roof(nether, land, Blocks.NETHERRACK);
        player.teleportTo(nether, at.getX(), at.getY(), at.getZ(), Set.of(), 0, 0, false);
        helper.succeedWhen(() -> {
            BeastEntity beast = Hunts.start(player);
            helper.assertTrue(beast != null, "Nothing has come");
            // Others live here too.
            beast.discard();
            helper.assertTrue(beast instanceof Leadtoad, "It was a " + beast.getType());
            helper.assertTrue(nether.getBiome(beast.blockPosition()).is(LeadtoadModule.TYPE.biomes()), "It came where it doesn't live");
            double distance = beast.position().subtract(player.position()).horizontalDistance();
            helper.assertTrue(distance > 18 && distance < 42, "It came " + distance + " blocks away");
            roof(nether, land, Blocks.AIR);
            land.forEach(chunk -> nether.setChunkForced(chunk.x(), chunk.z(), false));
            Fixtures.leave(player);
        });
    }

    private static void roof(ServerLevel level, List<ChunkPos> land, Block block) {
        for (ChunkPos chunk : land) {
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getMinBlockX(), 30, chunk.getMinBlockZ(), chunk.getMaxBlockX(), 30, chunk.getMaxBlockZ())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    @GameTest(maxTicks = 100, skyAccess = true)
    public void itHurriesWhenItsTargetIsFar(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(7.5, 2, 7.5));
        BeastEntity toad = LeadtoadTests.spawnAgainst(helper, player, 1);
        double[] fastest = {0};
        Vec3[] before = {toad.position()};
        helper.onEachTick(() -> {
            fastest[0] = Math.max(fastest[0], toad.position().subtract(before[0]).horizontalDistance());
            before[0] = toad.position();
            if (toad.distanceTo(player) < 7) {
                // 4.6 blocks a second: a player walks 4.3 and sprints 5.6.
                helper.assertTrue(fastest[0] > 4.3 / 20 && fastest[0] < 5.6 / 20, "Its speed was " + fastest[0] * 20);
                toad.discard();
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(maxTicks = 700, skyAccess = true)
    public void belowLevelThreeItNeverHopsHigh(GameTestHelper helper) {
        LeadtoadTests.assertNoHighHop(helper, 2);
    }
}
