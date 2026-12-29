package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.razorback.Razorback;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.power.Targets;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** The Razorback's charge on every kind of ground, its other attacks, and what it does in each family of items. */
public final class RazorbackTests {
    /** Where its charges start. It looks to the south and runs off after a wind-up of 30 ticks. */
    private static final Vec3 START = new Vec3(4.5, 2, 1);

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

    // What only a rare one does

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

    /** Whoever jumps the shock finds it on its back. The swords it has landed on stay deep until a wall jolts them loose. */
    @GameTest(maxTicks = 170)
    public void itDrivesItsSwordsInAndAWallJoltsThemLoose(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 7, 2, 3, Blocks.STONE);
        Razorback boar = (Razorback) attack(helper, "quake", START);
        boar.setRare(true);
        float full = boar.getHealth();
        DamageSource blow = helper.getLevel().damageSources().generic();
        helper.runAtTickTime(18, () -> helper.assertFalse(boar.hasSwordsDriven(), "It hasn't landed on them yet"));
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(boar.hasSwordsDriven(), "It should have driven them in");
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
            helper.assertFalse(boar.hasSwordsDriven(), "The wall should have jolted its swords loose");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 260)
    public void theSwordsWorkLooseByThemselves(GameTestHelper helper) {
        Fixtures.floor(helper);
        Razorback boar = (Razorback) attack(helper, "quake", MIDDLE);
        boar.setRare(true);
        helper.runAtTickTime(210, () -> helper.assertTrue(boar.hasSwordsDriven(), "They should still be deep"));
        helper.runAtTickTime(235, () -> {
            helper.assertFalse(boar.hasSwordsDriven(), "They should be loose again");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 50)
    public void theSwordsHitAllRoundButNotFar(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = toughCow(helper, MIDDLE.add(0, 0, 2));
        LivingEntity behind = toughCow(helper, MIDDLE.add(0, 0, -2));
        LivingEntity away = toughCow(helper, MIDDLE.add(2.9, 0, 2.9));
        attack(helper, "sword_spin", MIDDLE);
        helper.runAtTickTime(13, () -> helper.assertValueEqual(ahead.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(ahead.getHealth(), 26F, "health of the one ahead");
            helper.assertValueEqual(behind.getHealth(), 26F, "health of the one behind");
            helper.assertValueEqual(away.getHealth(), 40F, "health of the one that stepped back");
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
    public void aColdKillLeavesMeatLeatherAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        int meat = Fixtures.count(helper, Items.PORKCHOP);
        helper.assertTrue(meat >= 2 && meat <= 4, "Expected 2 to 4 porkchops, got " + meat);
        helper.assertTrue(Fixtures.count(helper, Items.LEATHER) >= 1, "No leather");
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "Too little essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void lootingAndFireChangeTheMeat(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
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

    @GameTest(maxTicks = 80)
    public void fromABookItIsNeverStuck(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 7, 2, 3, Blocks.STONE);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1));
        BeastEntity boar = attack(helper, "charge", START);
        boar.startHelping(player, 3, 400);
        neverOpens(helper, boar, 60);
        helper.runAtTickTime(45, () -> helper.assertTrue(helper.relativeVec(boar.position()).z > 5, "It should have run into the wall"));
        helper.runAtTickTime(60, () -> {
            boar.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void fromABookItHitsTwiceAsHard(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 3));
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, new Vec3(4.5, 2, 5.5));
        BeastEntity boar = RazorbackModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = helper.absoluteVec(START);
        boar.snapTo(at.x, at.y, at.z, 0, 0);
        boar.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(boar);
        player.setLastHurtMob(ravager);
        helper.runAtTickTime(100, () -> {
            float lost = ravager.getMaxHealth() - ravager.getHealth();
            helper.assertTrue(lost >= 9, "Expected at least one hit of 9, but it lost " + lost);
            helper.assertValueEqual(cow.getHealth(), 10F, "health of a harmless cow in the way");
            boar.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Powers, all at level III

    @GameTest
    public void meleeAddsDamage(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 4.5F, "damage: 2 of the sword and 2.5 of the beast");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Real stabs into the air. The player looks to the south, which is along z. */
    @GameTest
    public void aStabWithASpearCarriesThePlayer(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SPEAR);
        carries(helper, player, 0.687, "at level III, for 1.5 blocks");
        player.setShiftKeyDown(true);
        carries(helper, player, 0, "while sneaking");
        player.setShiftKeyDown(false);
        player.getFoodData().setFoodLevel(6);
        carries(helper, player, 0, "of a hungry player");
        player.getFoodData().setFoodLevel(20);
        player.getMainHandItem().enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LUNGE), 2);
        carries(helper, player, 0.687 + 0.916, "together with Lunge II");
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_SWORD, RazorbackModule.TYPE, 3));
        player.setDeltaMovement(Vec3.ZERO);
        player.attack(helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock()));
        helper.assertValueEqual(player.getDeltaMovement().z, 0.0, "push after a blow with a sword");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Stabs once with the spear in the player's hand and checks how fast that makes the player. */
    private static void carries(GameTestHelper helper, ServerPlayer player, double expected, String when) {
        player.setDeltaMovement(Vec3.ZERO);
        player.getMainHandItem().get(DataComponents.PIERCING_WEAPON).attack(player, EquipmentSlot.MAINHAND);
        double speed = player.getDeltaMovement().z;
        helper.assertTrue(Math.abs(speed - expected) < 0.001, "Push " + when + ": expected " + expected + ", got " + speed);
    }

    @GameTest
    public void withAHushmothItStabsInTheBack(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD);
        BeastItems.put(player.getMainHandItem(), new BoundBeast(HushmothModule.TYPE, 3));
        // Always 4 of the sword and 2.5 of the Razorback. The player stands to the west. Stabbed in the back once, then
        // both the front and the back get the 45 % that the Hushmoth adds while unnoticed.
        stab(helper, player, Direction.WEST, 8.3F);
        stab(helper, player, Direction.EAST, 14.5F);
        stab(helper, player, Direction.EAST, 8.3F);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Hits a golem that looks in this direction for 4 damage, and checks what it loses. */
    private static void stab(GameTestHelper helper, ServerPlayer player, Direction looks, float expected) {
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        golem.setYHeadRot(looks.toYRot());
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
        helper.assertValueEqual(Math.round((golem.getMaxHealth() - golem.getHealth()) * 10), Math.round(expected * 10),
                "damage in tenths to one that looks " + looks);
        golem.discard();
    }

    @GameTest
    public void onlyAFullDrawAddsDamage(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW);
        for (boolean full : new boolean[] {true, false}) {
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem().copy());
            arrow.setCritArrow(full);
            shoot(helper, player.damageSources().arrow(arrow, player), full ? 8 : 2);
        }
        // A trident only flies when it is fully drawn.
        ThrownTrident trident = new ThrownTrident(helper.getLevel(), player, Fixtures.with(Items.TRIDENT, RazorbackModule.TYPE, 3));
        shoot(helper, player.damageSources().trident(trident, player), 8);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Hits a golem for 2 damage and checks what it loses. */
    private static void shoot(GameTestHelper helper, DamageSource source, float expected) {
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        golem.hurtServer(helper.getLevel(), source, 2);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), expected, "damage of " + source.getDirectEntity());
        golem.discard();
    }

    @GameTest(maxTicks = 100)
    public void diggingBuildsMomentumAndLosesIt(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_PICKAXE);
        dig(helper, player, 3);
        helper.runAtTickTime(15, () -> {
            speedIs(helper, player, 1.12);
            dig(helper, player, 12);
        });
        helper.runAtTickTime(30, () -> speedIs(helper, player, 1.45));
        helper.runAtTickTime(80, () -> {
            speedIs(helper, player, 1);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void dig(GameTestHelper helper, ServerPlayer player, int blocks) {
        BlockPos pos = Fixtures.middleBlock().above();
        for (int i = 0; i < blocks; i++) {
            helper.setBlock(pos, Blocks.STONE);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
        }
    }

    private static void speedIs(GameTestHelper helper, ServerPlayer player, double expected) {
        helper.assertValueEqual(Math.round(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) * 100), Math.round(expected * 100),
                "digging speed in percent");
    }

    @GameTest
    public void aShieldThrowsAway(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(2, 0, 0));
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(3, 0, 0));
        ItemStack shield = Fixtures.with(Items.SHIELD, RazorbackModule.TYPE, 3);
        PowerEvents.onGuard(player, shield, cow);
        helper.assertValueEqual(cow.getDeltaMovement(), new Vec3(1, 0.4, 0), "throw");
        helper.assertValueEqual(cow.getHealth(), 8F, "health after 2 damage");
        PowerEvents.onGuard(player, shield, beast);
        helper.assertValueEqual(Math.round(beast.getDeltaMovement().x * 100), 33L, "throw of a wild beast, in hundredths");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aRodPullsNearAndHurts(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack rod = Fixtures.with(Items.FISHING_ROD, RazorbackModule.TYPE, 3);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(2, 0, 0));
        PowerEvents.onGuard(player, rod, cow);
        helper.assertTrue(cow.getDeltaMovement().x < -0.2 && cow.getDeltaMovement().x > -0.4, "The rod should pull it near, but not past");
        // What a plain rod did to one far below, and to a beast, which is thrown less.
        Vec3 plain = new Vec3(-1.2, 1, 0);
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(3, 0, 0));
        for (LivingEntity creature : new LivingEntity[] {cow, beast}) {
            creature.setDeltaMovement(plain);
            PowerEvents.onGuard(player, rod, creature);
            helper.assertValueEqual(creature.getDeltaMovement(), plain, "pull that was strong already");
        }
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(0, 0, 2));
        PowerEvents.onGuard(player, rod, husk);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "An enemy should be hurt");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void sprintingButtsAMonsterOnceInAWhile(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -1));
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.IRON_CHESTPLATE, RazorbackModule.TYPE, 3));
        // Far enough apart that they don't push each other away.
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(1.2, 0, -0.3));
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, MIDDLE.add(0, 0, 1.3));
        helper.runAtTickTime(14, () -> {
            helper.assertValueEqual(ravager.getHealth(), ravager.getMaxHealth(), "health while the player only stands there");
            player.setSprinting(true);
        });
        helper.runAtTickTime(28, () -> helper.assertValueEqual(ravager.getMaxHealth() - ravager.getHealth(), 3F, "damage"));
        helper.runAtTickTime(55, () -> {
            helper.assertValueEqual(ravager.getMaxHealth() - ravager.getHealth(), 3F, "damage before the pause is over");
            helper.assertValueEqual(cow.getHealth(), 10F, "health of a harmless cow");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Setting up

    /** A level III Razorback without a will of its own that has just begun this attack, looking to the south. */
    private static BeastEntity attack(GameTestHelper helper, String name, Vec3 at) {
        BeastEntity boar = helper.spawnWithNoFreeWill(RazorbackModule.TYPE.entity(), at);
        boar.setBeastLevel(3);
        boar.setYBodyRot(0);
        Poses.attack(boar, attackOf(name));
        return boar;
    }

    private static Attack attackOf(String name) {
        return RazorbackModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
    }

    private static void neverOpens(GameTestHelper helper, BeastEntity boar, int until) {
        helper.onEachTick(() -> helper.assertFalse(helper.getTick() < until && boar.isOpen(), "It must not be stuck"));
    }

    /** Blocks across the whole test area at this distance to the south. */
    private static void wall(GameTestHelper helper, int z, int fromY, int toY, Block block) {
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

    /** A player with a level III Razorback in this item. */
    private static ServerPlayer holding(GameTestHelper helper, Item item) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(item, RazorbackModule.TYPE, 3));
        return player;
    }
}
