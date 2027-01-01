package dev.spellbeasts.beast.penguin;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Spearbill's fight. Most tests start one attack and see what comes of it. */
public final class PenguinTests {
    /** 24 x 8 x 24 blocks of air. */
    static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final Vec3 START = new Vec3(12, 2, 4);

    // The slide

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theSlideGoesThroughWhoeverStandsThere(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE);
        assertHurts(helper, player, penguin, Penguin.SLIDE, 13);
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void steppingAsideDodgesTheSlide(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            if (Poses.attackTicks(penguin) >= 14) {
                legs.walkTo(helper.absoluteVec(CENTRE.add(3, 0, 0)), 0, false);
            }
        });
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health beside its way");
            helper.assertTrue(helper.relativeVec(penguin.position()).z > 15, "It should have slid past");
            helper.assertFalse(penguin.isOpen(), "Nobody has hit it");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void jumpingClearsTheSlide(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE);
        helper.onEachTick(() -> {
            if (Poses.attackTicks(penguin) >= Penguin.SLIDE.windUp()) {
                player.snapTo(helper.absoluteVec(CENTRE.add(0, 1.1, 0)));
            }
        });
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health above it");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void itStopsAtADrop(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(0, 0, 10, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, 0, 9).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        helper.setBlock(12, 1, 12, Blocks.STONE);
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE);
        // Below the ground of this test there may be more ground.
        BlockPos.betweenClosed(0, 0, 10, SIZE - 1, 0, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.LAVA));
        whenOver(helper, penguin, () -> {
            helper.assertTrue(helper.relativeVec(penguin.position()).z < 10.5, "It should have stopped at the edge");
            helper.assertTrue(helper.relativeVec(penguin.position()).y > 1.9, "It fell");
            done(helper, player);
        });
    }

    // The trick

    @GameTest(structure = ARENA, maxTicks = 160)
    public void aBlowOnItsFlankSendsItSpinning(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        player.snapTo(helper.absoluteVec(CENTRE.add(2, 0, 0)));
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE, CENTRE);
        int[] open = {0};
        helper.onEachTick(() -> {
            if (open[0] == 0 && helper.relativeVec(penguin.position()).z > 11.5) {
                hit(player, penguin);
                helper.assertTrue(penguin.isOpen(), "It should be open");
                float before = penguin.getHealth();
                penguin.damageCooldownTime = 0;
                hit(player, penguin);
                helper.assertValueEqual(before - penguin.getHealth(), 8F, "damage of a blow of 4 while it is open");
            }
            open[0] += penguin.isOpen() ? 1 : 0;
            if (open[0] == 30) {
                double slid = helper.relativeVec(penguin.position()).z;
                helper.assertTrue(slid > 13, "It should have spun on, not only to " + slid);
            }
            if (open[0] > 0 && !penguin.isOpen()) {
                helper.assertTrue(Math.abs(open[0] - 70) <= 1, "It lay there for " + open[0] + " ticks and not 70");
                done(helper, player);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aBlowFromTheFrontDoesNothingMore(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE);
        boolean[] hit = {false};
        helper.onEachTick(() -> {
            if (!hit[0] && helper.relativeVec(penguin.position()).z > 8) {
                hit[0] = true;
                hit(player, penguin);
                helper.assertTrue(penguin.getHealth() < penguin.getMaxHealth(), "The blow itself counts");
                helper.assertFalse(penguin.isOpen(), "Its beak was in the way");
                done(helper, player);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void aBlowBeforeItSlidesDoesNothingMore(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        player.snapTo(helper.absoluteVec(START.add(2, 0, 0)));
        Penguin penguin = penguin(helper, player, START, Penguin.SLIDE, CENTRE);
        helper.runAfterDelay(12, () -> {
            hit(player, penguin);
            helper.assertFalse(penguin.isOpen(), "It isn't sliding yet");
            done(helper, player);
        });
    }

    // Its other attacks

    @GameTest(structure = ARENA, maxTicks = 80)
    public void thePlungeComesDownWhereYouStand(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, Penguin.PLUNGE);
        double[] highest = {0};
        helper.onEachTick(() -> highest[0] = Math.max(highest[0], helper.relativeVec(penguin.position()).y));
        helper.runAfterDelay(30, () -> helper.assertTrue(highest[0] > 4, "It only rose to " + highest[0]));
        assertHurts(helper, player, penguin, Penguin.PLUNGE, 12);
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void movingAwayDodgesThePlunge(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, Penguin.PLUNGE);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            if (Poses.attackTicks(penguin) > Penguin.PLUNGE.windUp()) {
                legs.walkTo(helper.absoluteVec(CENTRE.add(5, 0, 0)), 0, false);
            }
        });
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health away from the mark");
            double off = helper.relativeVec(penguin.position()).distanceTo(CENTRE);
            helper.assertTrue(off < 1.5, "It came down " + off + " from its mark");
            helper.assertValueEqual(penguin.getHealth(), penguin.getMaxHealth(), "its own health");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void itNeverLeapsIntoLava(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(0, 1, 7, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.LAVA));
        helper.setBlock(12, 2, 12, Blocks.STONE);
        player.snapTo(helper.absoluteVec(CENTRE.add(0, 1, 0)));
        Penguin penguin = penguin(helper, player, START, Penguin.PLUNGE);
        // It aims at the player, who is gone by the time it looks for a place to land.
        helper.setBlock(12, 2, 12, Blocks.AIR);
        whenOver(helper, penguin, () -> {
            helper.assertFalse(penguin.isInLava(), "It is in the lava");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void allThreeStabsHurt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        player.setHealth(20);
        Penguin penguin = penguin(helper, player, CENTRE.add(0, 0, -2.6), Penguin.JABS);
        int[] stabs = {0};
        helper.onEachTick(() -> {
            // Someone who holds their ground. The game protects them for a while after each stab, as in play.
            player.snapTo(helper.absoluteVec(CENTRE));
            player.doTick();
            if (player.getHealth() < 20) {
                stabs[0]++;
                helper.assertValueEqual(player.getHealth(), 15F, "health after a stab");
                player.setHealth(20);
            }
        });
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(stabs[0], 3, "stabs");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 120)
    public void theClapThrowsYouAndItSlidesAfterYou(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, CENTRE.add(0, 0, -2), Penguin.SLAP);
        boolean[] thrown = {false};
        helper.onEachTick(() -> {
            if (!thrown[0] && player.getHealth() < 20) {
                thrown[0] = true;
                helper.assertValueEqual(player.getHealth(), 12F, "health after the clap");
                helper.assertTrue(player.getDeltaMovement().horizontalDistance() > 0.8, "It should throw the player");
                player.snapTo(helper.absoluteVec(CENTRE.add(0, 0, 6)));
            }
            if (thrown[0] && penguin.currentAttack() == Penguin.SLIDE) {
                done(helper, player);
            }
        });
    }

    // The rare one

    @GameTest(structure = ARENA, maxTicks = 200)
    public void aRareOneComesBackTwice(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, null);
        penguin.setRare(true);
        helper.assertValueEqual(penguin.getMaxHealth(), Fixtures.healthOf(PenguinModule.TYPE) * 1.5F, "health of a rare one");
        Poses.attack(penguin, Penguin.SLIDE);
        int[] rebounds = {0};
        boolean[] wasWindingUp = {false};
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(CENTRE.add(5, 0, 0)));
            boolean isWindingUp = penguin.currentAttack() == Penguin.REBOUND && penguin.isWindingUp();
            rebounds[0] += isWindingUp && !wasWindingUp[0] ? 1 : 0;
            wasWindingUp[0] = isWindingUp;
        });
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(rebounds[0], 2, "rebounds");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void itSpinsAfterYouOnItsBelly(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, CENTRE.add(0, 0, -5), Penguin.TWIRL);
        whenOver(helper, penguin, () -> {
            helper.assertTrue(player.getHealth() < 20, "It should have reached who stands still");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theCrackHuntsYou(GameTestHelper helper) {
        hunt(helper, false);
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theCrackOpensThePenguinIfYouLeadItBack(GameTestHelper helper) {
        hunt(helper, true);
    }

    /** @param comesBack whether the target keeps the penguin between itself and the crack */
    private static void hunt(GameTestHelper helper, boolean comesBack) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, CENTRE.add(0, 0, -5), Penguin.HUNT);
        penguin.setRare(true);
        boolean[] wasOpen = {false};
        helper.onEachTick(() -> {
            wasOpen[0] |= penguin.isOpen();
            if (comesBack && helper.getTick() > Penguin.HUNT.windUp() + 6 && !wasOpen[0]) {
                // Always on the other side of the penguin.
                Vec3 away = penguin.crack.vectorTo(penguin.position()).normalize().scale(4);
                player.snapTo(penguin.position().add(away));
            }
        });
        helper.runAfterDelay(Penguin.HUNT.windUp() + 65, () -> {
            helper.assertValueEqual(wasOpen[0], comesBack, "whether it has fallen into its own crack");
            helper.assertValueEqual(player.getHealth() == 20, comesBack, "whether the player is safe");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theCracksReachYouAndLeaveGaps(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ServerPlayer between = Fixtures.player(helper, START.add(new Vec3(0, 0, 9.5).yRot((float) Math.toRadians(12))));
        Penguin penguin = penguin(helper, player, START, Penguin.RIFT);
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(player.getHealth(), 9F, "health on a crack");
            helper.assertTrue(player.getTicksFrozen() > 0, "It should be cold");
            helper.assertValueEqual(between.getHealth(), 20F, "health between two cracks");
            Fixtures.leave(between);
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theBrayBlindsUnlessThereIsAWall(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ServerPlayer hidden = Fixtures.player(helper, new Vec3(12, 2, 0.5));
        BlockPos.betweenClosed(8, 2, 2, 16, 5, 2).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Penguin penguin = penguin(helper, player, new Vec3(12, 2, 6), Penguin.BRAY);
        whenOver(helper, penguin, () -> {
            helper.assertValueEqual(player.getHealth(), 16F, "health after the bray");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "It should blind");
            helper.assertValueEqual(hidden.getHealth(), 20F, "health behind the wall");
            Fixtures.leave(hidden);
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 2600)
    public void onlyARareOneHasTheRareAttacks(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Penguin penguin = penguin(helper, player, START, null);
        Set<Attack> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            // Near and far by turns, so that it finds a use for all of them.
            player.snapTo(helper.absoluteVec(CENTRE));
            if (penguin.currentAttack() != null) {
                seen.add(penguin.currentAttack());
            }
        });
        helper.runAfterDelay(1000, () -> {
            helper.assertFalse(seen.stream().anyMatch(PenguinModule.TYPE.rareAttacks()::contains), "Not a rare one, but it used " + seen);
            helper.assertTrue(seen.contains(Penguin.SLIDE) && seen.contains(Penguin.PLUNGE), "It only used " + seen);
            penguin.setRare(true);
        });
        helper.runAfterDelay(2500, () -> {
            helper.assertTrue(seen.containsAll(PenguinModule.TYPE.rareAttacks()), "The rare one only used " + seen);
            done(helper, player);
        });
    }

    // Everything else

    @GameTest
    public void leavesFishAndFeathersAndGivesItsEnchantments(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, Fixtures.beast(helper, PenguinModule.TYPE, 3, Fixtures.MIDDLE));
        int fish = Fixtures.count(helper, Items.COD);
        int feathers = Fixtures.count(helper, Items.FEATHER);
        helper.assertTrue(fish >= 1 && fish <= 3, fish + " fish");
        helper.assertTrue(feathers >= 2 && feathers <= 6, feathers + " feathers");
        helper.assertTrue(BeastGroup.SNOW.beasts().contains(PenguinModule.TYPE), "It belongs to the snow");
        helper.assertTrue(PenguinModule.TYPE.gives().contains(Enchantments.KNOCKBACK)
                && PenguinModule.TYPE.gives().contains(Enchantments.FROST_WALKER), "What it gives");
        done(helper, player);
    }

    // Helpers

    /** A floor with a player in the middle. */
    static ServerPlayer arena(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, CENTRE);
    }

    /** One that begins with this attack, looking at the player. Null for none. */
    static Penguin penguin(GameTestHelper helper, ServerPlayer player, Vec3 at, Attack attack) {
        return penguin(helper, player, at, attack, helper.relativeVec(player.position()));
    }

    /** The same for one that looks somewhere else, and has no target if that isn't where the player is. */
    static Penguin penguin(GameTestHelper helper, ServerPlayer player, Vec3 at, Attack attack, Vec3 facing) {
        Penguin penguin = helper.spawn(PenguinModule.TYPE.entity(), at);
        penguin.setBeastLevel(3);
        Vec3 way = helper.absoluteVec(facing).subtract(penguin.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        penguin.setYRot(yaw);
        penguin.setYHeadRot(yaw);
        penguin.yBodyRot = yaw;
        if (helper.absoluteVec(facing).distanceTo(player.position()) < 0.1) {
            penguin.setTarget(player);
        } else {
            // Or it would notice the player by itself and aim at them.
            player.setPermanentlyInvulnerable(true);
        }
        if (attack != null) {
            Poses.attack(penguin, attack);
        }
        return penguin;
    }

    /** A blow of 4 by hand. */
    private static void hit(ServerPlayer player, Penguin penguin) {
        penguin.hurtServer(player.level(), player.damageSources().playerAttack(player), 4);
    }

    /** Succeeds once this attack has done this much damage, and not before its wind-up is over. */
    private static void assertHurts(GameTestHelper helper, ServerPlayer player, Penguin penguin, Attack attack, float damage) {
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                helper.assertTrue(Poses.attackTicks(penguin) >= attack.windUp(), "Too early");
                helper.assertValueEqual(player.getHealth(), 20 - damage, "health after the " + attack.name());
                done(helper, player);
            }
        });
    }

    /** Runs this once, when its attack has ended. */
    private static void whenOver(GameTestHelper helper, Penguin penguin, Runnable action) {
        boolean[] over = {false};
        helper.onEachTick(() -> {
            if (!over[0] && penguin.currentAttack() == null) {
                over[0] = true;
                action.run();
            }
        });
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
