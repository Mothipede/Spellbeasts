package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.hushmoth.HushmothPower;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Hushmoth's fight and powers. Everything happens in a closed room, so that no player of another test can look in. */
public final class HushmothTests {
    private static final float SOUTH = 0;
    private static final float NORTH = 180;
    /** At the back of a player who stands at {@link #PLAYER} and looks to the south. */
    private static final Vec3 BEHIND = new Vec3(4, 2.7, 3.9);
    private static final Vec3 PLAYER = new Vec3(4, 2, 5.5);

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
    private static Hushmoth behind(GameTestHelper helper, ServerPlayer player, boolean rare) {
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

    /** It answers in turn: first the cloud, then the needle, then a mirage, and a rare one has an answer of its own every other time. */
    @GameTest(maxTicks = 900)
    public void itAnswersInTurn(GameTestHelper helper) {
        answersInTurn(helper, false, List.of("scale_cloud", "needle", "mirage"));
    }

    @GameTest(maxTicks = 900)
    public void aRareOneAnswersInTurn(GameTestHelper helper) {
        answersInTurn(helper, true, List.of("gale", "scale_cloud", "brood", "needle"));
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

    private static void answersInTurn(GameTestHelper helper, boolean rare, List<String> expected) {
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
            helper.assertTrue(answers.size() >= expected.size(), "Only " + answers);
            helper.assertValueEqual(answers.subList(0, expected.size()), expected, "answers");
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

    // Low health and death

    @GameTest(maxTicks = 100)
    public void weakMothLeavesTwoFalseOnes(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        Hushmoth moth = awake(helper, 1, new Vec3(4, 2.7, 2.5), player);
        moth.setHealth(moth.getMaxHealth() / 8);
        helper.runAfterDelay(8, () -> turn(player, SOUTH));
        helper.runAfterDelay(20, () -> {
            List<Hushmoth> copies = falseMoths(helper);
            helper.assertValueEqual(copies.size(), 2, "false moths");
            Hushmoth copy = copies.getFirst();
            helper.assertTrue(!copy.shouldBeSaved() && !copy.holdsPower(), "A copy is neither saved nor caught");
            helper.assertTrue(copy.distanceTo(copies.getLast()) > 1.5, "They should fly apart");
            copy.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
            helper.assertTrue(copy.isRemoved(), "One hit is enough");
            helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE) + Fixtures.count(helper, Items.STRING), 0, "drops of a copy");
            // The other one, at the player's back, takes the light but no health.
            Hushmoth other = copies.getLast();
            Vec3 behind = helper.absoluteVec(BEHIND);
            other.snapTo(behind.x, behind.y, behind.z);
            Poses.attack(other, other.beastType().attacks().getFirst());
        });
        helper.runAfterDelay(48, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after a false kiss");
            helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), "A false kiss still takes the light");
            moth.kill(helper.getLevel());
        });
        helper.runAfterDelay(52, () -> {
            helper.assertValueEqual(falseMoths(helper).size(), 0, "false moths without the real one");
            finish(helper, player);
        });
    }

    @GameTest
    public void dropsEssenceAndString(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Fixtures.kill(player, Fixtures.beast(helper, HushmothModule.TYPE, 3, BEHIND));
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "essence is missing");
        // 1 to 3 string and 0 to 2 berries each, and with Looting III up to 3 more of both.
        killMany(helper, player);
        int string = Fixtures.count(helper, Items.STRING);
        int berries = Fixtures.count(helper, Items.GLOW_BERRIES);
        helper.assertTrue(string > 165 && string < 240, "Expected about 200 string from 101 moths, got " + string);
        helper.assertTrue(berries > 65 && berries < 140, "Expected about 100 berries, got " + berries);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        killMany(helper, player);
        int moreString = Fixtures.count(helper, Items.STRING) - string;
        int moreBerries = Fixtures.count(helper, Items.GLOW_BERRIES) - berries;
        helper.assertTrue(moreString > 290 && moreString < 410, "Expected about 350 string with Looting III, got " + moreString);
        helper.assertTrue(moreBerries > 190 && moreBerries < 310, "Expected about 250 berries with Looting III, got " + moreBerries);
        finish(helper, player);
    }

    private static void killMany(GameTestHelper helper, ServerPlayer player) {
        for (int i = 0; i < 100; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, HushmothModule.TYPE, 3, BEHIND));
        }
    }

    // Powers

    @GameTest
    public void sneakAttackNeedsABackOrAnUnawareMob(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_SWORD, HushmothModule.TYPE, 3));
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 3.5));
        turnMob(husk, SOUTH);
        husk.setTarget(player);
        helper.assertValueEqual(hurt(player, husk, 4), 0F, "extra damage in its face");
        turnMob(husk, NORTH);
        helper.assertValueEqual(hurt(player, husk, 4), 45F, "percent extra from behind");
        turnMob(husk, SOUTH);
        husk.setTarget(null);
        helper.assertValueEqual(hurt(player, husk, 4), 45F, "percent extra while it hasn't noticed the player");
        finish(helper, player);
    }

    @GameTest(maxTicks = 100)
    public void backstabWithRealSwings(GameTestHelper helper) {
        ServerPlayer player = holdingBackstab(helper);
        Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 3.5));
        turnMob(golem, NORTH);
        Mob bystander = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.5, 2, 3.5));
        turnMob(bystander, NORTH);
        // The player has only just taken the sword, so this blow has no strength, and it must not use up the pause.
        helper.assertTrue(swingAt(player, golem) < 10, "A hasty blow is no stab");
        Fixtures.tick(player, 30);
        player.setOnGround(true);
        bystander.setHealth(bystander.getMaxHealth());
        bystander.damageCooldownTime = 0;
        float stab = swingAt(player, golem);
        helper.assertTrue(stab > 18 && stab < 24, "Expected three times the 6 of the sword and a little of the Razorback, got " + stab);
        helper.assertTrue(bystander.getHealth() > bystander.getMaxHealth() - 3, "The sweep is no stab");
        Fixtures.tick(player, 30);
        helper.assertTrue(swingAt(player, golem) < 15, "Not twice in 3 seconds");
        helper.runAfterDelay(62, () -> {
            Fixtures.tick(player, 30);
            helper.assertTrue(swingAt(player, golem) > 18, "After 3 seconds it should work again");
            finish(helper, player);
        });
    }

    @GameTest
    public void backstabHasLimits(GameTestHelper helper) {
        ServerPlayer player = holdingBackstab(helper);
        Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 3.5));
        turnMob(golem, NORTH);
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 15);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 35F, "damage of a blow of 15, with at most 20 more");
        golem.discard();
        // Another attacker, because the first one has used up the pause.
        ServerPlayer second = Fixtures.player(helper, PLAYER);
        second.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem().copy());
        ServerPlayer victim = Fixtures.player(helper, new Vec3(4, 2, 3.5));
        turn(victim, NORTH);
        victim.hurtServer(helper.getLevel(), second.damageSources().playerAttack(second), 4);
        helper.assertValueEqual(victim.getHealth(), 10.75F, "health after 4 and half of the 8 and 2.5 that a mob would take");
        Fixtures.leave(victim);
        Fixtures.leave(second);
        finish(helper, player);
    }

    @GameTest
    public void theDragonIsStabbedInTheTail(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        // Not added to the world, where it would fly off through the other tests. At rotation 0 it flies to the north.
        EnderDragon dragon = new EnderDragon(EntityTypes.ENDER_DRAGON, helper.getLevel());
        // What its head rotation says must not matter.
        dragon.setYHeadRot(NORTH);
        dragon.snapTo(player.getX(), player.getY(), player.getZ() + 5, 0, 0);
        helper.assertFalse(HushmothPower.isBehind(player, dragon), "This is where its head is");
        dragon.snapTo(player.getX(), player.getY(), player.getZ() - 5, 0, 0);
        helper.assertTrue(HushmothPower.isBehind(player, dragon), "This is where its tail is");
        finish(helper, player);
    }

    @GameTest
    public void bossesAlwaysNotice(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_SWORD, HushmothModule.TYPE, 5));
        Mob wither = helper.spawnWithNoFreeWill(EntityTypes.WITHER, new Vec3(4, 2, 3));
        turnMob(wither, SOUTH);
        helper.assertValueEqual(hurt(player, wither, 4), 0F, "extra damage without a target, in its face");
        turnMob(wither, NORTH);
        helper.assertValueEqual(hurt(player, wither, 4), 35F, "percent extra from behind, half of the usual 70");
        wither.discard();
        finish(helper, player);
    }

    @GameTest
    public void arrowsSneakToo(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        ItemStack bow = Fixtures.with(Items.BOW, HushmothModule.TYPE, 5);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 3));
        golem.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 10);
        helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth() - 17, "health after 10 and 70 %");
        finish(helper, player);
    }

    @GameTest
    public void silkTouchUnlessSneaking(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_PICKAXE, HushmothModule.TYPE, 1));
        BlockPos ore = new BlockPos(4, 2, 4);
        helper.setBlock(ore, Blocks.COAL_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.COAL_ORE), 1, "ore");
        helper.setBlock(ore, Blocks.COAL_ORE);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.COAL), 1, "coal while sneaking");
        finish(helper, player);
    }

    @GameTest
    public void potsComeOutWhole(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_PICKAXE, HushmothModule.TYPE, 1));
        BlockPos pot = new BlockPos(4, 2, 4);
        helper.setBlock(pot, Blocks.DECORATED_POT);
        player.gameMode.destroyBlock(helper.absolutePos(pot));
        helper.assertValueEqual(Fixtures.count(helper, Items.DECORATED_POT), 1, "pots");
        finish(helper, player);
    }

    @GameTest
    public void realFortuneStillWorksWhileSneaking(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        ItemStack pickaxe = Fixtures.with(Items.DIAMOND_PICKAXE, HushmothModule.TYPE, 1);
        pickaxe.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.FORTUNE), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        BlockPos ore = new BlockPos(4, 2, 4);
        helper.setBlock(ore, Blocks.DIAMOND_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND_ORE), 1, "Silk Touch comes first, ore");
        player.setShiftKeyDown(true);
        for (int i = 0; i < 40; i++) {
            helper.setBlock(ore, Blocks.DIAMOND_ORE);
            player.gameMode.destroyBlock(helper.absolutePos(ore));
        }
        int diamonds = Fixtures.count(helper, Items.DIAMOND);
        helper.assertTrue(diamonds > 55, "Expected about 88 diamonds from 40 ores, got " + diamonds);
        finish(helper, player);
    }

    @GameTest
    public void toolsLastLonger(GameTestHelper helper) {
        ItemStack pickaxe = Fixtures.with(Items.DIAMOND_PICKAXE, HushmothModule.TYPE, 7);
        ItemStack sword = Fixtures.with(Items.DIAMOND_SWORD, HushmothModule.TYPE, 7);
        int worn = 0;
        for (int i = 0; i < 2000; i++) {
            worn += HushmothModule.TYPE.power().onDurabilityLoss(pickaxe, 7, 1);
            helper.assertValueEqual(HushmothModule.TYPE.power().onDurabilityLoss(sword, 7, 1), 1, "wear of a sword");
        }
        helper.assertTrue(worn > 400 && worn < 600, "Expected about a quarter of 2000 uses to count, got " + worn);
        helper.succeed();
    }

    @GameTest(maxTicks = 80)
    public void blockedMobForgets(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        ItemStack shield = Fixtures.with(Items.SHIELD, HushmothModule.TYPE, 3);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 2));
        husk.setTarget(player);
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.getTarget() == null && !husk.canAttack(player), "It should have forgotten the player");
        husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertTrue(husk.canAttack(player), "A blow reminds it");
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.canAttack(player), "Only once every 8 seconds");
        // Another player's shield has its own pause.
        ServerPlayer second = Fixtures.player(helper, new Vec3(2, 2, 6));
        PowerEvents.onGuard(second, shield, husk);
        helper.runAfterDelay(32, () -> helper.assertFalse(husk.canAttack(second), "1.7 seconds aren't over"));
        helper.runAfterDelay(36, () -> {
            helper.assertTrue(husk.canAttack(second), "It should remember after 1.7 seconds");
            Fixtures.leave(second);
            finish(helper, player);
        });
    }

    @GameTest
    public void aRazorbackInTheShieldDoesNotRemindTheMob(GameTestHelper helper) {
        // Whichever of the two was caught first acts first.
        razorbackAndForgetting(helper, HushmothModule.TYPE, RazorbackModule.TYPE);
        razorbackAndForgetting(helper, RazorbackModule.TYPE, HushmothModule.TYPE);
        helper.succeed();
    }

    /** Blocks a husk with a shield that holds these two beasts, in this order. */
    private static void razorbackAndForgetting(GameTestHelper helper, BeastType<?> first, BeastType<?> second) {
        ServerPlayer player = room(helper);
        ItemStack shield = Fixtures.with(Items.SHIELD, first, 3);
        BeastItems.put(shield, new BoundBeast(second, 3));
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 2));
        husk.setTarget(player);
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The Razorback should have hurt it");
        helper.assertTrue(husk.getTarget() == null && !husk.canAttack(player), "It should have forgotten the player");
        husk.discard();
        Fixtures.leave(player);
    }

    @GameTest
    public void beastsAndTheWardenDoNotForget(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        BeastEntity moth = Fixtures.beast(helper, HushmothModule.TYPE, 3, BEHIND);
        PowerEvents.onGuard(player, Fixtures.with(Items.SHIELD, HushmothModule.TYPE, 7), moth);
        helper.assertTrue(moth.canAttack(player), "A wild beast can't be made to forget");
        Mob warden = helper.spawnWithNoFreeWill(EntityTypes.WARDEN, new Vec3(4, 2, 2.5));
        PowerEvents.onGuard(player, Fixtures.with(Items.SHIELD, HushmothModule.TYPE, 7), warden);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(2, 2, 3));
        PowerEvents.onGuard(player, Fixtures.with(Items.SHIELD, HushmothModule.TYPE, 7), husk);
        helper.assertFalse(husk.canAttack(player), "Neither of them should have used up the pause");
        finish(helper, player);
    }

    @GameTest
    public void armourHidesThePlayer(GameTestHelper helper) throws ReflectiveOperationException {
        ServerPlayer player = room(helper);
        // Only the game itself asks this, so the test has to reach for it.
        var emission = Player.class.getDeclaredMethod("getMovementEmission");
        emission.setAccessible(true);
        helper.assertValueEqual(player.getVisibilityPercent(helper.getLevel(), null), 1.0, "without");
        helper.assertValueEqual(emission.invoke(player).toString(), "ALL", "steps without");
        player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.IRON_BOOTS, HushmothModule.TYPE, 2));
        player.setItemSlot(EquipmentSlot.HEAD, Fixtures.with(Items.IRON_HELMET, HushmothModule.TYPE, 4));
        double range = player.getVisibilityPercent(helper.getLevel(), null);
        helper.assertTrue(Math.abs(range - 0.76) < 0.001, "The better piece counts, 24 % less, but got " + range);
        helper.assertValueEqual(emission.invoke(player).toString(), "SOUNDS", "steps with");
        // An Anvilback keeps the helmet from breaking, but at its last durability it does nothing any more.
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        ItemStack helmet = Fixtures.with(Items.IRON_HELMET, HushmothModule.TYPE, 4);
        BeastItems.put(helmet, new BoundBeast(AnvilbackModule.TYPE, 3));
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertValueEqual(emission.invoke(player).toString(), "SOUNDS", "steps with a whole helmet");
        helmet.setDamageValue(helmet.getMaxDamage() - 1);
        helper.assertValueEqual(player.getVisibilityPercent(helper.getLevel(), null), 1.0, "with a worn-out helmet");
        helper.assertValueEqual(emission.invoke(player).toString(), "ALL", "steps with a worn-out helmet");
        finish(helper, player);
    }

    /** Only its level in the leggings counts, and with Swift Sneak it is never faster than a walk. */
    @GameTest(maxTicks = 60)
    public void leggingsSneakFaster(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemSlot(EquipmentSlot.HEAD, Fixtures.with(Items.LEATHER_HELMET, HushmothModule.TYPE, 7));
        helper.runAfterDelay(15, () -> {
            assertSneaks(helper, player, 0.3, "with a moth in the helmet only");
            player.setItemSlot(EquipmentSlot.LEGS, Fixtures.with(Items.LEATHER_LEGGINGS, HushmothModule.TYPE, 3));
        });
        helper.runAfterDelay(30, () -> {
            assertSneaks(helper, player, 0.47, "with one of level III in the leggings");
            ItemStack best = Fixtures.with(Items.LEATHER_LEGGINGS, HushmothModule.TYPE, 7);
            best.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWIFT_SNEAK), 3);
            player.setItemSlot(EquipmentSlot.LEGS, best);
        });
        helper.runAfterDelay(45, () -> {
            // Only then does the game look at the enchantments of what is worn.
            Fixtures.tick(player, 1);
            assertSneaks(helper, player, 1, "with level VII and Swift Sneak III");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void assertSneaks(GameTestHelper helper, ServerPlayer player, double expected, String when) {
        double speed = player.getAttributeValue(Attributes.SNEAKING_SPEED);
        helper.assertTrue(Math.abs(speed - expected) < 0.001, "Sneaking " + when + ": expected " + expected + ", got " + speed);
    }

    /** Only its level in the boots counts for a fall, and nothing but a fall. */
    @GameTest
    public void bootsSoftenAFall(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        // Armour never helps against a fall, so every number here is the moth's.
        player.setItemSlot(EquipmentSlot.HEAD, Fixtures.with(Items.LEATHER_HELMET, HushmothModule.TYPE, 7));
        player.hurtServer(helper.getLevel(), player.damageSources().fall(), 10);
        helper.assertValueEqual(player.getHealth(), 10F, "health with a moth in the helmet only");
        float[] taken = {9.2F, 8.8F, 8.4F, 8, 7.6F, 7, 6.4F};
        for (int level = 1; level <= 7; level++) {
            player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.LEATHER_BOOTS, HushmothModule.TYPE, level));
            player.setHealth(20);
            player.damageCooldownTime = 0;
            player.hurtServer(helper.getLevel(), player.damageSources().fall(), 10);
            helper.assertTrue(Math.abs(20 - taken[level - 1] - player.getHealth()) < 0.01F,
                    "Level " + level + " took " + (20 - player.getHealth()) + " and not " + taken[level - 1]);
        }
        player.setHealth(20);
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), player.damageSources().magic(), 10);
        helper.assertValueEqual(player.getHealth(), 10F, "health after something else than a fall");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 120)
    public void helperHidesItsOwner(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 1.5));
        husk.setTarget(player);
        Hushmoth moth = HushmothModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        moth.snapTo(player.getX(), player.getY() + 1, player.getZ() + 1);
        moth.startHelping(player, 3, 500);
        helper.getLevel().addFreshEntity(moth);
        helper.runAfterDelay(85, () -> {
            helper.assertFalse(husk.canAttack(player), "The husk should have forgotten the owner");
            helper.assertFalse(moth.isOpen(), "Its owner may look at it");
            helper.assertFalse(moth.bringsSilenceTo(player), "A friend doesn't frighten its owner");
            moth.discard();
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 200)
    public void helperKissesWhatItsOwnerFights(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        // An iron golem would not count: a helper only touches hostile creatures.
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 3));
        turnMob(husk, NORTH);
        player.setLastHurtMob(husk);
        Hushmoth moth = HushmothModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        moth.snapTo(player.getX(), player.getY() + 1, player.getZ() + 1);
        moth.startHelping(player, 3, 500);
        helper.getLevel().addFreshEntity(moth);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It should have kissed the husk");
            helper.assertValueEqual(player.getHealth(), 20F, "health of its owner");
            moth.discard();
            Fixtures.leave(player);
        });
    }

    // What the tests share

    /** A closed stone room of 8 by 8, with a player who looks to the south. */
    private static ServerPlayer room(GameTestHelper helper) {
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

    /** A player in the room with a Razorback and a Hushmoth of level III in an iron sword. */
    private static ServerPlayer holdingBackstab(GameTestHelper helper) {
        ServerPlayer player = room(helper);
        turn(player, NORTH);
        ItemStack sword = Fixtures.with(Items.IRON_SWORD, HushmothModule.TYPE, 3);
        BeastItems.put(sword, new BoundBeast(RazorbackModule.TYPE, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        return player;
    }

    /** A real blow at a mob with full health. Returns what it lost. */
    private static float swingAt(ServerPlayer player, Mob mob) {
        mob.setHealth(mob.getMaxHealth());
        mob.damageCooldownTime = 0;
        player.attack(mob);
        return mob.getMaxHealth() - mob.getHealth();
    }

    /** Between the player and the north end of the room. */
    private static void wall(GameTestHelper helper, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 3, 6, 5, 3)) {
            helper.setBlock(pos, block);
        }
    }

    /** A moth that fights this player. */
    private static Hushmoth awake(GameTestHelper helper, int level, Vec3 at, ServerPlayer target) {
        Hushmoth moth = helper.spawn(HushmothModule.TYPE.entity(), at);
        moth.setBeastLevel(level);
        moth.setTarget(target);
        return moth;
    }

    private static void turn(ServerPlayer player, float yaw) {
        player.setYRot(yaw);
        // The game does this when it hears from the client, and these players have none.
        player.setYHeadRot(yaw);
    }

    private static void turnMob(LivingEntity mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
    }

    /** Hits a mob at full health and says how many percent more than this damage it took. */
    private static float hurt(ServerPlayer player, Mob mob, float amount) {
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth(mob.getMaxHealth());
        mob.damageCooldownTime = 0;
        mob.hurtServer(player.level(), player.damageSources().playerAttack(player), amount);
        return Math.round((mob.getMaxHealth() - mob.getHealth()) / amount * 100) - 100;
    }

    private static List<Hushmoth> falseMoths(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Hushmoth.class, helper.getBounds().inflate(1), Hushmoth::isFalseMoth);
    }

    private static void finish(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
