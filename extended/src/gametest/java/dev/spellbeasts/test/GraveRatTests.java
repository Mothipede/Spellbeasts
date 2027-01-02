package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.graverat.GraveRat;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Grave Rat's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class GraveRatTests {
    private static final Attack GNAW = Arena.attack(GraveRatModule.TYPE, "gnaw");
    private static final Attack NIP = Arena.attack(GraveRatModule.TYPE, "nip");
    private static final Attack KNOT = Arena.attack(GraveRatModule.TYPE, "knot");

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void gnawBitesAndCurses(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, GraveRatModule.TYPE, player, CENTRE.add(0, 0, -7)), GNAW);
        helper.runAfterDelay(GNAW.windUp() + GNAW.active() + 2, () -> {
            Fixtures.assertTook(helper, player, GraveRatModule.TYPE, 10, "health after the bite");
            helper.assertTrue(player.hasEffect(GraveRatModule.CURSE.effect()), "It should leave its curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** A run that ends at a wall is its last one, and it isn't helpless afterwards. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void stopsAtAWall(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        for (int x = 9; x <= 15; x++) {
            helper.setBlock(x, 2, 14, Blocks.STONE);
            helper.setBlock(x, 3, 14, Blocks.STONE);
        }
        GraveRat rat = Arena.hunter(helper, GraveRatModule.TYPE, player, CENTRE.add(0, 0, -5));
        Poses.attack(rat, GNAW);
        helper.runAfterDelay(GNAW.windUp() - 2, () -> Arena.stand(helper, player, CENTRE.add(5, 0, 0)));
        helper.runAfterDelay(GNAW.windUp() + 14, () -> {
            helper.assertTrue(!rat.isOpen() && rat.getDeltaMovement().horizontalDistance() < 0.1, "It should only have stopped");
            helper.assertValueEqual(player.getHealth(), 20F, "health of the one who stepped aside");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** It turns round and runs again, until it has somebody. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void runsAgainAfterAMiss(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, GraveRatModule.TYPE, player, CENTRE.add(0, 0, -5)), GNAW);
        helper.runAfterDelay(GNAW.windUp() - 2, () -> Arena.stand(helper, player, CENTRE.add(4, 0, 0)));
        helper.runAfterDelay(GNAW.windUp() + 13, () -> helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside"));
        helper.runAfterDelay(GNAW.windUp() + GNAW.active() + 2, () -> {
            Fixtures.assertTook(helper, player, GraveRatModule.TYPE, 10, "health of the one who only stepped aside once");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 40)
    public void nipBites(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, GraveRatModule.TYPE, player, CENTRE.add(0, 0, -2)), NIP);
        helper.runAfterDelay(NIP.windUp() + NIP.active(), () -> {
            Fixtures.assertTook(helper, player, GraveRatModule.TYPE, 8, "health after the nip");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Between two tails one is safe at first. Then they snap together. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void tailsSnapTogether(GameTestHelper helper) {
        ServerPlayer under = Arena.enter(helper);
        Vec3 middle = CENTRE.add(0, 0, -3);
        ServerPlayer between = Fixtures.player(helper, middle.add(new Vec3(0, 0, 3.4).yRot((float) Math.toRadians(21))));
        Poses.attack(Arena.hunter(helper, GraveRatModule.TYPE, under, middle), KNOT);
        helper.runAfterDelay(KNOT.windUp() + 8, () -> {
            Fixtures.assertTook(helper, under, GraveRatModule.TYPE, 13, "health under the middle tail");
            helper.assertValueEqual(between.getHealth(), 20F, "health between two tails");
        });
        helper.runAfterDelay(KNOT.windUp() + KNOT.active() + 1, () -> {
            Fixtures.assertTook(helper, between, GraveRatModule.TYPE, 13, "health between two tails that snap together");
            Fixtures.leave(under);
            Fixtures.leave(between);
            helper.succeed();
        });
    }

    /** Monsters notice whoever stinks of rat from twice as far. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void ratStinkIsNoticedFromAfar(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, CENTRE.add(0, 0, -8));
        double usual = player.getVisibilityPercent(helper.getLevel(), zombie);
        DeathCurse.prolong(player, GraveRatModule.TYPE, 1200);
        helper.runAfterDelay(21, () -> {
            helper.assertValueEqual(player.getVisibilityPercent(helper.getLevel(), zombie), usual * 2, "how well it is noticed");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
