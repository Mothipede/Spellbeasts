package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.power.Targets;
import java.util.HashSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.leadtoad.Leadtoad;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.item.ExtendedItems;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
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
    public void aColdKillLeavesNuggetsCreamAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, LeadtoadTests.leadtoad(helper, MIDDLE));
        helper.assertValueInBetween(3, Fixtures.count(helper, Items.IRON_NUGGET), 7, "iron nuggets");
        helper.assertValueInBetween(1, Fixtures.count(helper, Items.MAGMA_CREAM), 2, "magma cream");
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "essence is missing");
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

    @GameTest(maxTicks = 200)
    public void fromABookItHopsEveryFourSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, LeadtoadModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        BeastEntity toad = helper.getEntities(LeadtoadModule.TYPE.entity()).getFirst();
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, MIDDLE.add(1, 0, 2));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(-1.5, 0, 2));
        player.setLastHurtMob(ravager);
        int[] hops = {0};
        long[] began = {0};
        boolean[] wasWindingUp = {false};
        helper.onEachTick(() -> {
            if (toad.isWindingUp() && !wasWindingUp[0]) {
                helper.assertTrue(toad.currentAttack() == LeadtoadTests.HOP, "A helper only hops");
                if (++hops[0] == 1) {
                    began[0] = helper.getTick();
                } else {
                    helper.assertValueInBetween(78, (int) (helper.getTick() - began[0]), 84, "ticks from hop to hop");
                    float lost = ravager.getMaxHealth() - ravager.getHealth();
                    helper.assertTrue(lost == 9, "One hop does twice 4.5, but it lost " + lost);
                    helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a harmless cow");
                    Fixtures.leave(player);
                    helper.succeed();
                }
            }
            wasWindingUp[0] = toad.isWindingUp();
        });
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
