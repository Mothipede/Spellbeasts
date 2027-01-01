package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.power.Wet;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Riptail's fight, on a bank beside water that is two blocks deep. */
public final class RiptailTests {
    /** 24 x 8 x 24 blocks of air. */
    static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    /** The first row of the bank. */
    private static final int BANK = 12;
    private static final Vec3 ON_THE_BANK = new Vec3(12, 3, 15);
    private static final Vec3 IN_THE_WATER = new Vec3(12, 2.5, 6);

    // The stone

    /** Nobody stands still in a real fight, so this one runs up and down the bank all the time. */
    @GameTest(structure = ARENA, maxTicks = 4000)
    public void theStoneHitsSomeoneWhoRuns(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        Walker walker = new Walker(player);
        int[] count = {0, 0};
        boolean[] hadStone = {true};
        helper.onEachTick(() -> {
            // Up and down the bank, 18 blocks each way.
            boolean isGoingBack = helper.getTick() / 64 % 2 == 1;
            walker.walkTo(helper.absoluteVec(new Vec3(isGoingBack ? 3 : 21, 3, 17)));
            if (hadStone[0] && !riptail.hasStone()) {
                count[0]++;
            }
            hadStone[0] = riptail.hasStone();
            if (player.getHealth() < 20) {
                count[1] += riptail.currentAttack() == Riptail.SKIP ? 1 : 0;
                player.setHealth(20);
            }
            // Not every one: whoever turns round at the right time gets away.
            helper.assertTrue(count[1] > 0 || count[0] < 6 || riptail.currentAttack() == Riptail.SKIP, "None of six stones hit a runner");
            if (count[1] > 0) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** It aims at the last tap, so whoever turns round then is not where it thinks. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void turningRoundAfterTheLastTapDodgesTheStone(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        Walker walker = new Walker(player);
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick == 10) {
                Poses.attack(riptail, Riptail.SKIP);
            }
            walker.walkTo(helper.absoluteVec(new Vec3(tick < 26 ? 22 : 2, 3, 16)));
            if (tick == 60) {
                helper.assertValueEqual(player.getHealth(), 20F, "health after turning round");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** Whoever takes the stone has it after them, on land too, with nothing but its roll, until it has the stone back. */
    @GameTest(structure = ARENA, maxTicks = 700)
    public void whoeverTakesTheStoneIsHunted(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        Walker walker = new Walker(player);
        boolean[] isLying = {false};
        boolean[] taken = {false};
        boolean[] cameAshore = {false};
        helper.onEachTick(() -> {
            player.setHealth(20);
            RiptailStone stone = stone(helper);
            // It counts how long it lies there, and that ends when someone takes it.
            taken[0] |= isLying[0] && stone != null && stone.restingFor() == 0;
            isLying[0] = stone != null && stone.restingFor() > 0;
            if (!taken[0]) {
                if (riptail.hasStone() && riptail.currentAttack() != Riptail.SKIP && !riptail.isOpen()) {
                    // By itself it could go on with its teeth for a long time.
                    Poses.attack(riptail, Riptail.SKIP);
                }
                walker.walkTo(stone != null && !stone.isFlying() ? stone.position() : helper.absoluteVec(ON_THE_BANK));
                return;
            }
            walker.walkTo(helper.absoluteVec(new Vec3(12, 3, 21)));
            cameAshore[0] |= helper.relativeVec(riptail.position()).z > BANK;
            if (riptail.hasStone()) {
                helper.assertTrue(cameAshore[0], "It should have come ashore for its stone");
                Fixtures.leave(player);
                helper.succeed();
            } else {
                helper.assertTrue(riptail.currentAttack() == null || riptail.currentAttack() == Riptail.SPIN, "It should be blind with rage");
            }
        });
    }

    /** The trick: step aside, and the roll ends on dry land. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void aRollThatMissesOnLandStrandsIt(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(2, 3, 14)));
        player.snapTo(helper.absoluteVec(new Vec3(9, 3, 14)));
        Poses.attack(riptail, Riptail.SPIN);
        helper.runAfterDelay(Riptail.SPIN.windUp() - 2, () -> player.snapTo(helper.absoluteVec(new Vec3(6, 3, 18))));
        helper.runAfterDelay(Riptail.SPIN.windUp() + 10, () -> helper.assertFalse(riptail.isOpen(), "It should still roll"));
        helper.runAfterDelay(Riptail.SPIN.windUp() + Riptail.SPIN.active() + 6, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health beside the roll");
            helper.assertTrue(riptail.isOpen(), "It should lie there, stranded");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Neither water nor a hit gives anyone that chance. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void aRollThatHitsDoesNotStrandIt(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(4, 3, 18)));
        helper.onEachTick(() -> player.snapTo(helper.absoluteVec(new Vec3(8, 3, 18))));
        Poses.attack(riptail, Riptail.SPIN);
        helper.runAfterDelay(Riptail.SPIN.length() - 2, () -> {
            helper.assertTrue(player.getHealth() < 20, "It should have hit");
            helper.assertFalse(riptail.isOpen(), "Only a miss strands it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aRollThatMissesInTheWaterDoesNotStrandIt(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(3, 2.5, 4)));
        player.snapTo(helper.absoluteVec(new Vec3(12, 2.5, 4)));
        Poses.attack(riptail, Riptail.SPIN);
        helper.runAfterDelay(Riptail.SPIN.windUp() - 2, () -> player.snapTo(helper.absoluteVec(new Vec3(12, 3, 22))));
        helper.runAfterDelay(Riptail.SPIN.length() - 2, () -> {
            helper.assertTrue(riptail.isInWater(), "The water should have carried it");
            helper.assertFalse(riptail.isOpen(), "It can't be stranded in the water");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 500)
    public void ifNobodyTakesTheStoneItFetchesIt(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        // In a corner, away from every line the stone can fly along.
        helper.onEachTick(() -> player.snapTo(helper.absoluteVec(new Vec3(22, 3, 14))));
        Poses.attack(riptail, Riptail.SKIP);
        int[] rested = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            RiptailStone stone = stone(helper);
            rested[0] = stone == null ? rested[0] : Math.max(rested[0], stone.restingFor());
            if (rested[0] > 0 && riptail.hasStone()) {
                helper.assertTrue(rested[0] >= Riptail.FETCHES_AFTER, "Only " + rested[0] + " ticks to win the race");
                helper.assertFalse(riptail.isOpen(), "Nobody took the stone");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void aShieldStopsTheStoneAtYourFeet(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        // A shield needs a moment before it covers its owner.
        helper.runAfterDelay(8, () -> Poses.attack(riptail, Riptail.SKIP));
        helper.succeedWhen(() -> {
            RiptailStone stone = stone(helper);
            helper.assertTrue(stone != null && stone.restingFor() > 0, "It should lie there");
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertTrue(stone.distanceTo(player) < 5, "It should lie near the shield, not " + stone.distanceTo(player) + " away");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void atLowHealthTheStoneComesBack(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.setHealth(8);
        Poses.attack(riptail, Riptail.SKIP);
        double[] farthest = {0};
        helper.onEachTick(() -> {
            RiptailStone stone = stone(helper);
            if (stone != null && stone.isFlying()) {
                farthest[0] = Math.max(farthest[0], stone.distanceTo(riptail));
            } else if (stone != null) {
                helper.assertTrue(farthest[0] > 10, "It should fly past the player first, not only " + farthest[0]);
                helper.assertTrue(stone.distanceTo(riptail) < farthest[0] - 4, "It should have come back");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** As on many rivers. From the bank there must be a race to win too. */
    @GameTest(structure = ARENA, maxTicks = 120)
    public void theStoneSkipsUpABankTwoBlocksHigh(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        BlockPos.betweenClosed(0, 3, BANK, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        player.snapTo(helper.absoluteVec(ON_THE_BANK.add(0, 1, 0)));
        Riptail riptail = riptail(helper, player, 3);
        Poses.attack(riptail, Riptail.SKIP);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), 11F, "health after the stone");
            RiptailStone stone = stone(helper);
            helper.assertTrue(stone != null && helper.relativeVec(stone.position()).z > BANK, "It should be on the bank");
            Fixtures.leave(player);
        });
    }

    /** Whoever swims for the stone must not have to dive for the reward. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void openInTheWaterItStaysAfloat(GameTestHelper helper) {
        shoreline(helper);
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), IN_THE_WATER);
        helper.runAfterDelay(20, () -> riptail.open(100));
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(riptail.isOpen(), "It should still be open");
            double height = helper.relativeVec(riptail.position()).y;
            helper.assertTrue(height > 1.9, "It sank to " + height);
            helper.succeed();
        });
    }

    // Its body

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theSpinLeapsUpTheBankAndSoaks(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        player.snapTo(helper.absoluteVec(new Vec3(12, 3, 13.5)));
        Riptail riptail = riptail(helper, player, 3);
        Poses.attack(riptail, Riptail.SPIN);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), 5F, "health after the spin");
            helper.assertTrue(Wet.isWet(player), "It should be wet");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void theWaveRollsFromLevelThree(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 21)));
        Poses.attack(riptail, Riptail.SLAP);
        Walker walker = new Walker(player);
        helper.onEachTick(() -> walker.jumpAt(false));
        helper.runAfterDelay(Riptail.SLAP.windUp() + 2, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the wave"));
        helper.runAfterDelay(Riptail.SLAP.length() - 4, () -> {
            helper.assertValueEqual(player.getHealth(), 11F, "health after the wave");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aJumpClearsTheWave(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 21)));
        Poses.attack(riptail, Riptail.SLAP);
        Walker walker = new Walker(player);
        // The wave needs 9 ticks for these 6 blocks, and a jump takes 12.
        helper.onEachTick(() -> walker.jumpAt(helper.getTick() == Riptail.SLAP.windUp() + 7));
        helper.runAfterDelay(Riptail.SLAP.length() - 2, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after the jump");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void noWaveBelowLevelThree(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 2);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 21)));
        Poses.attack(riptail, Riptail.SLAP);
        helper.runAfterDelay(Riptail.SLAP.windUp() + 12, () -> {
            helper.assertTrue(riptail.currentAttack() != Riptail.SLAP, "The slap should be over");
            helper.assertValueEqual(player.getHealth(), 20F, "health");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void itBitesTwice(GameTestHelper helper) {
        shoreline(helper);
        Zombie husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(12, 3, 18));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.setHealth(100);
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), new Vec3(12, 3, 20));
        riptail.setBeastLevel(3);
        riptail.setTarget(husk);
        Poses.attack(riptail, Riptail.BITE);
        helper.onEachTick(() -> husk.damageCooldownTime = 0);
        helper.runAfterDelay(Riptail.BITE.length() - 2, () -> {
            helper.assertValueEqual(husk.getHealth(), 84F, "health after two bites");
            helper.succeed();
        });
    }

    // The rare one

    /** Each ring has to be jumped by itself. */
    @GameTest(structure = ARENA, maxTicks = 90)
    public void theMaelstromHitsTwiceWhoeverStands(GameTestHelper helper) {
        maelstrom(helper, false, 2);
    }

    @GameTest(structure = ARENA, maxTicks = 90)
    public void twoJumpsClearTheMaelstrom(GameTestHelper helper) {
        maelstrom(helper, true, 0);
    }

    /** Someone 5 blocks away on land. The rings get there 9 ticks after the tail has come down, at 20 and at 34. */
    private static void maelstrom(GameTestHelper helper, boolean jumps, int hits) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.setRare(true);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 20)));
        Poses.attack(riptail, Riptail.MAELSTROM);
        Walker walker = new Walker(player);
        int[] seen = {0};
        long[] start = {helper.getTick()};
        helper.onEachTick(() -> {
            long tick = helper.getTick() - start[0];
            walker.jumpAt(jumps && (tick == 26 || tick == 40));
            if (player.getHealth() < 20) {
                seen[0]++;
                player.setHealth(20);
            }
        });
        helper.runAfterDelay(Riptail.MAELSTROM.length() - 4, () -> {
            helper.assertValueEqual(seen[0], hits, "hits");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 130)
    public void theFrenzyComesBackForWhoeverDodgedOnce(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.setRare(true);
        riptail.snapTo(helper.absoluteVec(new Vec3(4, 3, 18)));
        player.snapTo(helper.absoluteVec(new Vec3(9, 3, 18)));
        Poses.attack(riptail, Riptail.FRENZY);
        helper.runAfterDelay(Riptail.FRENZY.windUp() - 2, () -> player.snapTo(helper.absoluteVec(new Vec3(12, 3, 21))));
        helper.runAfterDelay(Riptail.FRENZY.windUp() + 14, () -> helper.assertValueEqual(player.getHealth(), 20F, "health after the first roll"));
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20, "One of the other rolls should have hit someone who stands still");
            Fixtures.leave(player);
        });
    }

    /** Whoever stands at the edge ends up in the middle, where it hurts. */
    @GameTest(structure = ARENA, maxTicks = 120)
    public void theWhirlpoolDrawsToItsMiddle(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 23, 1, 23).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Vec3 middle = new Vec3(12, 2, 12);
        ServerPlayer player = Fixtures.player(helper, middle);
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), middle.add(0, 0, -5));
        riptail.setBeastLevel(3);
        riptail.setTarget(player);
        Cow cow = helper.spawnWithNoFreeWill(EntityTypes.COW, middle.add(4.5, 0, 0));
        Poses.attack(riptail, Riptail.WHIRLPOOL);
        helper.runAfterDelay(Riptail.WHIRLPOOL.windUp() - 1, () -> helper.assertValueEqual(player.getHealth(), 20F, "health in the wind-up"));
        helper.runAfterDelay(Riptail.WHIRLPOOL.windUp() + 2, () -> {
            helper.assertTrue(player.getHealth() < 20, "It should hurt in the middle");
            player.setHealth(20);
        });
        helper.runAfterDelay(Riptail.WHIRLPOOL.windUp() + 50, () -> {
            double away = helper.relativeVec(cow.position()).subtract(middle).horizontalDistance();
            helper.assertTrue(!cow.isAlive() || away < 3, "It should have drawn the cow in, not left it " + away + " away");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void aRareOneIsTougherAndOnlyItKnowsTheRareAttacks(GameTestHelper helper) {
        Riptail riptail = helper.spawnWithNoFreeWill(RiptailModule.TYPE.entity(), Fixtures.MIDDLE);
        riptail.setBeastLevel(3);
        helper.assertValueEqual(riptail.getMaxHealth(), Fixtures.healthOf(RiptailModule.TYPE), "health");
        Cow cow = helper.spawnWithNoFreeWill(EntityTypes.COW, Fixtures.MIDDLE.add(2, 0, 0));
        helper.assertFalse(picks(riptail, cow).stream().anyMatch(RiptailModule.TYPE.rareAttacks()::contains), "An ordinary one used a rare attack");
        riptail.setRare(true);
        helper.assertValueEqual(riptail.getMaxHealth(), Fixtures.healthOf(RiptailModule.TYPE) * 1.5F, "health of a rare one");
        helper.assertTrue(picks(riptail, cow).containsAll(RiptailModule.TYPE.rareAttacks()), "A rare one should use all it knows");
        helper.succeed();
    }

    /** What it chooses over many turns against someone 5 blocks away. */
    private static Set<Attack> picks(Riptail riptail, LivingEntity target) {
        Set<Attack> picked = new HashSet<>();
        for (int i = 0; i < 20000; i++) {
            Attack attack = riptail.pickAttack(target, 5);
            if (attack != null) {
                picked.add(attack);
            }
            riptail.moveInFight(target, 5);
        }
        return picked;
    }

    /** Nobody is safe on the bank, but the water is its home: it comes ashore for them, and goes back. */
    @GameTest(structure = ARENA, maxTicks = 6000)
    public void itComesAshoreAndGoesBack(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 2);
        boolean[] cameAshore = {false};
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(new Vec3(12, 3, 18)));
            cameAshore[0] |= riptail.onGround() && !riptail.isInWater() && helper.relativeVec(riptail.position()).z > BANK + 2;
            if (cameAshore[0] && riptail.isInWater()) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest
    public void leavesSalmonAndPrismarine(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, Fixtures.beast(helper, RiptailModule.TYPE, 3, Fixtures.MIDDLE));
        int salmon = Fixtures.count(helper, Items.SALMON);
        int shards = Fixtures.count(helper, Items.PRISMARINE_SHARD);
        helper.assertTrue(salmon >= 1 && salmon <= 3, salmon + " salmon");
        helper.assertTrue(shards >= 1 && shards <= 4, shards + " shards");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void livesWhereTheWaterIsOpen(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.OCEAN, Biomes.WARM_OCEAN, Biomes.RIVER, Biomes.BEACH)) {
            helper.assertTrue(biome(helper, key).is(RiptailModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        for (ResourceKey<Biome> key : List.of(Biomes.FROZEN_OCEAN, Biomes.FROZEN_RIVER, Biomes.PLAINS)) {
            helper.assertFalse(biome(helper, key).is(RiptailModule.TYPE.biomes()), "It shouldn't live in " + key.identifier());
        }
        helper.succeed();
    }

    // Helpers

    /** Stone, and in the northern half of it water. The ground and the bank are at height 3. */
    private static void shoreline(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, 2, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 1, 1, SIZE - 2, 2, BANK - 1).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
    }

    /** The same with a player on the bank. */
    static ServerPlayer shore(GameTestHelper helper) {
        shoreline(helper);
        return Fixtures.player(helper, ON_THE_BANK);
    }

    /** One in the water that begins its fight with this player at once. */
    static Riptail riptail(GameTestHelper helper, ServerPlayer player, int level) {
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), IN_THE_WATER);
        riptail.setBeastLevel(level);
        riptail.setTarget(player);
        return riptail;
    }

    private static RiptailStone stone(GameTestHelper helper) {
        return helper.getEntities(RiptailModule.STONE).stream().findFirst().orElse(null);
    }

    private static Holder<Biome> biome(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
    }

    /** A player on foot who tells the server how fast they go, as a client does. */
    private static final class Walker {
        private final ServerPlayer player;
        private final Legs legs;

        private Walker(ServerPlayer player) {
            this.player = player;
            legs = new Legs(player);
        }

        private void walkTo(Vec3 goal) {
            move(goal, false);
        }

        /** Stays in place, and jumps when told. */
        private void jumpAt(boolean now) {
            move(player.position(), now);
        }

        private void move(Vec3 goal, boolean jumps) {
            Vec3 before = player.position();
            legs.walkTo(goal, 0.1, jumps);
            player.setKnownMovement(player.position().subtract(before));
            // Without a client nothing counts this down.
            player.damageCooldownTime = 0;
        }
    }
}
