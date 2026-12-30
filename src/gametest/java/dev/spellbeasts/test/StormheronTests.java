package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.lightning.BoltRing;
import dev.spellbeasts.power.PowerEvents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Stormheron's fight and its powers, with the numbers of docs/FIGHTS.md and docs/POWERS.md at level III. */
public final class StormheronTests {
    private static final Vec3 PERCH = new Vec3(4, 2, 0.5);
    private static final Vec3 PREY = new Vec3(4, 2, 5);

    private static Attack attack(String name) {
        return StormheronModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    /** A heron that only does what the test tells it to, with a target. */
    private static Stormheron heron(GameTestHelper helper, Vec3 at, LivingEntity target) {
        Stormheron heron = helper.spawn(StormheronModule.TYPE.entity(), at);
        heron.removeFreeWill();
        heron.setBeastLevel(3);
        heron.setTarget(target);
        return heron;
    }

    private static List<BoltRing> rings(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(BoltRing.class, helper.getBounds().inflate(4));
    }

    // The fight

    @GameTest(maxTicks = 60, skyAccess = true)
    public void boltHitsWhoeverStaysAndDoesNothingElse(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, PREY);
        Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, PREY.add(1, 0, 0));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, PREY.add(-1, 0, 0));
        Poses.attack(heron(helper, PERCH, player), attack("call"));
        helper.runAtTickTime(28, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the bolt"));
        helper.runAtTickTime(45, () -> {
            helper.assertValueEqual(player.getHealth(), 3F, "health after the bolt");
            helper.assertFalse(player.isOnFire() || creeper.isOnFire(), "The bolt must not burn anyone");
            helper.assertTrue(creeper.getHealth() < creeper.getMaxHealth() && !creeper.isPowered(), "It hurts a creeper but doesn't charge it");
            helper.assertTrue(villager.isAlive() && villager.getHealth() == villager.getMaxHealth(), "A villager beside the prey must be spared");
            helper.assertBlockNotPresent(Blocks.FIRE, new BlockPos(0, 2, 0), new BlockPos(7, 3, 7));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 50, skyAccess = true)
    public void onLandYouGetOutByWalking(GameTestHelper helper) {
        // The ring stands still 15 ticks after the start.
        walksOut(helper, 15);
    }

    @GameTest(maxTicks = 50, skyAccess = true)
    public void inShallowWaterYouGetOutByWading(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 2, z, Blocks.WATER);
            }
        }
        // Here it stands still at once.
        walksOut(helper, 0);
    }

    /** Someone who waits until the ring stands still, sees it 150 ms late, and then walks away without sprinting. */
    private static void walksOut(GameTestHelper helper, int standsAt) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, PREY.add(0, 0, -1));
        // Until it knows whether it stands in water.
        player.doTick();
        Poses.attack(heron(helper, PERCH, player), attack("call"));
        helper.onEachTick(() -> {
            player.doTick();
            if (helper.getTick() >= standsAt + 3) {
                // What the player's own client does while W is held down.
                player.setSpeed((float) player.getAttributeValue(Attributes.MOVEMENT_SPEED));
                player.travel(new Vec3(0, 0, 0.98));
            }
        });
        helper.runAtTickTime(28, () -> helper.assertFalse(rings(helper).isEmpty(), "The bolt should still be to come"));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health of someone who walked out of the ring");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 50, skyAccess = true)
    public void shieldDoesNotStopABoltFromAbove(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, PREY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        // It looks at the heron.
        player.snapTo(player.position(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        Poses.attack(heron(helper, PERCH, player), attack("call"));
        helper.runAtTickTime(28, () -> helper.assertTrue(player.isBlocking(), "The shield should be up"));
        // Right after the bolt, before a well-fed player heals.
        helper.runAtTickTime(34, () -> {
            helper.assertValueEqual(player.getHealth(), 3F, "health behind a shield");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 170, skyAccess = true)
    public void neverCallsOnSomeoneHighAboveTheGround(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        // The column below its middle is the floor, as for someone who leans over the edge of a pillar.
        LivingEntity golem = fight(helper, 3, PREY.add(0, 6, 2), seen);
        golem.setNoGravity(true);
        helper.runAtTickTime(160, () -> {
            helper.assertTrue(seen.isEmpty(), "It attacked someone out of reach: " + seen);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void ringFollowsThenStandsStill(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, PREY);
        Poses.attack(heron(helper, PERCH, player), attack("call"));
        helper.runAtTickTime(4, () -> player.snapTo(helper.absoluteVec(PREY.add(-2, 0, 0))));
        Vec3[] stopped = new Vec3[1];
        helper.runAtTickTime(18, () -> {
            stopped[0] = rings(helper).getFirst().position();
            helper.assertTrue(stopped[0].distanceTo(player.position()) < 0.2, "The ring should have followed");
            player.snapTo(helper.absoluteVec(PREY));
        });
        helper.runAtTickTime(26, () -> helper.assertValueEqual(rings(helper).getFirst().position(), stopped[0], "place of the full ring"));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health outside the ring");
            helper.assertTrue(rings(helper).isEmpty(), "The ring should be gone");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100, skyAccess = true)
    public void rodSendsTheBoltBackOnceInTenSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        rod(helper, Blocks.LIGHTNING_ROD.asList().getLast());
        ServerPlayer player = Fixtures.player(helper, PREY);
        Stormheron heron = heron(helper, PERCH, player);
        Poses.attack(heron, attack("call"));
        helper.runAtTickTime(28, () -> helper.assertFalse(heron.isOpen(), "It must not open before the bolt"));
        helper.runAtTickTime(36, () -> {
            helper.assertTrue(heron.isOpen(), "The charge should have jumped back");
            helper.assertValueEqual(player.getHealth(), 20F, "health beside the rod");
            Poses.idle(heron);
            Poses.attack(heron, attack("call"));
        });
        helper.runAtTickTime(80, () -> {
            helper.assertValueEqual(player.getHealth(), 3F, "health while the rod rests");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void farFromTheRodItIsSafe(GameTestHelper helper) {
        Fixtures.floor(helper);
        rod(helper, Blocks.LIGHTNING_ROD.asList().getFirst());
        ServerPlayer player = Fixtures.player(helper, PREY);
        Stormheron heron = heron(helper, new Vec3(4, 2, 0.5), player);
        heron.setNoGravity(true);
        heron.snapTo(helper.absoluteVec(new Vec3(4, 12, -4)));
        Poses.attack(heron, attack("call"));
        helper.runAtTickTime(40, () -> {
            helper.assertFalse(heron.isOpen(), "The charge must not jump further than 12 blocks");
            helper.assertValueEqual(player.getHealth(), 20F, "health beside the rod");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Two blocks from {@link #PREY}, so a bolt on the prey is caught. */
    private static void rod(GameTestHelper helper, Block rod) {
        helper.setBlock(6, 2, 5, rod);
    }

    @GameTest(maxTicks = 80, skyAccess = true)
    public void threeStepsLieAheadOfARunner(GameTestHelper helper) {
        Fixtures.floor(helper);
        // At one side, or the aim would end at the wall in front of them.
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 5));
        player.setKnownMovement(new Vec3(0.2, 0, 0));
        Stormheron heron = heron(helper, PERCH, player);
        // It needs a moment to see how fast they run.
        helper.runAtTickTime(10, () -> Poses.attack(heron, attack("call_triple")));
        helper.runAtTickTime(32, () -> {
            List<Double> ahead = rings(helper).stream().map(ring -> ring.getX() - player.getX()).sorted().toList();
            helper.assertValueEqual(ahead.size(), 3, "rings");
            // 20, 24 and 28 ticks of running.
            helper.assertTrue(Math.abs(ahead.get(0) - 4) < 0.1 && Math.abs(ahead.get(2) - 5.6) < 0.1, "Rings at " + ahead);
        });
        helper.runAtTickTime(70, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health of someone who stopped");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80, skyAccess = true)
    public void threeStepsHitThreeTimes(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PREY);
        Poses.attack(heron(helper, PERCH, golem), attack("call_triple"));
        float[] health = {golem.getHealth()};
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (golem.getHealth() < health[0]) {
                helper.assertValueEqual(health[0] - golem.getHealth(), 12F, "damage of one step");
                health[0] = golem.getHealth();
                hits[0]++;
            }
        });
        helper.runAtTickTime(65, () -> {
            helper.assertValueEqual(hits[0], 3, "hits");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void spearHitsOnlyInFront(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity front = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        LivingEntity side = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PERCH.add(-2.5, 0, 1));
        Poses.attack(heron(helper, PERCH, front), attack("spear"));
        helper.runAtTickTime(12, () -> helper.assertValueEqual(front.getHealth(), front.getMaxHealth(), "health before the stab"));
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(front.getMaxHealth() - front.getHealth(), 13F, "damage of the stab");
            helper.assertValueEqual(side.getHealth(), side.getMaxHealth(), "health of the one beside it");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300, skyAccess = true)
    public void underARoofItOnlyUsesTheSpear(GameTestHelper helper) {
        roof(helper);
        List<String> seen = new ArrayList<>();
        fight(helper, 3, PREY.add(0, 0, 2), seen);
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.stream().noneMatch(name -> name.startsWith("call")), "It called a bolt through a roof");
            helper.assertTrue(seen.contains("spear"), "It never came close");
        });
    }

    @GameTest(maxTicks = 330, skyAccess = true)
    public void everySecondCallIsThreeSteps(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        fight(helper, 3, PREY.add(0, 0, 2), seen);
        helper.succeedWhen(() -> helper.assertValueEqual(calls(seen, 3), List.of("call", "call_triple", "call"), "calls at level III"));
    }

    @GameTest(maxTicks = 330, skyAccess = true)
    public void belowLevelThreeItKnowsNoThreeSteps(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        fight(helper, 2, PREY.add(0, 0, 2), seen);
        helper.succeedWhen(() -> helper.assertValueEqual(calls(seen, 3), List.of("call", "call", "call"), "calls at level II"));
    }

    /** The first calls of a fight, without the stabs in between. */
    private static List<String> calls(List<String> seen, int count) {
        return seen.stream().filter(name -> name.startsWith("call")).limit(count).toList();
    }

    @GameTest(maxTicks = 330, skyAccess = true)
    public void healthyItCallsEvery70TicksAndWeakEvery45(GameTestHelper helper) {
        List<Long> healthy = callTimes(helper, new Vec3(0.5, 2, 0.5), 1);
        List<Long> weak = callTimes(helper, new Vec3(7.5, 2, 0.5), 0.2F);
        helper.succeedWhen(() -> {
            helper.assertTrue(healthy.size() >= 2 && weak.size() >= 2, "Still waiting for the second call");
            helper.assertTrue(Math.abs(healthy.get(1) - healthy.get(0) - 70) <= 2, "Healthy: " + healthy);
            helper.assertTrue(Math.abs(weak.get(1) - weak.get(0) - 45) <= 2, "Weak: " + weak);
        });
    }

    /** When a level II heron with this part of its health starts its calls, against a golem it can't kill. */
    private static List<Long> callTimes(GameTestHelper helper, Vec3 at, float health) {
        Fixtures.floor(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, at.add(0, 0, 7));
        Stormheron heron = helper.spawn(StormheronModule.TYPE.entity(), at);
        heron.setBeastLevel(2);
        heron.setHealth(heron.getMaxHealth() * health);
        List<Long> times = new ArrayList<>();
        boolean[] calling = {false};
        helper.onEachTick(() -> {
            // It must neither die nor walk into its spear range.
            golem.setHealth(golem.getMaxHealth());
            heron.snapTo(helper.absoluteVec(at));
            heron.setTarget(golem);
            boolean now = heron.currentAttack() != null && rings(helper).stream().anyMatch(ring -> ring.distanceTo(golem) < 1);
            if (now && !calling[0]) {
                times.add(helper.getTick());
            }
            calling[0] = now;
        });
        return times;
    }

    private static void roof(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 6, z, Blocks.STONE);
            }
        }
    }

    /** Lets it fight a golem that doesn't die, and writes down every attack it starts. Returns the golem. */
    private static LivingEntity fight(GameTestHelper helper, int level, Vec3 at, List<String> seen) {
        Fixtures.floor(helper);
        return fight(helper, level, PERCH, at, seen);
    }

    /** The same on whatever floor there is. */
    private static LivingEntity fight(GameTestHelper helper, int level, Vec3 perch, Vec3 at, List<String> seen) {
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, at);
        Stormheron heron = helper.spawn(StormheronModule.TYPE.entity(), perch);
        heron.setBeastLevel(level);
        Attack[] last = new Attack[1];
        helper.onEachTick(() -> {
            golem.setHealth(golem.getMaxHealth());
            heron.setTarget(golem);
            if (heron.currentAttack() != last[0]) {
                last[0] = heron.currentAttack();
                if (last[0] != null) {
                    seen.add(last[0].name());
                }
            }
        });
        return golem;
    }

    // The rare one

    /** Nobody in the middle is hurt by the circle, and the last bolt falls there. */
    @GameTest(maxTicks = 80, skyAccess = true)
    public void theCageSparesTheMiddleUntilTheEnd(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Poses.attack(rare(helper, player), attack("call_cage"));
        helper.runAtTickTime(20, () -> helper.assertValueEqual(rings(helper).size(), 6, "rings"));
        helper.runAtTickTime(45, () -> helper.assertValueEqual(player.getHealth(), 20F, "health inside the circle"));
        helper.runAtTickTime(54, () -> {
            helper.assertTrue(player.getHealth() < 6, "The last bolt should have hit, and left " + player.getHealth());
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80, skyAccess = true)
    public void theMarchWalksThroughItsPreyOnce(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PERCH.add(0, 0, 6));
        LivingEntity side = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PERCH.add(-3, 0, 4));
        Poses.attack(rare(helper, golem), attack("call_march"));
        helper.runAtTickTime(29, () -> helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth(), "health before the bolts"));
        helper.runAtTickTime(66, () -> {
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "The bolts should have come by");
            helper.assertValueEqual(side.getHealth(), side.getMaxHealth(), "health of the one beside them");
            helper.assertTrue(rings(helper).isEmpty(), "No ring should be left");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80, skyAccess = true)
    public void theDiveComesDownOnWhoeverStays(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PERCH.add(0, 0, 6));
        Stormheron heron = helper.spawn(StormheronModule.TYPE.entity(), PERCH);
        heron.setBeastLevel(3);
        heron.setRare(true);
        heron.setTarget(golem);
        Poses.attack(heron, attack("dive"));
        double[] highest = {0};
        helper.onEachTick(() -> highest[0] = Math.max(highest[0], helper.relativeVec(heron.position()).y));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(highest[0] > 4, "It should fly, not only reach " + highest[0]);
            helper.assertTrue(heron.distanceTo(golem) < 3, "It came down " + heron.distanceTo(golem) + " away");
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "It should have hit");
            helper.succeed();
        });
    }

    /** On wide ground, because such a big bird needs room to get away again after its dive. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 1500, skyAccess = true)
    public void onlyARareOneUsesTheRareAttacks(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        fight(helper, 3, new Vec3(22, 2, 12), new Vec3(22, 2, 22), seen);
        Stormheron heron = helper.getEntities(StormheronModule.TYPE.entity()).getFirst();
        List<String> rare = StormheronModule.TYPE.rareAttacks().stream().map(Attack::name).toList();
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(seen.stream().noneMatch(rare::contains), "An ordinary one used " + seen);
            heron.setRare(true);
        });
        helper.succeedWhen(() -> helper.assertTrue(seen.containsAll(rare), "So far only " + seen));
    }

    /** A rare one that only does what it is told. */
    private static Stormheron rare(GameTestHelper helper, LivingEntity target) {
        Stormheron heron = heron(helper, PERCH, target);
        heron.setRare(true);
        return heron;
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void helperCallsWithoutHurtingAnimals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-3, 0, 0));
        LivingEntity creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, PREY);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, PREY.add(1, 0, 0));
        helper(helper, player);
        player.setLastHurtMob(creeper);
        // It walks, and a helper's ring goes with it to the end.
        helper.runAtTickTime(25, () -> creeper.snapTo(helper.absoluteVec(PREY.add(0, 0, 1.5))));
        helper.runAtTickTime(50, () -> {
            helper.assertValueEqual(creeper.getMaxHealth() - creeper.getHealth(), 4.5F, "damage of a helper's bolt");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a harmless cow");
            helper.assertValueEqual(player.getHealth(), 20F, "health of the owner");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200, skyAccess = true)
    public void helperUsesItsSpearUnderARoof(GameTestHelper helper) {
        Fixtures.floor(helper);
        roof(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-3, 0, 0));
        LivingEntity creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, PREY.add(0, 0, 1.5));
        helper(helper, player);
        player.setLastHurtMob(creeper);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(creeper.getMaxHealth() - creeper.getHealth(), 4.5F, "damage of a helper's spear");
            Fixtures.leave(player);
        });
    }

    /** Calls a level III heron out of a book. */
    private static void helper(GameTestHelper helper, ServerPlayer owner) {
        Stormheron heron = StormheronModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        heron.snapTo(helper.absoluteVec(PERCH));
        heron.startHelping(owner, 3, 600);
        helper.getLevel().addFreshEntity(heron);
    }

    /** 40 herons each: far more than chance needs to show the difference. */
    @GameTest
    public void dropsFeathersAndCopperAndMoreWithLooting(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        killMany(helper, player);
        int feathers = Fixtures.count(helper, Items.FEATHER);
        int copper = Fixtures.count(helper, Items.RAW_COPPER);
        helper.assertTrue(feathers > 60 && feathers < 100, "About 80 feathers, not " + feathers);
        helper.assertTrue(copper > 20 && copper < 60, "About 40 raw copper, not " + copper);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        killMany(helper, player);
        int moreFeathers = Fixtures.count(helper, Items.FEATHER) - feathers;
        int moreCopper = Fixtures.count(helper, Items.RAW_COPPER) - copper;
        helper.assertTrue(moreFeathers > 110 && moreFeathers < 170, "About 140 feathers with Looting III, not " + moreFeathers);
        helper.assertTrue(moreCopper > 70 && moreCopper < 130, "About 100 raw copper with Looting III, not " + moreCopper);
        Fixtures.leave(player);
        helper.succeed();
    }

    private static void killMany(GameTestHelper helper, ServerPlayer player) {
        for (int i = 0; i < 40; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, StormheronModule.TYPE, 1, MIDDLE));
        }
    }

    // The powers

    @GameTest(maxTicks = 100)
    public void everyFourthHitDischargesAndJumps(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.IRON_SWORD);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        LivingEntity near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(1, 0, 1));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(1, 0, -1));
        for (int hit = 1; hit <= 4; hit++) {
            float expected = hit == 4 ? 1 + 4.5F : 1;
            helper.runAtTickTime(hit * 20, () -> {
                float before = golem.getHealth();
                golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
                helper.assertValueEqual(before - golem.getHealth(), expected, "damage of a hit");
            });
        }
        helper.runAtTickTime(85, () -> {
            // Armour takes a little of it.
            helper.assertTrue(near.getHealth() < near.getMaxHealth(), "It should have jumped to the husk");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a harmless cow");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 90)
    public void arrowCallsABoltASecondLater(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.BOW);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        shoot(helper, player, golem);
        float hit = golem.getHealth();
        helper.runAfterDelay(15, () -> helper.assertValueEqual(golem.getHealth(), hit, "health before the bolt"));
        helper.runAfterDelay(25, () -> helper.assertValueEqual(hit - golem.getHealth(), 5F, "damage of the bolt"));
        // Later, or the game would ignore a hit so soon after the last one.
        helper.runAfterDelay(45, () -> shoot(helper, player, golem));
        helper.runAfterDelay(75, () -> {
            helper.assertValueEqual(hit - golem.getHealth(), 6F, "damage with the second arrow, too soon for another bolt");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Hits it with an arrow for 1 damage, fired with what the player holds. */
    private static void shoot(GameTestHelper helper, ServerPlayer player, LivingEntity target) {
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem());
        target.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 1);
    }

    @GameTest(maxTicks = 100)
    public void guardShocksAndStuns(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.SHIELD);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, StormheronModule.TYPE, 3, MIDDLE.add(2, 0, 0));
        PowerEvents.onGuard(player, player.getMainHandItem(), golem);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 3F, "damage of the shock");
        helper.assertTrue(golem.hasEffect(MobEffects.SLOWNESS), "It should be stunned");
        PowerEvents.onGuard(player, player.getMainHandItem(), golem);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 3F, "damage while the shock rests");
        helper.runAfterDelay(61, () -> {
            helper.assertFalse(golem.hasEffect(MobEffects.SLOWNESS), "The stun should be over");
            PowerEvents.onGuard(player, player.getMainHandItem(), beast);
            helper.assertValueEqual(beast.getMaxHealth() - beast.getHealth(), 3F, "damage to a wild beast");
            helper.assertFalse(beast.hasEffect(MobEffects.SLOWNESS), "A wild beast can't be stunned");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void armourStopsRealLightningAndItsFire(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.IRON_BOOTS, StormheronModule.TYPE, 3));
        helper.onEachTick(player::doTick);
        helper.spawn(EntityTypes.LIGHTNING_BOLT, MIDDLE);
        helper.runAtTickTime(5, () -> helper.assertBlockPresent(Blocks.FIRE, Fixtures.middleBlock()));
        helper.runAtTickTime(70, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after lightning and three seconds in its fire");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void armourHelpsAWaderLessThanASwimmer(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.IRON_BOOTS, StormheronModule.TYPE, 3));
        helper.setBlock(Fixtures.middleBlock(), Blocks.WATER);
        helper.onEachTick(() -> {
            // Nothing else ticks a player without a connection, and only a tick notices the water.
            player.doTick();
            player.setOnGround(helper.getTick() < 20);
        });
        // 15 % of 0.4 and of 0.8.
        helper.runAtTickTime(18, () -> assertWaterBonus(helper, player, 0.06));
        helper.runAtTickTime(38, () -> {
            assertWaterBonus(helper, player, 0.12);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void assertWaterBonus(GameTestHelper helper, ServerPlayer player, double expected) {
        double bonus = player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY);
        helper.assertTrue(Math.abs(bonus - expected) < 0.001, "The bonus in water should be " + expected + ", not " + bonus);
    }
    @GameTest(maxTicks = 40)
    public void sneakingWhileGlidingBeatsTheWingsOnce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.ELYTRA, StormheronModule.TYPE, 3));
        // Better boots must not take the wing beat away from the elytra.
        player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.IRON_BOOTS, StormheronModule.TYPE, 5));
        double[] fastest = {0};
        helper.onEachTick(() -> {
            player.startFallFlying();
            fastest[0] = Math.max(fastest[0], player.getDeltaMovement().length());
        });
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(fastest[0] < 0.3, "It must not push without sneaking");
            player.setShiftKeyDown(true);
        });
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(Math.abs(fastest[0] - 0.6) < 0.15, "Speed of the wing beat: " + fastest[0]);
            player.setDeltaMovement(Vec3.ZERO);
            fastest[0] = 0;
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(fastest[0] < 0.3, "It must rest after a wing beat");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** A player with a level III Stormheron in this item. */
    private static ServerPlayer holding(GameTestHelper helper, Item item) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1.5, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(item, StormheronModule.TYPE, 3));
        return player;
    }
}
