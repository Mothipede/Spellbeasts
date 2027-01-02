package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.razorback.Razorback;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.power.Targets;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Razorback's charge on every kind of ground, its other attacks, and what it does in each family of items. */
public final class RazorbackTests {
    /** Where its charges start. It looks to the south and runs off after a wind-up of 30 ticks. */
    static final Vec3 START = new Vec3(4.5, 2, 1);

    // The trick

    @GameTest(maxTicks = 110)
    public void aWallHoldsItForAWhile(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 7, 2, 3, Blocks.STONE);
        BeastEntity boar = attack(helper, "charge", START);
        Vec3 pulled = helper.absoluteVec(START).subtract(helper.absoluteVec(MIDDLE));
        helper.runAtTickTime(46, () -> {
            helper.assertTrue(boar.isOpen(), "It should be stuck");
            double chest = helper.relativeVec(boar.position()).z + boar.getBbWidth() / 2;
            helper.assertTrue(chest > 6.35 && chest < 6.65, "Only the tusks should be in the wall, but its chest is at " + chest);
            // Neither a blow nor a rod may pull it out of the wall.
            boar.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(boar), 1);
            Targets.toss(boar, pulled, 3);
        });
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(boar.isOpen(), "It should still be stuck");
            helper.assertTrue(helper.relativeVec(boar.position()).z + boar.getBbWidth() / 2 > 6.35, "It was pulled out");
        });
        helper.runAtTickTime(95, () -> {
            helper.assertFalse(boar.isOpen(), "It should be free again");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aBlockPutDownAtTheLastMomentStopsIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity boar = attack(helper, "charge", START);
        helper.runAtTickTime(34, () -> helper.setBlock(4, 2, 6, Blocks.DIRT));
        helper.runAtTickTime(51, () -> {
            helper.assertTrue(boar.isOpen(), "A single block should be enough");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aShortRunHasNoForce(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 4, 2, 3, Blocks.STONE);
        neverOpens(helper, attack(helper, "charge", START), 56);
        helper.runAtTickTime(56, helper::succeed);
    }

    @GameTest(maxTicks = 60)
    public void aFenceEndsTheChargeButDoesNotHoldIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 6, 2, 2, Blocks.OAK_FENCE);
        BeastEntity boar = attack(helper, "charge", START);
        neverOpens(helper, boar, 56);
        helper.runAtTickTime(56, () -> {
            helper.assertTrue(helper.relativeVec(boar.position()).z < 6, "It should stand before the fence");
            helper.succeed();
        });
    }

    // The ground

    @GameTest(maxTicks = 60)
    public void itRunsUpASlope(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 4, 2, 2, Blocks.DIRT);
        wall(helper, 5, 2, 3, Blocks.DIRT);
        wall(helper, 6, 2, 4, Blocks.DIRT);
        wall(helper, 7, 2, 4, Blocks.DIRT);
        BeastEntity boar = attack(helper, "charge", START);
        // The barriers around the test area stop it at the top.
        helper.runAtTickTime(51, () -> {
            helper.assertValueEqual(helper.relativeVec(boar.position()).y, 5.0, "height");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void itKeepsItsFeetOnTheGroundDownhill(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int z = 0; z < 5; z++) {
            wall(helper, z, 2, Math.min(4, 6 - z), Blocks.DIRT);
        }
        // Low enough to miss, if it came flying.
        wall(helper, 7, 2, 2, Blocks.DIRT);
        wall(helper, 7, 3, 3, Blocks.STONE);
        BeastEntity boar = attack(helper, "charge", START.add(0, 3, 0));
        helper.runAtTickTime(51, () -> {
            helper.assertTrue(boar.isOpen(), "It should have hit the wall at the bottom");
            helper.assertValueEqual(helper.relativeVec(boar.position()).y, 2.0, "height");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void itStopsAtACliff(GameTestHelper helper) {
        platform(helper, 5);
        BeastEntity boar = attack(helper, "charge", START.add(0, 4, 0));
        neverOpens(helper, boar, 76);
        helper.runAtTickTime(76, () -> {
            helper.assertValueEqual(helper.relativeVec(boar.position()).y, 6.0, "height");
            helper.assertTrue(helper.relativeVec(boar.position()).z > 3, "It should have run up to the edge");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aTrunkAtItsShoulderDoesNotStopIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(5, 2, 4, Blocks.OAK_LOG);
        helper.setBlock(5, 3, 4, Blocks.OAK_LOG);
        wall(helper, 7, 2, 3, Blocks.STONE);
        BeastEntity boar = attack(helper, "charge", START.add(-0.05, 0, 0));
        helper.runAtTickTime(54, () -> {
            helper.assertTrue(boar.isOpen() && helper.relativeVec(boar.position()).z > 5, "It should have passed the trunk and hit the wall");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void itStopsAtLava(GameTestHelper helper) {
        platform(helper, 5);
        for (int z = 5; z < 8; z++) {
            wall(helper, z, 4, 4, Blocks.STONE);
            wall(helper, z, 5, 5, Blocks.LAVA);
        }
        BeastEntity boar = attack(helper, "charge", START.add(0, 4, 0));
        helper.runAtTickTime(76, () -> {
            helper.assertTrue(helper.relativeVec(boar.position()).z > 3, "It should have run up to the lava");
            helper.assertFalse(boar.isInLava() || boar.isOnFire(), "It should have stopped before the lava");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void waterHalvesItsSpeed(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int z = 0; z < 8; z++) {
            wall(helper, z, 2, 2, Blocks.WATER);
        }
        BeastEntity boar = attack(helper, "charge", START);
        double[] from = new double[1];
        helper.runAtTickTime(33, () -> from[0] = boar.getZ());
        helper.runAtTickTime(39, () -> {
            double way = boar.getZ() - from[0];
            helper.assertTrue(way > 1.5 && way < 2.1, "Expected 1.8 blocks in 6 ticks, but it ran " + way);
            helper.succeed();
        });
    }

    // Attacks

    @GameTest(maxTicks = 60)
    public void theChargeHitsOnlyWhatIsInItsWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity inTheWay = toughCow(helper, new Vec3(4.5, 2, 3.5));
        LivingEntity aside = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(6.5, 2, 3.5));
        attack(helper, "charge", START);
        helper.runAtTickTime(28, () -> helper.assertValueEqual(inTheWay.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(46, () -> {
            helper.assertValueEqual(inTheWay.getHealth(), 22F, "health after 18 damage");
            helper.assertTrue(helper.relativeVec(inTheWay.position()).z > 6, "It should have been thrown");
            helper.assertValueEqual(aside.getHealth(), 10F, "health of the one that stands aside");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void itNeverThrowsAPlayerIntoLava(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 6, 1, 1, Blocks.LAVA);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 3.5));
        attack(helper, "charge", START);
        helper.runAtTickTime(46, () -> {
            helper.assertTrue(player.getHealth() < 20, "The blow itself should still land");
            helper.assertTrue(player.getDeltaMovement().horizontalDistance() < 0.5, "It threw the player towards the lava");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aClosedDoorStopsTheCharge(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 4, 2, 3, Blocks.OAK_FENCE);
        helper.setBlock(4, 2, 4, Blocks.OAK_DOOR);
        helper.setBlock(4, 3, 4, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // Pressed against the other side of the door, closer than the tusks reach.
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 5.5));
        BeastEntity boar = attack(helper, "charge", START);
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(helper.relativeVec(boar.position()).z > 3.5, "It should have run up to the door");
            helper.assertValueEqual(cow.getHealth(), 10F, "health of the cow behind the door");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aShieldStopsTheChargeAndCreativeIsSafe(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer creative = Fixtures.player(helper, new Vec3(4.5, 2, 3));
        creative.setGameMode(GameType.CREATIVE);
        ServerPlayer blocking = Fixtures.player(helper, new Vec3(4.5, 2, 5));
        blocking.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        blocking.setYRot(180);
        blocking.setYHeadRot(180);
        blocking.startUsingItem(InteractionHand.MAIN_HAND);
        // A client's messages would do this. A shield needs a few ticks before it blocks.
        helper.onEachTick(blocking::doTick);
        attack(helper, "charge", START);
        helper.runAtTickTime(50, () -> {
            helper.assertValueEqual(blocking.getHealth(), 20F, "health behind the shield");
            helper.assertTrue(blocking.getMainHandItem().getDamageValue() > 0, "The shield should have taken the blow");
            helper.assertTrue(blocking.getCooldowns().isOnCooldown(blocking.getMainHandItem()), "It should have knocked the shield down");
            helper.assertValueEqual(creative.getHealth(), 20F, "health in Creative");
            helper.assertTrue(creative.getDeltaMovement().horizontalDistance() < 0.1, "In Creative it may only bump into the player, not throw them");
            Fixtures.leave(creative);
            Fixtures.leave(blocking);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void sweepAndWallowStopAtAWall(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos.betweenClosed(3, 2, 5, 5, 4, 5).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(5, 2, 2, 5, 4, 5).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        LivingEntity ahead = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(-0.5, 0, 2.5));
        LivingEntity beside = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(2.5, 0, -0.5));
        attack(helper, "sweep", MIDDLE.add(-0.5, 0, -0.5));
        attack(helper, "wallow_left", MIDDLE.add(-0.5, 0, -0.5));
        helper.runAtTickTime(22, () -> {
            helper.assertValueEqual(ahead.getHealth() + beside.getHealth(), 20F, "health of the two behind walls");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void theSweepHitsInFront(GameTestHelper helper) {
        strikesOnly(helper, "sweep", new Vec3(0, 0, 2.3), 28F);
    }

    /** It looks to the south, so its left is in the east. */
    @GameTest(maxTicks = 40)
    public void theWallowHitsItsLeft(GameTestHelper helper) {
        strikesOnly(helper, "wallow_left", new Vec3(2.2, 0, 0), 27F);
    }

    @GameTest(maxTicks = 40)
    public void orItsRight(GameTestHelper helper) {
        strikesOnly(helper, "wallow_right", new Vec3(-2.2, 0, 0), 27F);
    }

    /** Only the cow on one side is hurt, and not before the wind-up is over. */
    private static void strikesOnly(GameTestHelper helper, String attack, Vec3 side, float healthLeft) {
        Fixtures.floor(helper);
        LivingEntity hit = toughCow(helper, MIDDLE.add(side));
        LivingEntity missed = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.subtract(side));
        attack(helper, attack, MIDDLE);
        helper.runAtTickTime(11, () -> helper.assertValueEqual(hit.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(22, () -> {
            helper.assertValueEqual(hit.getHealth(), healthLeft, "health of the one it aims at");
            helper.assertValueEqual(missed.getHealth(), 10F, "health of the other one");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void whoeverGetsBehindItIsUnderItsBack(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0.4, 0, -1.8));
        BeastEntity boar = helper.spawn(RazorbackModule.TYPE.entity(), MIDDLE);
        boar.setBeastLevel(3);
        boar.setTarget(player);
        helper.onEachTick(() -> {
            if (boar.currentAttack() == null) {
                boar.setYRot(0);
                boar.setYBodyRot(0);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), 7F, "health after the blades on its back");
            Fixtures.leave(player);
        });
    }

    // Three runs, the fall on its back, and what only a rare one does

    /** It misses every time, because the player is high above it whenever it runs. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 250)
    public void aRampageIsThreeRunsWithANewAimEach(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Vec3 middle = new Vec3(22, 2, 22);
        ServerPlayer player = Fixtures.player(helper, middle);
        BeastEntity boar = helper.spawn(RazorbackModule.TYPE.entity(), new Vec3(22, 2, 14));
        boar.setBeastLevel(3);
        boar.setRare(true);
        boar.setTarget(player);
        int[] runs = {0};
        boolean[] wasRunning = {false};
        helper.onEachTick(() -> {
            boolean isRunning = boar.currentAttack() != null && !boar.isWindingUp();
            runs[0] += isRunning && !wasRunning[0] ? 1 : 0;
            wasRunning[0] = isRunning;
            player.snapTo(helper.absoluteVec(middle.add(0, isRunning ? 5 : 0, 0)));
            helper.assertValueEqual(player.getHealth(), 20F, "health of someone who is never there");
            if (runs[0] > 0 && boar.currentAttack() == null) {
                helper.assertValueEqual(runs[0], 3, "runs");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** Its shock runs along the ground: one in the air isn't hurt. */
    @GameTest(maxTicks = 60)
    public void theQuakeSparesWhoeverIsOffTheGround(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity stands = toughCow(helper, MIDDLE.add(2.5, 0, 0));
        LivingEntity jumps = toughCow(helper, MIDDLE.add(-2.5, 0, 0));
        attack(helper, "quake", MIDDLE);
        helper.runAtTickTime(19, () -> {
            helper.assertValueEqual(stands.getHealth(), 40F, "health during the wind-up");
            jumps.setNoGravity(true);
            jumps.snapTo(jumps.position().add(0, 0.8, 0));
        });
        helper.runAtTickTime(45, () -> {
            helper.assertValueEqual(stands.getHealth(), 28F, "health of the one on the ground");
            helper.assertValueEqual(jumps.getHealth(), 40F, "health of the one in the air");
            helper.succeed();
        });
    }

    /** Whoever jumps the shock finds it on its back. The razors it has landed on stay deep until a wall jolts them loose. */
    @GameTest(maxTicks = 170)
    public void itDrivesItsRazorsInAndAWallJoltsThemLoose(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 7, 2, 3, Blocks.STONE);
        Razorback boar = (Razorback) attack(helper, "quake", START);
        boar.setRare(true);
        float full = boar.getHealth();
        DamageSource blow = helper.getLevel().damageSources().generic();
        helper.runAtTickTime(18, () -> helper.assertFalse(boar.hasRazorsDriven(), "It hasn't landed on them yet"));
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(boar.hasRazorsDriven(), "It should have driven them in");
            boar.hurtServer(helper.getLevel(), blow, 10);
            helper.assertValueEqual(boar.getHealth(), full - 15, "health after a blow of 10 to its belly");
        });
        helper.runAtTickTime(64, () -> {
            boar.hurtServer(helper.getLevel(), blow, 10);
            helper.assertValueEqual(boar.getHealth(), full - 25, "health after the same blow on its feet");
            Vec3 at = helper.absoluteVec(START);
            boar.snapTo(at.x, at.y, at.z, 0, 0);
            Poses.attack(boar, attackOf("charge"));
        });
        helper.runAtTickTime(115, () -> {
            helper.assertTrue(boar.isOpen(), "It should be stuck");
            helper.assertFalse(boar.hasRazorsDriven(), "The wall should have jolted its razors loose");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 260)
    public void theRazorsWorkLooseByThemselves(GameTestHelper helper) {
        Fixtures.floor(helper);
        Razorback boar = (Razorback) attack(helper, "quake", MIDDLE);
        boar.setRare(true);
        helper.runAtTickTime(210, () -> helper.assertTrue(boar.hasRazorsDriven(), "They should still be deep"));
        helper.runAtTickTime(235, () -> {
            helper.assertFalse(boar.hasRazorsDriven(), "They should be loose again");
            helper.succeed();
        });
    }

    /** Like a top, right through whoever is in its way, until a wall stops it. */
    @GameTest(maxTicks = 100)
    public void itSpinsUntilItHitsAWall(GameTestHelper helper) {
        wall(helper, 7, 2, 3, Blocks.STONE);
        LivingEntity ahead = toughCow(helper, MIDDLE.add(0, 0, 2));
        LivingEntity beside = toughCow(helper, MIDDLE.add(3.5, 0, 0));
        BeastEntity boar = attack(helper, "razor_spin", MIDDLE);
        int[] openedAt = {0};
        helper.onEachTick(() -> openedAt[0] = openedAt[0] == 0 && boar.isOpen() ? (int) helper.getTick() : openedAt[0]);
        helper.runAtTickTime(19, () -> helper.assertValueEqual(ahead.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(65, () -> {
            helper.assertTrue(ahead.getHealth() < 40, "It should have hit the one ahead");
            helper.assertValueEqual(beside.getHealth(), 40F, "health of the one that stands aside");
            helper.assertTrue(openedAt[0] > 20, "The wall should have opened it");
            helper.succeed();
        });
    }

    /** One that survives a blow meant for diamond armour. */
    private static LivingEntity toughCow(GameTestHelper helper, Vec3 at) {
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, at);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        cow.setHealth(40);
        return cow;
    }

    @GameTest(maxTicks = 110)
    public void aWeakOneThatMissesTurnsRoundOnce(GameTestHelper helper) {
        missAndReturn(helper, true);
    }

    @GameTest(maxTicks = 110)
    public void aHealthyOneThatMissesRests(GameTestHelper helper) {
        missAndReturn(helper, false);
    }

    /** It runs away from a player to the edge of a cliff. Only a weak one comes straight back. */
    private static void missAndReturn(GameTestHelper helper, boolean weak) {
        platform(helper, 7);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 4, -0.6));
        // Not noticed until the direction of the first charge is fixed.
        player.setGameMode(GameType.CREATIVE);
        BeastEntity boar = attack(helper, "charge", START.add(0, 4, 0.9));
        helper.runAtTickTime(26, () -> {
            player.setGameMode(GameType.SURVIVAL);
            boar.setTarget(player);
            if (weak) {
                // Only now, because getting a target heals it if the players of other tests are near.
                boar.setHealth(boar.getMaxHealth() / 5);
            }
        });
        helper.runAtTickTime(60, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before it can be back"));
        helper.runAtTickTime(100, () -> {
            helper.assertValueEqual(player.getHealth() < 20, weak, "whether it came back");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void itChargesWhenTheWayIsFree(GameTestHelper helper) {
        noticeAndHit(helper, 2);
    }

    @GameTest(maxTicks = 300)
    public void itNeverChargesWhenABlockIsInTheWay(GameTestHelper helper) {
        // One block high: both see over it, and the Razorback can climb it.
        wall(helper, 3, 2, 2, Blocks.STONE);
        noticeAndHit(helper, 8);
    }

    /** It notices a player by itself, and its first hit leaves the player with this health: 18 for the charge, 12 for the sweep. */
    private static void noticeAndHit(GameTestHelper helper, float healthLeft) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, START);
        BeastEntity boar = helper.spawn(RazorbackModule.TYPE.entity(), START.add(0, 0, 5.7));
        boar.setBeastLevel(3);
        neverOpens(helper, boar, 300);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), healthLeft, "health after the first hit");
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void lootingAndFireChangeTheMeat(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        int boars = 40;
        for (int i = 0; i < boars; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 1, MIDDLE.add(1, 0, 0)));
        }
        // 3 each without Looting, 4.5 with it. All the meat of a test lies in a few stacks that may have merged.
        int meat = Fixtures.count(helper, Items.PORKCHOP);
        helper.assertTrue(meat > boars * 3.7, "Looting III should bring more meat, but there were " + meat + " from " + boars);
        BeastEntity burning = Fixtures.beast(helper, RazorbackModule.TYPE, 1, MIDDLE.add(1, 0, 0));
        burning.igniteForSeconds(5);
        Fixtures.kill(player, burning);
        helper.assertTrue(Fixtures.count(helper, Items.COOKED_PORKCHOP) >= 2, "A burning one should leave cooked meat");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Setting up

    /** A level III Razorback without a will of its own that has just begun this attack, looking to the south. */
    static BeastEntity attack(GameTestHelper helper, String name, Vec3 at) {
        BeastEntity boar = helper.spawnWithNoFreeWill(RazorbackModule.TYPE.entity(), at);
        boar.setBeastLevel(3);
        boar.setYBodyRot(0);
        Poses.attack(boar, attackOf(name));
        return boar;
    }

    private static Attack attackOf(String name) {
        return RazorbackModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
    }

    static void neverOpens(GameTestHelper helper, BeastEntity boar, int until) {
        helper.onEachTick(() -> helper.assertFalse(helper.getTick() < until && boar.isOpen(), "It must not be stuck"));
    }

    /** Blocks across the whole test area at this distance to the south. */
    static void wall(GameTestHelper helper, int z, int fromY, int toY, Block block) {
        for (int x = 0; x < 8; x++) {
            for (int y = fromY; y <= toY; y++) {
                helper.setBlock(x, y, z, block);
            }
        }
    }

    /** Ground 4 blocks higher than usual, this long, with nothing around it. */
    private static void platform(GameTestHelper helper, int length) {
        for (int z = 0; z < length; z++) {
            wall(helper, z, 5, 5, Blocks.STONE);
        }
    }
}
