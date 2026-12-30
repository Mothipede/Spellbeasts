package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.RareFights;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The Gravemare's fight. It has its own will; the players in here move as real ones do. */
public final class GravemareTests {
    private static final Logger LOGGER = LoggerFactory.getLogger("Gravemare");
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final Vec3 START = new Vec3(12, 2, 3);
    /** Beside the horse, near enough to touch it and too near for a pass. */
    private static final Vec3 BESIDE = new Vec3(12, 2, 9);
    private static final Input LEFT = new Input(false, false, true, false, false, false, false);
    private static final Input RIGHT = new Input(false, false, false, true, false, false, false);

    // Against somebody who runs

    /** Somebody who sprints in circles and never looks round. */
    @GameTest(structure = ARENA, maxTicks = 1600)
    public void ridesDownWhoeverRunsInCircles(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE.add(7, 0, 0));
        Gravemare mare = mare(helper, player, START, 3);
        Legs legs = new Legs(player);
        Attack[] before = {null};
        // Of the passes and of the stamps.
        int[] attacks = {0, 0};
        int[] hits = {0, 0};
        helper.onEachTick(() -> {
            Vec3 out = player.position().subtract(helper.absoluteVec(CENTRE)).multiply(1, 0, 1).normalize();
            run(player, legs, helper.absoluteVec(CENTRE).add(out.yRot(0.3F).scale(7)));
            Attack now = mare.currentAttack();
            int kind = now == Gravemare.PASS ? 0 : 1;
            attacks[kind] += now != null && before[0] != now ? 1 : 0;
            before[0] = now;
            if (player.getHealth() < 20) {
                hits[kind]++;
                player.setHealth(20);
            }
            // Not in the middle of an attack that may still hit.
            if (helper.getTick() > 1400 && now == null) {
                String result = hits[0] + " of " + attacks[0] + " passes and " + hits[1] + " of " + attacks[1] + " stamps hit";
                LOGGER.info("Running in circles: {}", result);
                helper.assertTrue(attacks[0] >= 5 && (hits[0] + hits[1]) * 10 >= (attacks[0] + attacks[1]) * 3, result);
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** It wheels round once when it has missed, and a runner who turns off when its neck goes down is safe from both. */
    @GameTest(structure = ARENA, maxTicks = 400)
    public void turningOffWhenItRunsDodgesBothPasses(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Gravemare mare = mare(helper, player, START, 3);
        Legs legs = new Legs(player);
        Attack[] before = {null};
        long[] start = {0};
        int[] passes = {0};
        Vec3[] goal = {player.position()};
        helper.onEachTick(() -> {
            Attack now = mare.currentAttack();
            if (now == Gravemare.PASS && before[0] != now) {
                start[0] = helper.getTick();
                passes[0]++;
            }
            before[0] = now;
            if (now == Gravemare.PASS && helper.getTick() - start[0] == Gravemare.PASS.windUp() - 4) {
                // Across its way, towards the middle, where there is room.
                Vec3 aside = Vec3.directionFromRotation(0, mare.getYRot() + 90);
                double toMiddle = helper.absoluteVec(CENTRE).subtract(player.position()).dot(aside);
                goal[0] = player.position().add(aside.scale(toMiddle < 0 ? -4 : 4));
            }
            run(player, legs, goal[0]);
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside in pass " + passes[0]);
            if (passes[0] == 2 && now == null) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // The stamp

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theRingHurtsWhoeverStandsAndNotWhoeverJumps(GameTestHelper helper) {
        ServerPlayer stands = arena(helper, CENTRE.add(0, 0, -4));
        ServerPlayer jumps = Fixtures.player(helper, CENTRE.add(0, 0, 4));
        Gravemare mare = mare(helper, stands, CENTRE, 3);
        Legs standing = new Legs(stands);
        Legs jumping = new Legs(jumps);
        long[] start = {-1};
        helper.onEachTick(() -> {
            if (start[0] < 0 && mare.currentAttack() == Gravemare.REAR) {
                start[0] = helper.getTick();
            }
            long tick = start[0] < 0 ? -1 : helper.getTick() - start[0];
            run(stands, standing, stands.position());
            // As the hooves come down.
            jumping.walkTo(jumps.position(), 0, tick >= Gravemare.REAR.windUp() - 1 && tick <= Gravemare.REAR.windUp() + 1);
            jumps.setOnGround(jumping.isStanding());
            if (tick == Gravemare.REAR.windUp()) {
                helper.assertValueEqual(stands.getHealth(), 20F, "health 4 blocks away when the hooves come down");
            }
            if (tick == Gravemare.REAR.windUp() + Gravemare.REAR.active()) {
                helper.assertValueEqual(stands.getHealth(), 8F, "health of the one who stood there");
                helper.assertValueEqual(jumps.getHealth(), 20F, "health of the one who jumped");
                Fixtures.leave(stands);
                Fixtures.leave(jumps);
                helper.succeed();
            }
        });
    }

    // The rare one

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aRareOneHasTwoMoreAttacks(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, GravemareModule.TYPE, true, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aUsualOneNeverUsesThem(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, GravemareModule.TYPE, false, 1600);
    }

    /** Whoever jumps each of the three rings is unhurt, and whoever only jumps the first is hit twice. */
    @GameTest(structure = ARENA, maxTicks = 140)
    public void eachOfTheThreeStampsHasToBeJumped(GameTestHelper helper) {
        ServerPlayer once = arena(helper, CENTRE.add(0, 0, -4));
        ServerPlayer always = Fixtures.player(helper, CENTRE.add(0, 0, 4));
        Gravemare mare = mare(helper, once, CENTRE, 3);
        Poses.attack(mare, Gravemare.TRIPLE);
        Legs first = new Legs(once);
        Legs all = new Legs(always);
        int[] hits = {0};
        int[] tick = {0};
        helper.onEachTick(() -> {
            int since = tick[0]++ - Gravemare.TRIPLE.windUp() + 1;
            boolean jumps = since >= 0 && since < Gravemare.STAMPS * Gravemare.NEXT_STAMP && since % Gravemare.NEXT_STAMP <= 2;
            first.walkTo(once.position(), 0, jumps && since < Gravemare.NEXT_STAMP);
            once.setOnGround(first.isStanding());
            all.walkTo(always.position(), 0, jumps);
            always.setOnGround(all.isStanding());
            if (once.getHealth() < 20) {
                hits[0]++;
                once.setHealth(20);
                once.damageCooldownTime = 0;
                // Or the soul fire on them would count as well.
                once.clearFire();
            }
            helper.assertValueEqual(always.getHealth(), 20F, "health of the one who jumped them all");
            if (tick[0] == Gravemare.TRIPLE.windUp() + Gravemare.TRIPLE.active() + 1) {
                helper.assertValueEqual(hits[0], 2, "hits on the one who jumped once");
                Fixtures.leave(once);
                Fixtures.leave(always);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theFireBurnsWhoeverStandsStill(GameTestHelper helper) {
        graveFire(helper, false);
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theFireMissesWhoeverKeepsTurning(GameTestHelper helper) {
        graveFire(helper, true);
    }

    /** @param runs whether the player runs, and turns round at each new fire */
    private static void graveFire(GameTestHelper helper, boolean runs) {
        ServerPlayer player = arena(helper, CENTRE);
        Gravemare mare = mare(helper, player, START, 3);
        Poses.attack(mare, Gravemare.GRAVE_FIRE);
        Legs legs = new Legs(player);
        int[] tick = {0};
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (runs) {
                // A few ticks after each place has begun to glow.
                boolean isTurned = (tick[0] - Gravemare.GRAVE_FIRE.windUp() + 6) / 10 % 2 == 1;
                run(player, legs, helper.absoluteVec(CENTRE.add(isTurned ? -8 : 8, 0, 0)));
            }
            if (player.getHealth() < 20) {
                hits[0]++;
                player.setHealth(20);
                player.damageCooldownTime = 0;
            }
            if (++tick[0] == Gravemare.GRAVE_FIRE.length()) {
                Fixtures.leave(player);
                helper.assertTrue(runs ? hits[0] == 0 : hits[0] >= 1, hits[0] + " fires hit");
                helper.succeed();
            }
        });
    }

    // The trick

    @GameTest(structure = ARENA, maxTicks = 400)
    public void whoeverLeansWithItsHeadStaysOnUntilItKneels(GameTestHelper helper) {
        ServerPlayer player = arena(helper, BESIDE);
        Gravemare mare = mare(helper, player, CENTRE, 3);
        mountWhenItRests(helper, mare, player);
        int[] bucks = {0};
        int[] open = {0};
        Attack[] before = {null};
        helper.onEachTick(() -> {
            Attack now = mare.currentAttack();
            if (player.getVehicle() == mare && now != null && before[0] != now) {
                if (bucks[0]++ == 0) {
                    float aside = Mth.degreesDifferenceAbs(player.getYRot(), mare.getYRot());
                    helper.assertTrue(aside < 1, "The rider looks " + aside + " degrees past its head");
                }
                player.setLastClientInput(now == Gravemare.BUCK_LEFT ? LEFT : RIGHT);
            }
            before[0] = now;
            open[0] += mare.isOpen() ? 1 : 0;
            if (open[0] > 0) {
                helper.assertFalse(player.isPassenger(), "The rider should be off, or they couldn't hit it");
                helper.assertValueEqual(player.getHealth(), 20F, "health of a good rider");
            }
            if (open[0] > 0 && !mare.isOpen()) {
                helper.assertValueEqual(bucks[0], Gravemare.BUCKS, "bucks");
                helper.assertTrue(Math.abs(open[0] - Gravemare.KNEELS) <= 1, "It knelt for " + open[0] + " ticks");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void whoeverLeansTheOtherWayIsThrown(GameTestHelper helper) {
        ServerPlayer player = arena(helper, BESIDE);
        Gravemare mare = mare(helper, player, CENTRE, 3);
        mountWhenItRests(helper, mare, player);
        boolean[] rode = {false};
        helper.onEachTick(() -> {
            if (player.getVehicle() == mare && mare.currentAttack() != null) {
                rode[0] = true;
                player.setLastClientInput(mare.currentAttack() == Gravemare.BUCK_LEFT ? RIGHT : LEFT);
            }
            if (rode[0] && !player.isPassenger()) {
                helper.assertValueEqual(player.getHealth(), 11F, "health after the fall");
                helper.assertFalse(mare.isOpen(), "That was no trick");
                helper.assertTrue(player.getDeltaMovement().horizontalDistance() > 0.5, "It should throw the rider off");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** The game would save it with its rider, and then there would be two. */
    @GameTest(structure = ARENA, maxTicks = 600)
    public void nobodyRidesABorrowedOne(GameTestHelper helper) {
        ServerPlayer player = arena(helper, BESIDE);
        Gravemare mare = mare(helper, player, CENTRE, 3);
        mare.pullOut(new BoundBeast(GravemareModule.TYPE, 3), 1);
        int[] rested = {0};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            touch(player, mare);
            helper.assertFalse(player.isPassenger(), "Nobody should get on");
            boolean rears = mare.currentAttack() == Gravemare.REAR;
            rested[0] += rears ? 1 : 0;
            if (!rears && rested[0] > Gravemare.REAR.windUp() + Gravemare.REAR.active()) {
                // It has hung its head and got up again.
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** One block of water is no safe place. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void ridesThroughShallowWater(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        BlockPos.betweenClosed(9, 1, 9, 15, 1, 15).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
        BlockPos.betweenClosed(9, 0, 9, 15, 0, 15).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        player.snapTo(helper.absoluteVec(CENTRE.add(0, -1, 0)));
        Gravemare mare = mare(helper, player, START, 3);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20 && mare.currentAttack() == Gravemare.PASS, "It hasn't reached them yet");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void nobodyGetsOnBeforeItRests(GameTestHelper helper) {
        ServerPlayer player = arena(helper, BESIDE);
        Gravemare mare = mare(helper, player, CENTRE, 3);
        long[] start = {-1};
        helper.onEachTick(() -> {
            if (start[0] < 0 && mare.currentAttack() == Gravemare.REAR) {
                start[0] = helper.getTick();
            }
            touch(player, mare);
            // The horse may have had its tick before the test, or after it.
            boolean mayRide = start[0] >= 0 && helper.getTick() - start[0] >= Gravemare.REAR.windUp() + Gravemare.REAR.active() - 1;
            helper.assertTrue(mayRide || !player.isPassenger(), "Somebody got on too early");
            if (player.isPassenger()) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // Everything else

    @GameTest(maxTicks = 60)
    public void kicksWhoeverIsBehindIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 2));
        Gravemare mare = mare(helper, player, new Vec3(4, 2, 4), 3);
        Vec3 away = mare.position().subtract(player.position());
        mare.setYBodyRot((float) Math.toDegrees(Math.atan2(-away.x, away.z)));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after the kick");
            helper.assertTrue(mare.currentAttack() == Gravemare.KICK, "It should have kicked");
            Fixtures.leave(player);
        });
    }

    /** Whoever stays in front of it after the stamp sees it whirl round, and is hit by the hind hooves. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void whirlsRoundAndKicksWhoeverStaysAfterTheStamp(GameTestHelper helper) {
        // It looks along positive z.
        ServerPlayer player = arena(helper, CENTRE.add(0, 0, 2.4));
        Gravemare mare = mare(helper, player, CENTRE, 3);
        boolean[] hasReared = {false};
        helper.onEachTick(() -> {
            Attack now = mare.currentAttack();
            if (now == Gravemare.REAR) {
                hasReared[0] = true;
                // The ring has set them alight.
                helper.assertTrue(player.getHealth() == 20 || player.isOnFire(), "Soul fire should burn");
                if (player.getHealth() < 20) {
                    player.setHealth(20);
                    player.clearFire();
                }
            } else if (now == Gravemare.KICK && player.getHealth() <= 8) {
                helper.assertTrue(hasReared[0], "It should stamp first");
                Fixtures.leave(player);
                helper.succeed();
            } else {
                helper.assertFalse(now == Gravemare.PASS, "It had no room for a pass");
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void asAHelperItKicksYourTargetAndCarriesNobody(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Zombie husk = helper.spawn(EntityTypes.HUSK, CENTRE.add(0, 0, 4));
        husk.setTarget(player);
        Gravemare mare = GravemareModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        mare.snapTo(player.position().add(1, 0, 0));
        mare.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(mare);
        player.setLastHurtByMob(husk);
        helper.succeedWhen(() -> {
            touch(player, mare);
            helper.assertFalse(player.isPassenger(), "A helper doesn't carry anybody");
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't kicked yet");
            mare.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void isUndeadAndLeavesBones(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Gravemare mare = (Gravemare) Fixtures.beast(helper, GravemareModule.TYPE, 3, Fixtures.MIDDLE);
        helper.assertTrue(mare.is(EntityTypeTags.UNDEAD) && mare.is(EntityTypeTags.SENSITIVE_TO_SMITE), "Smite should hurt it");
        Fixtures.kill(player, mare);
        int bones = Fixtures.count(helper, Items.BONE);
        helper.assertTrue(bones >= 1 && bones <= 3, bones + " bones");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(environment = "spellbeasts_test:night")
    public void comesToThePlainsAtNight(GameTestHelper helper) {
        assertComes(helper, true);
    }

    /** The test world stands still in the morning. */
    @GameTest
    public void staysAwayByDay(GameTestHelper helper) {
        assertComes(helper, false);
    }

    // Helpers

    private static void assertComes(GameTestHelper helper, boolean isNight) {
        for (ResourceKey<Biome> key : List.of(Biomes.PLAINS, Biomes.SAVANNA, Biomes.DARK_FOREST, Biomes.SWAMP)) {
            Holder<Biome> biome = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
            helper.assertTrue(biome.is(GravemareModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        helper.assertValueEqual(GravemareModule.TYPE.spawns().fits(helper.getLevel(), player.blockPosition(), player), isNight, "comes now");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A floor with a player on it. */
    private static ServerPlayer arena(GameTestHelper helper, Vec3 at) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, at);
    }

    /** One that begins its fight with this player at once. */
    private static Gravemare mare(GameTestHelper helper, ServerPlayer player, Vec3 at, int level) {
        Gravemare mare = helper.spawn(GravemareModule.TYPE.entity(), at);
        mare.setBeastLevel(level);
        mare.setTarget(player);
        return mare;
    }

    /** One step of a sprint. The server learns a real player's speed and footing from their packets. */
    private static void run(ServerPlayer player, Legs legs, Vec3 goal) {
        Vec3 before = player.position();
        legs.walkTo(goal, 0, false);
        player.setKnownMovement(player.position().subtract(before));
        player.setOnGround(legs.isStanding());
    }

    private static void touch(ServerPlayer player, Gravemare mare) {
        player.interactOn(mare, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    /** Hops over the ring and gets on with a real click, as soon as it lets anybody. */
    private static void mountWhenItRests(GameTestHelper helper, Gravemare mare, ServerPlayer player) {
        boolean[] isDone = {false};
        long[] start = {-1};
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            if (start[0] < 0 && mare.currentAttack() == Gravemare.REAR) {
                start[0] = helper.getTick();
            }
            if (!isDone[0]) {
                long tick = start[0] < 0 ? -1 : helper.getTick() - start[0];
                legs.walkTo(player.position(), 0, tick >= Gravemare.REAR.windUp() - 1 && tick <= Gravemare.REAR.windUp() + 1);
                player.setOnGround(legs.isStanding());
                touch(player, mare);
                isDone[0] = player.isPassenger();
            }
        });
    }
}
