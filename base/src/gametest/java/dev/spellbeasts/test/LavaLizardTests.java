package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.lavalizard.LavaLizard;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The Slagmaw's fight. */
public final class LavaLizardTests {
    private static final Attack BITE = Arena.attack(LavaLizardModule.TYPE, "bite");
    private static final Attack TAIL = Arena.attack(LavaLizardModule.TYPE, "tail");
    private static final Attack SPIT = Arena.attack(LavaLizardModule.TYPE, "spit");
    private static final Attack FURNACE = Arena.attack(LavaLizardModule.TYPE, "furnace");
    private static final Attack POUNCE = Arena.attack(LavaLizardModule.TYPE, "pounce");
    private static final Attack ERUPTION = Arena.attack(LavaLizardModule.TYPE, "eruption");
    private static final Attack CRUST = Arena.attack(LavaLizardModule.TYPE, "crust");
    /** In the middle of the long breath. */
    private static final int BREATHING_IN = 15;

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void biteHurtsAndBurnsAfterItsWindUp(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        hitsAfterWindUp(helper, player, lizard(helper, player, 2.5), BITE, 9);
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void tailHitsWhoStandsBehindIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard lizard = lizard(helper, player, 2.5);
        turn(lizard, 180);
        Poses.attack(lizard, TAIL);
        helper.runAfterDelay(TAIL.length() + 1, () -> {
            helper.assertValueEqual(player.getHealth(), 10F, "health after the tail");
            helper.assertFalse(player.isOnFire(), "The tail doesn't burn");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void spitHitsWhoStandsStillAndTheGroundBurns(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(lizard(helper, player, 9), SPIT);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(player.getHealth() <= 10, "The glob should have hit, but health is " + player.getHealth());
            player.setHealth(20);
            player.clearFire();
        });
        helper.runAfterDelay(62, () -> {
            helper.assertTrue(player.isOnFire(), "The ground should still burn");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void steppingAsideDodgesTheSpit(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(lizard(helper, player, 9), SPIT);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            // From the moment the aim is fixed the player walks aside, at walking speed, into the gap between two globs.
            long steps = Math.clamp(helper.getTick() - start - (SPIT.windUp() - 5), 0, 12);
            Arena.stand(helper, player, Arena.CENTRE.add(steps * 0.215, 0, 0));
        });
        helper.runAfterDelay(60, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void furnaceHitsThreeTimes(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(lizard(helper, player, 5), FURNACE);
        int[] blows = {0};
        helper.onEachTick(() -> {
            // Fire takes 1, a blast 6.
            blows[0] += player.getHealth() < 15 ? 1 : 0;
            player.setHealth(20);
            Arena.stand(helper, player, Arena.CENTRE);
        });
        helper.runAfterDelay(FURNACE.length(), () -> {
            helper.assertValueEqual(blows[0], 3, "blasts");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void furnaceReachesNobodyWhoBacksOff(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(lizard(helper, player, 9), FURNACE);
        helper.runAfterDelay(FURNACE.length(), () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health 9 blocks away");
            done(helper, player);
        });
    }

    // The trick

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void aBlowAtTheThroatOpensIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard lizard = lizard(helper, player, 2.5);
        Poses.attack(lizard, FURNACE);
        helper.runAfterDelay(BREATHING_IN, () -> {
            lookAt(player, throat(lizard));
            hit(helper, player, lizard);
            helper.assertTrue(lizard.isOpen(), "It should choke");
            helper.assertTrue(Fixtures.trickWorked(lizard), "That is the trick");
        });
        helper.runAfterDelay(80, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "No fire came out");
            helper.assertTrue(lizard.isOpen(), "80 ticks aren't over yet");
        });
        helper.runAfterDelay(BREATHING_IN + 82, () -> {
            helper.assertFalse(lizard.isOpen(), "It should be up again");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void anArrowInTheThroatOpensIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard lizard = lizard(helper, player, 6);
        Poses.attack(lizard, FURNACE);
        helper.runAfterDelay(BREATHING_IN, () -> {
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            Vec3 way = throat(lizard).subtract(arrow.position());
            arrow.shoot(way.x, way.y, way.z, 3, 0);
            helper.getLevel().addFreshEntity(arrow);
        });
        helper.runAfterDelay(BREATHING_IN + 5, () -> {
            helper.assertTrue(lizard.isOpen(), "It should choke");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void otherBlowsDoNotOpenIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard lizard = lizard(helper, player, 2.5);
        lookAt(player, throat(lizard));
        hit(helper, player, lizard);
        helper.assertFalse(lizard.isOpen(), "It isn't breathing in");
        Poses.attack(lizard, FURNACE);
        helper.runAfterDelay(BREATHING_IN, () -> {
            // From behind, at the root of the tail.
            Vec3 behind = lizard.position().add(0, 0, -2.2);
            player.snapTo(behind.x, behind.y, behind.z, 0, 0);
            lookAt(player, lizard.position().add(0, 0.5, -0.7));
            float before = lizard.getHealth();
            hit(helper, player, lizard);
            helper.assertTrue(lizard.getHealth() < before, "The blow itself counts");
            helper.assertFalse(lizard.isOpen(), "Only the throat opens it");
            done(helper, player);
        });
    }

    // Rare ones

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void pounceHitsFromAfar(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        hitsAfterWindUp(helper, player, lizard(helper, player, 7), POUNCE, 6);
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void eruptionHitsWhoStandsStill(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(lizard(helper, player, 9), ERUPTION);
        int[] blows = {0};
        helper.onEachTick(() -> {
            blows[0] += player.getHealth() < 12 ? 1 : 0;
            player.setHealth(20);
            Arena.stand(helper, player, Arena.CENTRE);
        });
        helper.runAfterDelay(ERUPTION.length(), () -> {
            // The game protects the player for half a second after each, so not all five count.
            helper.assertTrue(blows[0] >= 2, "Only " + blows[0] + " vents hit");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void leavingTheMarksDodgesTheEruption(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(lizard(helper, player, 9), ERUPTION);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            // Walks round in a circle.
            double angle = (helper.getTick() - start) * 0.055;
            Arena.stand(helper, player, Arena.CENTRE.add(4 * Math.sin(angle), 0, 4 - 4 * Math.cos(angle)));
        });
        helper.runAfterDelay(ERUPTION.length(), () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after walking on");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 140)
    public void itsCrustIsHardAndThenItIsSoft(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard lizard = lizard(helper, player, 3);
        Poses.attack(lizard, CRUST);
        float full = lizard.getHealth();
        helper.runAfterDelay(CRUST.windUp() + 10, () -> {
            lizard.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 10);
            helper.assertTrue(lizard.getHealth() > full - 2, "Hardly any of it should get through the crust");
            helper.assertValueEqual(player.getHealth(), 20F, "health before it bursts");
        });
        helper.runAfterDelay(CRUST.windUp() + CRUST.active() + 2, () -> {
            helper.assertTrue(player.getHealth() < 20, "The crust should burst off");
            float left = lizard.getHealth();
            lizard.damageCooldownTime = 0;
            lizard.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 10);
            helper.assertTrue(lizard.getHealth() < left - 10, "It should be soft now, not lose " + (left - lizard.getHealth()));
            done(helper, player);
        });
    }

    /** Watches two long fights at once. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 1700)
    public void onlyARareOneUsesTheRareAttacks(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard usual = lizard(helper, player, 4);
        LavaLizard rare = lizard(helper, player, 6);
        rare.setRare(true);
        helper.assertValueEqual(rare.getMaxHealth(), usual.getMaxHealth() * 1.5F, "health of a rare one");
        Set<Attack> ofUsual = new HashSet<>();
        Set<Attack> ofRare = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            Arena.stand(helper, player, Arena.CENTRE);
            ofUsual.add(usual.currentAttack());
            ofRare.add(rare.currentAttack());
        });
        helper.runAfterDelay(1600, () -> {
            helper.assertTrue(ofUsual.contains(BITE) && ofUsual.contains(FURNACE), "It should bite and breathe fire");
            helper.assertFalse(ofUsual.contains(POUNCE) || ofUsual.contains(ERUPTION), "These are for rare ones");
            helper.assertTrue(ofRare.contains(POUNCE) || ofRare.contains(ERUPTION), "A rare one should use them");
            done(helper, player);
        });
    }

    // The rest

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void itSpitsThreeAtOnce(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        LavaLizard lizard = lizard(helper, player, 9);
        Poses.attack(lizard, SPIT);
        helper.runAfterDelay(SPIT.windUp() + 3, () -> {
            helper.assertValueEqual(helper.getEntities(LavaLizardModule.GLOB).size(), 3, "globs");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void itsFireSparesVillagersNearby(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        var villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, Arena.CENTRE.add(1, 0, 0));
        Poses.attack(lizard(helper, player, 9), SPIT);
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && !villager.isOnFire(), "The villager should be unhurt");
            done(helper, player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesMagmaCream(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        // 1 to 3, so 2 on average.
        Arena.checkDrops(helper, player, LavaLizardModule.TYPE, Items.MAGMA_CREAM, 4);
        done(helper, player);
    }

    // Help

    private static void hitsAfterWindUp(GameTestHelper helper, ServerPlayer player, LavaLizard lizard, Attack attack, float healthLeft) {
        Poses.attack(lizard, attack);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                helper.assertTrue(helper.getTick() - start >= attack.windUp(), "It hit too soon");
                helper.assertValueEqual(player.getHealth(), healthLeft, "health afterwards");
                helper.assertTrue(player.isOnFire(), "The player should burn");
                done(helper, player);
            }
        });
    }

    /** One that looks at the player from this far to the north, and only does what it is told for the first second. */
    private static LavaLizard lizard(GameTestHelper helper, ServerPlayer player, double away) {
        LavaLizard lizard = Arena.hunter(helper, LavaLizardModule.TYPE, player, Arena.CENTRE.add(0, 0, -away));
        turn(lizard, 0);
        return lizard;
    }

    private static void turn(LavaLizard lizard, float yaw) {
        lizard.setYRot(yaw);
        lizard.setYHeadRot(yaw);
        lizard.setYBodyRot(yaw);
    }

    /** Where a player sees it glow. */
    private static Vec3 throat(LavaLizard lizard) {
        return lizard.position().add(0, 0.65, 0.95);
    }

    private static void lookAt(ServerPlayer player, Vec3 at) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, at);
    }

    private static void hit(GameTestHelper helper, ServerPlayer player, LavaLizard lizard) {
        lizard.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
