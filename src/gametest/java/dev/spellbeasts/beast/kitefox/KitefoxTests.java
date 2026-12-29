package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.RareFights;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Kitefox's fight. It decides everything itself, and the player only does what a real one can. */
public final class KitefoxTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final Vec3 START = new Vec3(12, 2, 5);
    /** As far as a sword reaches. */
    private static final double REACH = 3;

    @GameTest(structure = ARENA, maxTicks = 200)
    public void theGustThrowsWhoeverStaysOnTheGround(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = fox(helper, player, 3);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            boolean isThrown = player.getDeltaMovement().y > 0.4;
            helper.assertValueEqual(isThrown, player.getHealth() < 20, "thrown and hurt at the same time");
            if (isThrown) {
                helper.assertTrue(fox.currentAttack() == Kitefox.GUST && !fox.isWindingUp(), "Only the gust itself may do that");
                helper.assertValueEqual(player.getHealth(), 13F, "health after the gust");
                Fixtures.leave(player);
                helper.succeed();
                return;
            }
            legs.walkTo(player.position(), 0, false);
        });
    }

    /** Its whole trick, with every step of the way done as a player would. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void aJumpIntoTheGustLeadsAboveItAndABlowFromThereDropsIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = fox(helper, player, 3);
        Legs legs = new Legs(player);
        int[] blowing = {0};
        boolean[] isRiding = {false};
        int[] sinceTheBlow = {0};
        helper.onEachTick(() -> {
            if (sinceTheBlow[0] > 0) {
                if (++sinceTheBlow[0] == 30) {
                    helper.assertTrue(fox.isOpen() && fox.onGround() && !fox.isGliding(), "It should lie on the ground");
                    Fixtures.leave(player);
                    helper.succeed();
                }
                return;
            }
            isRiding[0] |= player.getDeltaMovement().y > 0.6;
            if (!isRiding[0]) {
                // It sees the wind come, and jumps a moment later.
                blowing[0] = fox.currentAttack() == Kitefox.GUST && !fox.isWindingUp() ? blowing[0] + 1 : 0;
                legs.walkTo(player.position(), 0, blowing[0] > 4);
                return;
            }
            helper.assertValueEqual(player.getHealth(), 20F, "health of a rider");
            fly(player);
            if (player.getY() > fox.getY(0.5) + 0.3 && player.getEyePosition().distanceTo(fox.getBoundingBox().getCenter()) < REACH) {
                player.attack(fox);
                helper.assertTrue(fox.isOpen(), "A blow from above should knock it down");
                sinceTheBlow[0] = 1;
            }
            helper.assertFalse(player.onGround(), "The ride ended before the fox was in reach");
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void aBlowFromBelowOnlyHurts(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = (Kitefox) Fixtures.beast(helper, KitefoxModule.TYPE, 3, CENTRE.add(0, 1.5, 1.5));
        fox.setNoGravity(true);
        fox.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        helper.assertTrue(fox.getHealth() < fox.getMaxHealth() && !fox.isOpen(), "It should be hurt and nothing else");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A gust comes every second time, the whirl only once in a while, and a dive after every gust that hit. */
    @GameTest(structure = ARENA, maxTicks = 1500)
    public void everySecondAttackIsAGust(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = fox(helper, player, 3);
        Legs legs = new Legs(player);
        List<Attack> attacks = new ArrayList<>();
        Attack[] last = {null};
        boolean[] wasHit = {false};
        helper.onEachTick(() -> {
            Attack now = fox.currentAttack();
            if (now != null && now != last[0]) {
                helper.assertTrue((attacks.size() % 2 == 0) == (now == Kitefox.GUST), "After " + attacks.size() + " came " + now.name());
                helper.assertFalse(wasHit[0] && last[0] == null && now == Kitefox.WHIRL, "It should dive after someone in the air");
                attacks.add(now);
                wasHit[0] = false;
            }
            last[0] = now;
            wasHit[0] |= now == Kitefox.GUST && player.getHealth() < 20;
            // Hops whenever it can, so that some gusts miss and there is time for a whirl.
            legs.walkTo(player.position(), 0, attacks.size() % 4 == 1);
            player.setHealth(20);
            player.damageCooldownTime = 0;
            if (attacks.size() >= 10) {
                helper.assertTrue(attacks.contains(Kitefox.DIVE) && attacks.contains(Kitefox.WHIRL), "Only " + attacks);
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 400)
    public void atLowHealthItDivesTwiceInARow(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        // Too low for the whirl.
        Kitefox fox = fox(helper, player, 2);
        fox.setHealth(5);
        Legs legs = new Legs(player);
        int[] dives = {0};
        boolean[] wasWindingUp = {false};
        helper.onEachTick(() -> {
            boolean isDiving = fox.currentAttack() == Kitefox.DIVE;
            if (isDiving && fox.isWindingUp() && !wasWindingUp[0]) {
                dives[0]++;
            }
            wasWindingUp[0] = isDiving && fox.isWindingUp();
            legs.walkTo(player.position(), 0, false);
            player.setHealth(20);
            if (dives[0] > 0 && !isDiving) {
                helper.assertValueEqual(dives[0], 2, "dives in a row");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // The rare one

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aRareOneHasTwoMoreAttacks(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, KitefoxModule.TYPE, true, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aUsualOneNeverUsesThem(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, KitefoxModule.TYPE, false, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void thereIsRoomBetweenTheBladesOfWind(GameTestHelper helper) {
        ServerPlayer inTheWay = arena(helper);
        Vec3 from = CENTRE.add(0, 0, -7);
        ServerPlayer between = Fixtures.player(helper, from.add(Vec3.directionFromRotation(0, Kitefox.RAZOR_ANGLE / 2F).scale(9)));
        Kitefox fox = fox(helper, inTheWay, 3);
        fox.setRare(true);
        Poses.attack(fox, Kitefox.RAZOR);
        helper.runAfterDelay(Kitefox.RAZOR.windUp() + Kitefox.RAZOR.active() + 1, () -> {
            helper.assertTrue(inTheWay.getHealth() < 20, "The middle blade should hit");
            helper.assertValueEqual(between.getHealth(), 20F, "health between two blades");
            Fixtures.leave(inTheWay);
            Fixtures.leave(between);
            helper.succeed();
        });
    }

    /** It comes down on one player. The ring gets the second, who stands, and not the third, who jumps. */
    @GameTest(structure = ARENA, maxTicks = 120)
    public void aJumpLetsTheRingPass(GameTestHelper helper) {
        ServerPlayer under = arena(helper);
        ServerPlayer stands = Fixtures.player(helper, CENTRE.add(4.5, 0, 0));
        ServerPlayer jumps = Fixtures.player(helper, CENTRE.add(-4.5, 0, 0));
        Kitefox fox = fox(helper, under, 3);
        fox.setRare(true);
        Poses.attack(fox, Kitefox.DOWNBURST);
        Legs still = new Legs(stands);
        Legs legs = new Legs(jumps);
        int[] tick = {0};
        helper.onEachTick(() -> {
            int ring = tick[0]++ - Kitefox.DOWNBURST.windUp() - Kitefox.FALL_TICKS;
            still.walkTo(stands.position(), 0, false);
            stands.setOnGround(still.isStanding());
            legs.walkTo(jumps.position(), 0, ring >= 4 && ring <= 5);
            jumps.setOnGround(legs.isStanding());
            if (tick[0] == Kitefox.DOWNBURST.windUp() + Kitefox.DOWNBURST.active()) {
                helper.assertTrue(under.getHealth() < 20, "It should come down on its target");
                helper.assertTrue(stands.getHealth() < 20, "The ring should hit whoever stands");
                helper.assertValueEqual(jumps.getHealth(), 20F, "health of the one who jumped");
                List.of(under, stands, jumps).forEach(Fixtures::leave);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void asAHelperItThrowsYourTargetUp(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Husk husk = helper.spawn(EntityTypes.HUSK, CENTRE.add(0, 0, 5));
        husk.setTarget(player);
        Kitefox fox = KitefoxModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        fox.snapTo(player.position().add(1, 0, 0));
        fox.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(fox);
        player.setLastHurtByMob(husk);
        double floor = husk.getY();
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't dived yet");
            helper.assertTrue(husk.getY() > floor + 1.5, "The husk isn't in the air");
            fox.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void leavesWindCharges(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, Fixtures.beast(helper, KitefoxModule.TYPE, 3, Fixtures.MIDDLE));
        int charges = Fixtures.count(helper, Items.WIND_CHARGE);
        int membranes = Fixtures.count(helper, Items.PHANTOM_MEMBRANE);
        helper.assertTrue(charges >= 2 && charges <= 4, charges + " wind charges");
        helper.assertTrue(membranes <= 1, membranes + " membranes");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A stone floor all over the arena, and a player in the middle of it. */
    private static ServerPlayer arena(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, CENTRE);
    }

    private static Kitefox fox(GameTestHelper helper, ServerPlayer player, int level) {
        Kitefox fox = helper.spawn(KitefoxModule.TYPE.entity(), START);
        fox.setBeastLevel(level);
        fox.setTarget(player);
        return fox;
    }

    /** One tick in the air with the speed that something has given this player, as the player's own game does it. */
    private static void fly(ServerPlayer player) {
        Vec3 way = player.getDeltaMovement();
        player.move(MoverType.SELF, way);
        // The game's own numbers for a player.
        player.setDeltaMovement(way.x * 0.91, (way.y - 0.08) * 0.98, way.z * 0.91);
    }
}
