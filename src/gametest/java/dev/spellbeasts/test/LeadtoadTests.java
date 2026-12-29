package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.leadtoad.Leadtoad;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.Targets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Leadtoad's fight. Unless a test says otherwise it looks along positive z and has no will of its own. */
public final class LeadtoadTests {
    private static final Attack HOP = LeadtoadModule.TYPE.attacks().get(0);
    private static final Attack HIGH_HOP = LeadtoadModule.TYPE.attacks().get(1);
    private static final Attack TONGUE = LeadtoadModule.TYPE.attacks().get(2);
    private static final Attack HEAVY = LeadtoadModule.TYPE.attacks().get(3);
    private static final Attack QUAKE = LeadtoadModule.TYPE.rareAttacks().get(0);
    private static final Attack LASH = LeadtoadModule.TYPE.rareAttacks().get(1);

    /** Leaves room ahead of it. */
    private static final Vec3 START = new Vec3(4, 2, 1);
    /** Its flight and 80 ticks on its back. */
    private static final int BATTED_OPEN = 94;

    // Heavy on the ground, light in the air

    @GameTest
    public void onTheGroundItTakesLessThanHalfAndStaysPut(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        assertLoses(helper, toad, 4, () -> hit(player, toad, 10));
        helper.assertFalse(toad.isOpen(), "Only a hit in the air opens it");
        helper.assertTrue(toad.getDeltaMovement().horizontalDistance() < 0.01, "It was pushed");
        Targets.toss(toad, new Vec3(1, 0, 0), 2);
        helper.assertTrue(toad.getDeltaMovement().horizontalDistance() < 0.01, "It was thrown");
        // While it winds up it still sits on the ground.
        Poses.attack(toad, HOP);
        assertLoses(helper, toad, 4, () -> hit(player, toad, 10));
        Poses.idle(toad);
        toad.open(20);
        assertLoses(helper, toad, 20, () -> hit(player, toad, 10));
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 180)
    public void aHitInTheAirBatsItAwayAndOpensIt(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        // It must not fly out of the test.
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 8; y++) {
                helper.setBlock(x, y, 7, Blocks.STONE);
            }
        }
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, -0.8));
        Poses.attack(toad, HOP);
        int batted = HOP.windUp() + 4;
        helper.runAfterDelay(batted, () -> {
            helper.assertFalse(toad.onGround(), "It should be in the air");
            // Full damage: it opens only after this hit.
            assertLoses(helper, toad, 4, () -> hit(player, toad, 4));
            helper.assertTrue(toad.isOpen(), "It should be open");
            helper.assertTrue(toad.getDeltaMovement().z > 1, "It should fly where the player looks");
        });
        // With the drag of the air it flies 4 blocks in 5 ticks and 8 in 14.
        helper.runAfterDelay(batted + 5, () ->
                helper.assertTrue(helper.relativeVec(toad.position()).z > 4.5, "It flew only to " + helper.relativeVec(toad.position())));
        helper.runAfterDelay(batted + 30, () -> {
            helper.assertTrue(toad.onGround(), "It should lie there by now");
            assertLoses(helper, toad, 8, () -> hit(player, toad, 4));
        });
        helper.runAfterDelay(batted + BATTED_OPEN - 2, () -> helper.assertTrue(toad.isOpen(), "80 ticks on its back"));
        helper.runAfterDelay(batted + BATTED_OPEN + 2, () -> {
            helper.assertFalse(toad.isOpen(), "It should be up again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void anArrowBatsItToo(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, START);
        Poses.attack(toad, HOP);
        helper.runAfterDelay(HOP.windUp() + 4, () -> {
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(-2, 0, 0);
            toad.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 2);
            helper.assertTrue(toad.isOpen(), "It should be open");
            helper.assertTrue(toad.getDeltaMovement().x < -1, "It should fly the way of the arrow");
            toad.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aHitNeverBatsItIntoLava(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        helper.setBlock(4, 1, 6, Blocks.LAVA);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, -0.8));
        Poses.attack(toad, HOP);
        helper.runAfterDelay(HOP.windUp() + 3, () -> {
            hit(player, toad, 1);
            helper.assertTrue(toad.isOpen(), "It should still be open");
            helper.assertTrue(toad.getDeltaMovement().horizontalDistance() < 0.01, "It should fall straight down");
        });
        helper.runAfterDelay(HOP.windUp() + 30, () -> {
            helper.assertTrue(toad.onGround() && !toad.isInLava(), "It should lie on the ground");
            // Before it runs into the test next door.
            helper.setBlock(4, 1, 6, Blocks.STONE);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void poisonDoesNotBatIt(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        Poses.attack(toad, HOP);
        helper.runAfterDelay(HOP.windUp() + 4, () -> {
            DamageSource magic = toad.damageSources().magic();
            assertLoses(helper, toad, 1, () -> toad.hurtServer(helper.getLevel(), magic, 1));
            helper.assertFalse(toad.isOpen(), "Nothing pushed it");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void onItsWayItHitsEnemiesOnly(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, -0.8));
        // On blocks, because it flies at the height of a head.
        helper.setBlock(4, 2, 4, Blocks.STONE);
        helper.setBlock(3, 2, 4, Blocks.STONE);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 3, 4.5));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(3.9, 3, 4.5));
        Poses.attack(toad, HOP);
        helper.runAfterDelay(HOP.windUp() + 3, () -> hit(player, toad, 1));
        helper.runAfterDelay(HOP.windUp() + 13, () -> {
            // 5, less the little armour that a husk has by itself.
            float lost = husk.getMaxHealth() - husk.getHealth();
            helper.assertTrue(lost > 4 && lost <= 5, "The husk lost " + lost);
            helper.assertValueEqual(villager.getHealth(), villager.getMaxHealth(), "health of the villager");
            toad.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void fireLavaAndFallsDoNothing(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        assertLoses(helper, toad, 0, () -> toad.hurtServer(helper.getLevel(), toad.damageSources().lava(), 4));
        assertLoses(helper, toad, 0, () -> toad.causeFallDamage(40, 1, toad.damageSources().fall()));
        toad.kill(helper.getLevel());
        helper.assertFalse(toad.isAlive(), "Its weight must not stop /kill");
        helper.succeed();
    }

    // Its attacks

    @GameTest(maxTicks = 80)
    public void theHopHitsWhoeverStays(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        ServerPlayer near = Fixtures.player(helper, START.add(0, 0, 5));
        ServerPlayer aside = Fixtures.player(helper, START.add(2.4, 0, 5));
        toad.setTarget(near);
        Poses.attack(toad, HOP);
        helper.runAfterDelay(HOP.windUp() + 15, () -> assertLost(helper, near, 0));
        helper.runAfterDelay(HOP.windUp() + 19, () -> {
            helper.assertTrue(toad.distanceTo(near) < 0.8, "It should land on its target, not " + toad.distanceTo(near) + " away");
            assertLost(helper, near, 14);
            assertLost(helper, aside, 0);
            Fixtures.leave(near);
            Fixtures.leave(aside);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void steppingAsideDodgesTheHop(GameTestHelper helper) {
        assertWalksAway(helper, HOP, new Vec3(0, 0, 5), HOP.windUp() - 6);
    }

    @GameTest(maxTicks = 80)
    public void steppingAsideDodgesTheTongue(GameTestHelper helper) {
        assertWalksAway(helper, TONGUE, new Vec3(0, 0, 6), TONGUE.windUp() - 6);
    }

    @GameTest(maxTicks = 120, skyAccess = true)
    public void walkingOutOfTheShadowDodgesTheHighHop(GameTestHelper helper) {
        // Its shadow has stood still for a moment before the player goes.
        assertWalksAway(helper, HIGH_HOP, new Vec3(-2, 0, 3), HIGH_HOP.windUp() + 26);
    }

    /** Someone there walks to one side, no faster than a player walks, from this tick on. */
    private static void assertWalksAway(GameTestHelper helper, Attack attack, Vec3 from, int since) {
        Leadtoad toad = leadtoad(helper, START);
        ServerPlayer player = Fixtures.player(helper, START.add(from));
        toad.setTarget(player);
        Poses.attack(toad, attack);
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (++ticks[0] > since && ticks[0] < since + 17) {
                player.setPos(player.position().add(4.3 / 20, 0, 0));
            }
        });
        helper.runAfterDelay(attack.length(), () -> {
            assertLost(helper, player, 0);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120, skyAccess = true)
    public void theHighHopFollowsAndThenFalls(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 4));
        toad.setTarget(player);
        Poses.attack(toad, HIGH_HOP);
        Vec3[] stopped = {null};
        helper.runAfterDelay(HIGH_HOP.windUp() + 14, () -> player.setPos(player.position().add(1.5, 0, 0)));
        helper.runAfterDelay(HIGH_HOP.windUp() + 25, () -> {
            stopped[0] = toad.position();
            helper.assertTrue(stopped[0].y - player.getY() > 12, "Only " + (stopped[0].y - player.getY()) + " blocks up");
            helper.assertTrue(stopped[0].subtract(player.position()).horizontalDistance() < 0.3, "It should be right above its target");
            assertLost(helper, player, 0);
        });
        helper.runAfterDelay(HIGH_HOP.windUp() + 42, () -> assertLost(helper, player, 0));
        helper.runAfterDelay(HIGH_HOP.windUp() + 47, () -> {
            helper.assertTrue(toad.onGround(), "It should be down");
            helper.assertTrue(toad.position().subtract(stopped[0]).horizontalDistance() < 0.1, "It moved aside while the shadow stood still");
            assertLost(helper, player, 18);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120, skyAccess = true)
    public void aHitBringsItDownFromTheHighHop(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, START);
        player.setYRot(180);
        toad.setTarget(player);
        Poses.attack(toad, HIGH_HOP);
        helper.runAfterDelay(HIGH_HOP.windUp() + 20, () -> {
            hit(player, toad, 1);
            helper.assertTrue(toad.isOpen(), "It should be open");
            // Straight down, or it would leave the test.
            toad.setDeltaMovement(Vec3.ZERO);
        });
        helper.runAfterDelay(HIGH_HOP.length(), () -> {
            assertLost(helper, player, 0);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theTonguePullsTheFirstInLine(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        ServerPlayer first = Fixtures.player(helper, START.add(0, 0, 5));
        ServerPlayer behind = Fixtures.player(helper, START.add(0, 0, 6.5));
        ServerPlayer aside = Fixtures.player(helper, START.add(1, 0, 4));
        Poses.attack(toad, TONGUE);
        helper.runAfterDelay(TONGUE.windUp() - 1, () -> assertLost(helper, first, 0));
        helper.runAfterDelay(TONGUE.windUp() + 6, () -> {
            assertLost(helper, first, 7);
            // 4 blocks, as fast as a throw of that length.
            double pull = first.getDeltaMovement().z;
            helper.assertTrue(Math.abs(pull + 4 / Targets.THROW_LENGTH) < 0.05, "Pulled at " + pull);
            assertLost(helper, behind, 0);
            assertLost(helper, aside, 0);
            Fixtures.leave(first);
            Fixtures.leave(behind);
            Fixtures.leave(aside);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void theHeavyStampDragsAndThenHits(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, new Vec3(1, 2, 1));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(1, 2, 6));
        ServerPlayer near = Fixtures.player(helper, new Vec3(3, 2, 1));
        ServerPlayer away = Fixtures.player(helper, new Vec3(5, 2, 1));
        Poses.attack(toad, HEAVY);
        double[] before = {0};
        helper.runAfterDelay(HEAVY.windUp(), () -> before[0] = cow.distanceTo(toad));
        helper.runAfterDelay(HEAVY.windUp() + HEAVY.active() - 1, () -> {
            double dragged = before[0] - cow.distanceTo(toad);
            helper.assertTrue(dragged > 2 && dragged < 4.2, "Dragged " + dragged + " blocks");
            assertLost(helper, near, 0);
        });
        helper.runAfterDelay(HEAVY.windUp() + HEAVY.active() + 3, () -> {
            assertLost(helper, near, 13);
            assertLost(helper, away, 0);
            helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "The cow ended up beside it");
            Fixtures.leave(near);
            Fixtures.leave(away);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void aWeakOneHopsThreeTimes(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(1, 0, 0));
        // Kept alive, or it would lose its target.
        helper.onEachTick(() -> player.setHealth(player.getMaxHealth()));
        toad.setTarget(player);
        // After that, because it gains health for each player of the tests next door when it gets a target.
        toad.setHealth(10);
        Poses.attack(toad, HOP);
        int[] hops = {1};
        boolean[] wasWindingUp = {true};
        helper.onEachTick(() -> {
            hops[0] += toad.isWindingUp() && !wasWindingUp[0] ? 1 : 0;
            wasWindingUp[0] = toad.isWindingUp();
        });
        helper.runAfterDelay(HOP.length() * 4, () -> {
            helper.assertTrue(toad.currentAttack() == null, "It should rest by now");
            helper.assertValueEqual(hops[0], 3, "hops in a row");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // What only a rare one does

    @GameTest(maxTicks = 80)
    public void theQuakeRunsAlongTheGround(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        ServerPlayer near = Fixtures.player(helper, START.add(-2, 0, 0));
        ServerPlayer far = Fixtures.player(helper, START.add(0, 0, 5.5));
        // On a pillar, which the shock doesn't climb.
        helper.setBlock(6, 2, 4, Blocks.STONE);
        helper.setBlock(6, 3, 4, Blocks.STONE);
        ServerPlayer above = Fixtures.player(helper, new Vec3(6.5, 4, 4.5));
        // Nothing ticks these players, so they wouldn't notice the ground by themselves.
        List.of(near, far, above).forEach(player -> player.setOnGround(true));
        Poses.attack(toad, QUAKE);
        helper.runAfterDelay(18, () -> helper.assertFalse(toad.onGround(), "It should be in the air"));
        helper.runAfterDelay(QUAKE.windUp() - 1, () -> {
            helper.assertTrue(toad.onGround(), "It should have come down");
            assertLost(helper, near, 0);
        });
        helper.runAfterDelay(QUAKE.windUp() + 10, () -> {
            assertLost(helper, near, 14);
            assertLost(helper, far, 0);
        });
        helper.runAfterDelay(QUAKE.windUp() + 22, () -> {
            assertLost(helper, far, 14);
            assertLost(helper, above, 0);
            List.of(near, far, above).forEach(Fixtures::leave);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aHitBeforeTheQuakeBatsItAway(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, START);
        player.setYRot(180);
        Poses.attack(toad, QUAKE);
        helper.runAfterDelay(8, () -> {
            hit(player, toad, 1);
            helper.assertFalse(toad.isOpen(), "It still sits on the ground");
        });
        helper.runAfterDelay(17, () -> {
            hit(player, toad, 1);
            helper.assertTrue(toad.isOpen(), "It should be open");
            toad.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void onItsBackAfterTheQuakeNoLeadCoversIt(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, START);
        // The shock doesn't matter here.
        player.setGameMode(GameType.CREATIVE);
        Poses.attack(toad, QUAKE);
        helper.runAfterDelay(QUAKE.windUp() + 8, () -> {
            assertLoses(helper, toad, 10, () -> hit(player, toad, 10));
            helper.assertFalse(toad.isOpen(), "It isn't stunned");
        });
        helper.runAfterDelay(QUAKE.length() - 4, () -> {
            assertLoses(helper, toad, 4, () -> hit(player, toad, 10));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void aRareOneSplashesMoltenMetal(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, START);
        toad.setRare(true);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 4));
        toad.setTarget(player);
        Poses.attack(toad, HOP);
        helper.runAfterDelay(HOP.windUp() + 19, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth() && player.isOnFire(), "It should hit them and set them alight");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void whoeverItsTongueCatchesIsStampedOnAtOnce(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 4.5));
        BeastEntity toad = helper.spawn(LeadtoadModule.TYPE.entity(), START);
        toad.setBeastLevel(3);
        toad.setTarget(player);
        Poses.attack(toad, TONGUE);
        helper.runAfterDelay(TONGUE.length() + 12, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It should have caught them");
            helper.assertTrue(toad.currentAttack() != null && toad.currentAttack() != TONGUE, "It should be at it again already");
            toad.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void theLashGoesOnceAround(GameTestHelper helper) {
        Leadtoad toad = leadtoad(helper, MIDDLE);
        // It looks along z, and its right is towards the smaller x.
        ServerPlayer right = Fixtures.player(helper, MIDDLE.add(-2.5, 0, 0));
        ServerPlayer left = Fixtures.player(helper, MIDDLE.add(2.5, 0, 0));
        helper.setBlock(4, 2, 1, Blocks.STONE);
        ServerPlayer above = Fixtures.player(helper, new Vec3(4.5, 3, 1.5));
        Poses.attack(toad, LASH);
        helper.runAfterDelay(LASH.windUp() - 1, () -> assertLost(helper, right, 0));
        helper.runAfterDelay(LASH.windUp() + 11, () -> {
            assertLost(helper, right, 11);
            assertLost(helper, left, 0);
            helper.assertTrue(right.getDeltaMovement().z < -0.2, "It should be thrown along with the tongue, not " + right.getDeltaMovement());
        });
        helper.runAfterDelay(LASH.windUp() + 26, () -> {
            assertLost(helper, left, 11);
            assertLost(helper, above, 0);
            List.of(right, left, above).forEach(Fixtures::leave);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 2400, skyAccess = true)
    public void aRareOneUsesAllItsAttacks(GameTestHelper helper) {
        Set<Attack> seen = new HashSet<>();
        ServerPlayer player = watch(helper, 3, seen);
        helper.getEntities(LeadtoadModule.TYPE.entity()).getFirst().setRare(true);
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.size() == 6, "It only used " + seen);
            Fixtures.leave(player);
        });
    }

    // Its own choice

    @GameTest(maxTicks = 1000, skyAccess = true)
    public void atLevelThreeItUsesEveryAttack(GameTestHelper helper) {
        Set<Attack> seen = new HashSet<>();
        ServerPlayer player = watch(helper, 3, seen);
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.size() == 4, "It only used " + seen);
            helper.assertFalse(seen.contains(QUAKE) || seen.contains(LASH), "Only a rare one does that");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 100, skyAccess = true)
    public void anArcherWhoKeepsAwayIsNotSafe(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(7.5, 2, 7.5));
        BeastEntity toad = spawnAgainst(helper, player, 3);
        helper.succeedWhen(() -> {
            helper.assertTrue(toad.currentAttack() != null, "It should attack");
            helper.assertTrue(toad.currentAttack() == HIGH_HOP, "Nothing else reaches so far, but it used " + toad.currentAttack());
            toad.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 100, skyAccess = true)
    public void itHurriesWhenItsTargetIsFar(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(7.5, 2, 7.5));
        BeastEntity toad = spawnAgainst(helper, player, 1);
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

    /** A toad with a will of its own in the corner, about 10 blocks from the one opposite. */
    private static BeastEntity spawnAgainst(GameTestHelper helper, ServerPlayer player, int level) {
        BeastEntity toad = helper.spawn(LeadtoadModule.TYPE.entity(), new Vec3(0.5, 2, 0.5));
        toad.setBeastLevel(level);
        toad.setTarget(player);
        return toad;
    }

    @GameTest(maxTicks = 700, skyAccess = true)
    public void belowLevelThreeItNeverHopsHigh(GameTestHelper helper) {
        assertNoHighHop(helper, 2);
    }

    @GameTest(maxTicks = 700)
    public void underALowCeilingItNeverHopsHigh(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 7, z, Blocks.STONE);
            }
        }
        assertNoHighHop(helper, 3);
    }

    private static void assertNoHighHop(GameTestHelper helper, int level) {
        Set<Attack> seen = new HashSet<>();
        ServerPlayer player = watch(helper, level, seen);
        helper.runAfterDelay(600, () -> {
            helper.assertTrue(seen.contains(HOP), "It should have hopped");
            helper.assertFalse(seen.contains(HIGH_HOP), "It should not have hopped high");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Lets a toad with a will of its own fight a player who is now near and now a few blocks away. Notes its attacks. */
    private static ServerPlayer watch(GameTestHelper helper, int level, Set<Attack> seen) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 7));
        BeastEntity toad = helper.spawn(LeadtoadModule.TYPE.entity(), START);
        toad.setBeastLevel(level);
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            toad.setTarget(player);
            if (toad.currentAttack() != null) {
                seen.add(toad.currentAttack());
            } else if (helper.getTick() % 80 == 0) {
                // Nobody moves this player, so the tongue would never have a reason to come.
                player.setPos(helper.absoluteVec(new Vec3(4, 2, helper.relativeVec(toad.position()).z > 4 ? 1 : 7)));
            }
        });
        return player;
    }

    // What it leaves, where it lives, and how it helps

    @GameTest
    public void aColdKillLeavesNuggetsCreamAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        Fixtures.kill(player, leadtoad(helper, MIDDLE));
        helper.assertValueInBetween(3, Fixtures.count(helper, Items.IRON_NUGGET), 7, "iron nuggets");
        helper.assertValueInBetween(1, Fixtures.count(helper, Items.MAGMA_CREAM), 2, "magma cream");
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "essence is missing");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void itLivesInThreeBiomesOfTheNether(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        for (var home : Set.of(Biomes.BASALT_DELTAS, Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST)) {
            helper.assertTrue(biomes.getOrThrow(home).is(LeadtoadModule.TYPE.biomes()), home + " is missing");
        }
        helper.assertValueEqual(biomes.getOrThrow(LeadtoadModule.TYPE.biomes()).size(), 3, "biomes");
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
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, LeadtoadModule.TYPE, 3);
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
                helper.assertTrue(toad.currentAttack() == HOP, "A helper only hops");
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

    // Tools for these tests

    /**
     * At level III, looking along positive z. Without goals it carries out attacks but starts none, and never turns to a
     * player by itself.
     */
    private static Leadtoad leadtoad(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        Leadtoad toad = new Leadtoad(LeadtoadModule.TYPE.entity(), helper.getLevel()) {
            @Override
            protected void registerGoals() {
            }
        };
        toad.setBeastLevel(3);
        toad.snapTo(helper.absoluteVec(at), 0, 0);
        toad.setYHeadRot(0);
        toad.setYBodyRot(0);
        // Until its first tick the game thinks that it is in the air.
        toad.setOnGround(true);
        helper.getLevel().addFreshEntity(toad);
        return toad;
    }

    /** Hits it with the main hand. */
    private static void hit(ServerPlayer player, Leadtoad toad, float damage) {
        toad.damageCooldownTime = 0;
        toad.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    private static void assertLoses(GameTestHelper helper, BeastEntity beast, float expected, Runnable hit) {
        float before = beast.getHealth();
        hit.run();
        float lost = before - beast.getHealth();
        helper.assertTrue(Math.abs(lost - expected) < 0.01F, "It should lose " + expected + ", not " + lost);
    }

    private static void assertLost(GameTestHelper helper, ServerPlayer player, float expected) {
        float lost = player.getMaxHealth() - player.getHealth();
        helper.assertTrue(Math.abs(lost - expected) < 0.01F, "The player should have lost " + expected + ", not " + lost);
    }
}
