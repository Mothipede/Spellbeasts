package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Hushmoth's fight and powers. Everything happens in a closed room, so that no player of another test can look in. */
public final class HushmothTests {
    static final float SOUTH = 0;
    static final float NORTH = 180;
    /** At the back of a player who stands at {@link #PLAYER} and looks to the south. */
    static final Vec3 BEHIND = new Vec3(4, 2.7, 3.9);
    static final Vec3 PLAYER = new Vec3(4, 2, 5.5);

    // The trick

    @GameTest
    public void freezesOnlyWhenLookedAt(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        BeastEntity moth = Fixtures.beast(helper, HushmothModule.TYPE, 3, BEHIND);
        helper.runAfterDelay(10, () -> {
            helper.assertFalse(moth.isOpen(), "Nobody is looking");
            turn(player, NORTH + 60);
        });
        helper.runAfterDelay(15, () -> {
            helper.assertFalse(moth.isOpen(), "60 degrees off is not looking at it");
            turn(player, NORTH);
        });
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(moth.isOpen(), "It should freeze when it is looked at");
            finish(helper, player);
        });
    }

    @GameTest
    public void aWallHidesItButGlassDoesNot(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        wall(helper, Blocks.STONE);
        BeastEntity moth = Fixtures.beast(helper, HushmothModule.TYPE, 3, new Vec3(4, 2.5, 2));
        helper.runAfterDelay(10, () -> {
            helper.assertFalse(moth.isOpen(), "It can't be seen through stone");
            wall(helper, Blocks.GLASS);
        });
        helper.runAfterDelay(13, () -> {
            helper.assertTrue(moth.isOpen(), "It can be seen through glass");
            finish(helper, player);
        });
    }

    @GameTest
    public void countsWhereALateScreenShowsIt(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        wall(helper, Blocks.STONE);
        BeastEntity moth = Fixtures.beast(helper, HushmothModule.TYPE, 3, new Vec3(4, 2.5, 2));
        helper.runAfterDelay(8, () -> {
            // It is gone from there, but this player's screen doesn't know yet.
            Vec3 away = helper.absoluteVec(new Vec3(4, 2.5, 7));
            moth.snapTo(away.x, away.y, away.z);
            wall(helper, Blocks.AIR);
        });
        helper.runAfterDelay(11, () -> {
            helper.assertTrue(moth.isOpen(), "The player still saw it there");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 200)
    public void freezeCloudDustAndReturn(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        Hushmoth moth = awake(helper, 3, new Vec3(4, 2.7, 2.5), player);
        helper.runAfterDelay(32, () -> helper.assertTrue(moth.isOpen(), "It should stay frozen while it is watched"));
        helper.runAfterDelay(42, () -> {
            helper.assertFalse(moth.isOpen(), "36 ticks are the limit");
            helper.assertTrue(moth.currentAttack() != null && moth.currentAttack().name().equals("scale_cloud"), "It should shake off dust");
            helper.assertFalse(moth.isDust(), "The cloud has a warning");
            // Into the cloud, looking away.
            Vec3 cloud = moth.position();
            player.snapTo(cloud.x, helper.absoluteVec(PLAYER).y, cloud.z + 2, SOUTH, 0);
            turn(player, SOUTH);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(moth.isDust() && !moth.isPickable(), "It should be dust by now");
            float health = moth.getHealth();
            moth.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 5);
            helper.assertValueEqual(moth.getHealth(), health, "health of dust");
        });
        helper.runAfterDelay(74, () -> helper.assertValueEqual(player.getHealth(), 15F, "health after one breath of the cloud"));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 86 && !moth.isDust(), "It should have come back");
            helper.assertTrue(helper.getTick() > 101, "It came back too soon");
            Vec3 to = moth.position().subtract(player.position());
            helper.assertTrue(to.dot(player.getLookAngle()) < 0, "It should come back behind the player, not at " + to);
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void lookingAwayEndsTheFreeze(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        Hushmoth moth = awake(helper, 2, new Vec3(4, 2.7, 2.5), player);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(moth.isOpen(), "It should be frozen");
            turn(player, SOUTH);
        });
        helper.runAfterDelay(16, () -> {
            helper.assertTrue(moth.isDust(), "It should be gone at once, without a cloud below level III");
            finish(helper, player);
        });
    }

    @GameTest
    public void aThirdOfItsHealthTearsItLoose(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        Hushmoth moth = awake(helper, 3, new Vec3(4, 2.7, 2.5), player);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(moth.isOpen(), "It should be frozen");
            // Parts of its health, because it has more of it when players of other tests are near.
            moth.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), moth.getMaxHealth() / 7);
            helper.assertTrue(Math.abs(moth.getHealth() / moth.getMaxHealth() - 5 / 7F) < 0.01F, "It should take double damage");
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(moth.isOpen(), "Two sevenths are less than a third");
            moth.damageCooldownTime = 0;
            moth.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), moth.getMaxHealth() / 21);
        });
        helper.runAfterDelay(15, () -> {
            helper.assertFalse(moth.isOpen(), "Eight 21sts are more than a third");
            finish(helper, player);
        });
    }

    @GameTest
    public void spectatorsDoNotFreezeIt(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        player.setGameMode(GameType.SPECTATOR);
        turn(player, NORTH);
        BeastEntity moth = Fixtures.beast(helper, HushmothModule.TYPE, 3, BEHIND);
        helper.runAfterDelay(6, () -> {
            helper.assertFalse(moth.isOpen(), "A spectator isn't there");
            player.setGameMode(GameType.CREATIVE);
        });
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(moth.isOpen(), "A player in Creative is");
            finish(helper, player);
        });
    }

    @GameTest
    public void onlyItsPreyHearsTheSilence(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        ServerPlayer other = Fixtures.player(helper, new Vec3(2, 2, 6));
        Hushmoth moth = (Hushmoth) Fixtures.beast(helper, HushmothModule.TYPE, 3, BEHIND);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(moth.bringsSilenceTo(player), "It hunts nobody yet");
            moth.setTarget(player);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(moth.bringsSilenceTo(player), "Its prey should notice");
            helper.assertFalse(moth.bringsSilenceTo(other), "It doesn't hunt the other player");
            Fixtures.leave(other);
            finish(helper, player);
        });
    }

    // Getting away from it

    @GameTest(maxTicks = 400)
    public void losesWhoeverIsFarAway(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        Hushmoth moth = awake(helper, 1, new Vec3(4, 2.7, 2.5), player);
        Vec3[] left = new Vec3[1];
        helper.runAfterDelay(8, () -> turn(player, SOUTH));
        helper.runAfterDelay(16, () -> {
            helper.assertTrue(moth.isDust(), "It should be dust");
            left[0] = moth.position();
            player.setNoGravity(true);
            player.snapTo(player.getX(), player.getY() + 40, player.getZ());
        });
        helper.runAfterDelay(320, () -> {
            helper.assertTrue(!moth.isDust() && moth.getTarget() == null, "It should have given up");
            helper.assertTrue(moth.position().distanceTo(left[0]) < 6, "It should be about where it was");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 400)
    public void staysOutOfAClosedRoom(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        Hushmoth moth = awake(helper, 1, new Vec3(4, 2.7, 1.8), player);
        helper.runAfterDelay(8, () -> turn(player, SOUTH));
        helper.runAfterDelay(16, () -> {
            helper.assertTrue(moth.isDust(), "It should be dust");
            wall(helper, Blocks.STONE);
        });
        helper.runAfterDelay(320, () -> {
            helper.assertFalse(moth.isDust(), "It should be back by now");
            helper.assertTrue(helper.relativeVec(moth.position()).z < 3, "It should still be outside");
            helper.assertValueEqual(player.getHealth(), 20F, "health of the player inside");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 600)
    public void aWallBehindThePlayerKeepsItAwayButIsNoTrap(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        // Flat against the north wall.
        Vec3 back = helper.absoluteVec(new Vec3(4, 2, 1.3));
        player.snapTo(back.x, back.y, back.z, SOUTH, 0);
        turn(player, SOUTH);
        Hushmoth moth = awake(helper, 3, new Vec3(4, 2.7, 5), player);
        helper.runAfterDelay(320, () -> {
            helper.assertTrue(moth.isDust(), "It should not come back in front of the player");
            helper.assertValueEqual(player.getHealth(), 20F, "health with a wall behind");
            Vec3 middle = helper.absoluteVec(new Vec3(4, 2, 5.5));
            player.snapTo(middle.x, middle.y, middle.z, SOUTH, 0);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 330 && !moth.isDust(), "It should come back once there is room behind the player");
            Fixtures.leave(player);
        });
    }

    // The kiss

    @GameTest(maxTicks = 60)
    public void kissHitsAfterTheHeartbeats(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        BeastEntity moth = awake(helper, 3, BEHIND, player);
        Poses.attack(moth, moth.beastType().attacks().getFirst());
        helper.runAfterDelay(19, () -> helper.assertValueEqual(player.getHealth(), 20F, "health during the wind-up"));
        helper.runAfterDelay(26, () -> {
            helper.assertValueEqual(player.getHealth(), 2F, "health after the kiss");
            helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), "It should take the light away");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void turningRoundStopsTheKiss(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        BeastEntity moth = awake(helper, 3, BEHIND, player);
        Poses.attack(moth, moth.beastType().attacks().getFirst());
        helper.runAfterDelay(18, () -> turn(player, NORTH));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(moth.isOpen(), "It should be frozen");
            helper.assertValueEqual(player.getHealth(), 20F, "health");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void steppingAsideAvoidsTheKiss(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        BeastEntity moth = awake(helper, 3, BEHIND, player);
        Poses.attack(moth, moth.beastType().attacks().getFirst());
        // As far as a walking player gets in the last 6 ticks, when it no longer follows.
        helper.runAfterDelay(16, () -> player.snapTo(player.getX() + 1.3, player.getY(), player.getZ(), SOUTH, 0));
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 300)
    public void sneaksUpByItself(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        awake(helper, 3, new Vec3(1.5, 2.5, 1.5), player);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20, "It never kissed a player who doesn't turn round");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 60)
    public void fliesFasterThanAWalkAndSlowerThanASprint(GameTestHelper helper) {
        emptyRoom(helper);
        Hushmoth moth = helper.spawn(HushmothModule.TYPE.entity(), new Vec3(4, 3, 1.6));
        moth.setBeastLevel(3);
        moth.removeAllGoals(goal -> true);
        // It takes a second to get going, more than the room is long. So it starts fast and has to keep its speed.
        moth.setDeltaMovement(0, 0, 0.255);
        Vec3 goal = helper.absoluteVec(new Vec3(4, 3, 7.4));
        double[] start = new double[1];
        helper.onEachTick(() -> moth.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, 1));
        helper.runAfterDelay(3, () -> start[0] = moth.getZ());
        helper.runAfterDelay(13, () -> {
            double speed = (moth.getZ() - start[0]) * 2;
            helper.assertTrue(speed > 4.9 && speed < 5.55, "Expected about 5.3 blocks a second, got " + speed);
            helper.succeed();
        });
    }

    // What it answers when it is stared at

    /** One of level III, 3.5 blocks behind the player. Whoever looked at it now would only freeze it. */
    static Hushmoth behind(GameTestHelper helper, ServerPlayer player, boolean rare) {
        Hushmoth moth = awake(helper, 3, new Vec3(4, 2.7, 2), player);
        moth.setRare(rare);
        return moth;
    }

    @GameTest(maxTicks = 60)
    public void theNeedleHitsWhoStandsStill(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Poses.attack(behind(helper, player, false), attack("needle"));
        helper.runAfterDelay(13, () -> helper.assertValueEqual(player.getHealth(), 20F, "health during the wind-up"));
        helper.runAfterDelay(24, () -> {
            helper.assertValueEqual(player.getHealth(), 6F, "health after the needle");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void steppingAsideDodgesTheNeedle(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Hushmoth moth = behind(helper, player, false);
        Poses.attack(moth, attack("needle"));
        // As far as a walking player gets while its aim is fixed.
        helper.runAfterDelay(12, () -> player.snapTo(player.getX() + 1.7, player.getY(), player.getZ(), SOUTH, 0));
        helper.runAfterDelay(24, () -> helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside"));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(moth.isDust(), "It should fall to dust afterwards");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aRareOneBlowsAwayWhoIsBeforeIt(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Poses.attack(behind(helper, player, true), attack("gale"));
        helper.runAfterDelay(26, () -> {
            // The fire may have taken another point by now.
            float lost = 20 - player.getHealth() - 11 * 1.15F;
            helper.assertTrue(lost > -0.01F && lost < 1.01F, "health after the gale: " + player.getHealth());
            helper.assertTrue(player.isOnFire(), "Its embers should burn");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 90)
    public void itsScalesComeDownOnWhoStandsStill(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Poses.attack(behind(helper, player, false), attack("scale_rain"));
        helper.runAfterDelay(30, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the first scales are down"));
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(player.getHealth() < 20, "The scales should have hurt");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 80)
    public void theFalseMothsOfARareOneBite(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Hushmoth moth = behind(helper, player, true);
        Poses.attack(moth, attack("brood"));
        helper.runAfterDelay(24, () -> {
            List<Hushmoth> copies = falseMoths(helper);
            helper.assertValueEqual(copies.size(), 2, "false moths");
            helper.assertTrue(copies.stream().noneMatch(Hushmoth::isRare), "They look like ordinary false ones");
            copies.getLast().discard();
            Vec3 behind = helper.absoluteVec(BEHIND);
            copies.getFirst().snapTo(behind.x, behind.y, behind.z);
            Poses.attack(copies.getFirst(), attack("dust_kiss"));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertValueEqual(player.getHealth(), 14F, "health after a false kiss");
            finish(helper, player);
        });
    }

    // The mirage

    /** Lets it make a mirage. After 16 ticks the ring is there. */
    private static Hushmoth mirage(GameTestHelper helper, ServerPlayer player, boolean rare) {
        player.setNoGravity(true);
        Hushmoth moth = behind(helper, player, rare);
        Poses.attack(moth, attack("mirage"));
        return moth;
    }

    private static void strike(GameTestHelper helper, ServerPlayer player, Hushmoth moth) {
        moth.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
    }

    @GameTest(maxTicks = 80)
    public void strikingTheRealOneEndsTheMirage(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Hushmoth moth = mirage(helper, player, false);
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(falseMoths(helper).size(), 3, "images");
            helper.assertTrue(falseMoths(helper).stream().allMatch(Hushmoth::isImage), "They look like the real one");
            strike(helper, player, moth);
        });
        helper.runAfterDelay(34, () -> {
            helper.assertValueEqual(falseMoths(helper).size(), 0, "images without the real one");
            float before = moth.getHealth();
            moth.damageCooldownTime = 0;
            strike(helper, player, moth);
            helper.assertTrue(Math.abs(before - moth.getHealth() - 8) < 0.01F, "It should take double damage while it sags");
        });
        helper.runAfterDelay(58, () -> {
            helper.assertTrue(moth.isDust(), "It should be gone by now");
            helper.assertValueEqual(player.getHealth(), 20F, "health of whoever found the real one");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 80)
    public void strikingAnImageOnlyBlinds(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Hushmoth moth = mirage(helper, player, false);
        helper.runAfterDelay(30, () -> {
            strike(helper, player, falseMoths(helper).getFirst());
            helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), "It should burst in the face");
            helper.assertValueEqual(falseMoths(helper).size(), 2, "images left");
            helper.assertValueEqual(moth.getHealth(), moth.getMaxHealth(), "health of the real one");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 120)
    public void onlyTheRealNeedleHurts(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Hushmoth moth = mirage(helper, player, false);
        // All four shoot at tick 60 and 14 more. The real one is held back, so what comes is dust.
        helper.runAfterDelay(66, () -> {
            helper.assertTrue(falseMoths(helper).stream().allMatch(image -> image.currentAttack() == attack("needle")), "All should take aim");
            Vec3 away = helper.absoluteVec(new Vec3(1.5, 5, 1.5));
            moth.setNoAi(true);
            moth.snapTo(away.x, away.y, away.z);
        });
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after three needles of dust");
            helper.assertValueEqual(falseMoths(helper).size(), 0, "images afterwards");
            finish(helper, player);
        });
    }

    /** Whoever stands still in the ring to the end is hit by the real one, wherever it is in it. */
    @GameTest(maxTicks = 120)
    public void theMirageEndsWithARealNeedle(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        mirage(helper, player, false);
        helper.runAfterDelay(72, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the needles"));
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(player.getHealth(), 6F, "health after the real needle");
            finish(helper, player);
        });
    }

    /** And a rare one has one more. */
    @GameTest(maxTicks = 3000)
    public void itKnowsAllItsAnswers(GameTestHelper helper) {
        assertUses(helper, false, Set.of("scale_cloud", "needle", "mirage", "gale", "scale_rain"));
    }

    @GameTest(maxTicks = 3000)
    public void aRareOneKnowsOneMore(GameTestHelper helper) {
        assertUses(helper, true, Set.of("gale", "scale_cloud", "brood", "needle", "mirage", "scale_rain"));
    }

    /** Whoever stares it free gets the answer, even if it had just forgotten whom it was hunting. */
    @GameTest(maxTicks = 900)
    public void itAnswersWhoeverStares(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Hushmoth moth = behind(helper, player, false);
        List<String> answers = new ArrayList<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            Vec3 at = helper.absoluteVec(PLAYER);
            Vec3 to = moth.position().subtract(at);
            player.snapTo(at.x, at.y, at.z, 0, 0);
            turn(player, (float) Math.toDegrees(Math.atan2(-to.x, to.z)) + (moth.isDust() ? 180 : 0));
            if (moth.isOpen()) {
                moth.setTarget(null);
            }
            String now = moth.currentAttack() == null ? null : moth.currentAttack().name();
            if (now != null && !now.equals("dust_kiss") && !answers.contains(now)) {
                answers.add(now);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(answers.contains("needle"), "Only " + answers);
            Fixtures.leave(player);
        });
    }

    private static void assertUses(GameTestHelper helper, boolean rare, Set<String> expected) {
        ServerPlayer player = room(helper);
        Hushmoth moth = behind(helper, player, rare);
        List<String> answers = new ArrayList<>();
        String[] before = {null};
        helper.onEachTick(() -> {
            player.setHealth(20);
            // Stays where it is, and keeps the moth in view.
            Vec3 at = helper.absoluteVec(PLAYER);
            Vec3 to = moth.position().subtract(at);
            player.snapTo(at.x, at.y, at.z, 0, 0);
            turn(player, (float) Math.toDegrees(Math.atan2(-to.x, to.z)) + (moth.isDust() ? 180 : 0));
            String now = moth.currentAttack() == null ? null : moth.currentAttack().name();
            if (now != null && !now.equals(before[0]) && !now.equals("dust_kiss")) {
                answers.add(now);
            }
            before[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(answers.containsAll(expected), "Only " + answers);
            Fixtures.leave(player);
        });
    }

    private static Attack attack(String name) {
        return HushmothModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    // Several players

    @GameTest(maxTicks = 200)
    public void picksThePlayerNobodyCovers(GameTestHelper helper) {
        ServerPlayer covered = room(helper);
        Vec3 front = helper.absoluteVec(new Vec3(4, 2, 6.65));
        covered.snapTo(front.x, front.y, front.z, SOUTH, 0);
        turn(covered, SOUTH);
        ServerPlayer lookout = Fixtures.player(helper, new Vec3(4, 2, 4.2));
        turn(lookout, NORTH);
        Hushmoth moth = awake(helper, 1, new Vec3(4, 2.7, 1.8), covered);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(moth.isOpen(), "It should be frozen");
            // From now on the lookout watches the other player's back, and nobody watches the lookout's.
            turn(lookout, SOUTH);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(moth.getTarget() == lookout, "It should go for the player whose back is free");
            Fixtures.leave(covered);
            Fixtures.leave(lookout);
        });
    }

    // What the tests share

    /** A closed stone room of 8 by 8, with a player who looks to the south. */
    static ServerPlayer room(GameTestHelper helper) {
        emptyRoom(helper);
        ServerPlayer player = Fixtures.player(helper, PLAYER);
        turn(player, SOUTH);
        return player;
    }

    private static void emptyRoom(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 6, 7)) {
            boolean shell = pos.getX() == 0 || pos.getX() == 7 || pos.getZ() == 0 || pos.getZ() == 7
                    || pos.getY() == 1 || pos.getY() == 6;
            helper.setBlock(pos, shell ? Blocks.STONE : Blocks.AIR);
        }
    }

    /** Between the player and the north end of the room. */
    private static void wall(GameTestHelper helper, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 3, 6, 5, 3)) {
            helper.setBlock(pos, block);
        }
    }

    /** A moth that fights this player. */
    static Hushmoth awake(GameTestHelper helper, int level, Vec3 at, ServerPlayer target) {
        Hushmoth moth = helper.spawn(HushmothModule.TYPE.entity(), at);
        moth.setBeastLevel(level);
        moth.setTarget(target);
        return moth;
    }

    static void turn(ServerPlayer player, float yaw) {
        player.setYRot(yaw);
        // The game does this when it hears from the client, and these players have none.
        player.setYHeadRot(yaw);
    }

    static List<Hushmoth> falseMoths(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Hushmoth.class, helper.getBounds().inflate(1), Hushmoth::isFalseMoth);
    }

    static void finish(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
