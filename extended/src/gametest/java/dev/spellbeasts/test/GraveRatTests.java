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

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Grave Rat's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class GraveRatTests {
    private static final Attack GNAW = Arena.attack(GraveRatModule.TYPE, "gnaw");
    private static final Attack NIP = Arena.attack(GraveRatModule.TYPE, "nip");
    private static final Attack FLAIL = Arena.attack(GraveRatModule.TYPE, "flail");

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void gnawBitesAndCurses(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, GraveRatModule.TYPE, player, CENTRE.add(0, 0, -7)), GNAW);
        helper.runAfterDelay(GNAW.windUp() + GNAW.active() + 2, () -> {
            helper.assertValueEqual(player.getHealth(), 7F, "health after the bite");
            helper.assertTrue(player.hasEffect(GraveRatModule.CURSE.effect()), "It should leave its curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Whoever steps aside in front of a wall lets it bite into the wall. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void bitesIntoTheWallBehindWhoStepsAside(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        for (int x = 9; x <= 15; x++) {
            helper.setBlock(x, 2, 14, Blocks.STONE);
            helper.setBlock(x, 3, 14, Blocks.STONE);
        }
        GraveRat rat = Arena.hunter(helper, GraveRatModule.TYPE, player, CENTRE.add(0, 0, -5));
        Poses.attack(rat, GNAW);
        helper.runAfterDelay(GNAW.windUp() - 2, () -> Arena.stand(helper, player, CENTRE.add(5, 0, 0)));
        helper.runAfterDelay(GNAW.windUp() + GNAW.active() + 2, () -> {
            helper.assertTrue(rat.isOpen() && Fixtures.trickWorked(rat), "Its teeth should be stuck in the wall");
            helper.assertValueEqual(player.getHealth(), 20F, "health of the one who stepped aside");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The knot goes all the way round, the teeth don't. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void flailHitsBehindItAndTheNipDoesNot(GameTestHelper helper) {
        ServerPlayer before = Arena.enter(helper);
        ServerPlayer behind = Fixtures.player(helper, CENTRE.add(0, 0, -4));
        GraveRat rat = Arena.hunter(helper, GraveRatModule.TYPE, before, CENTRE.add(0, 0, -2));
        Poses.attack(rat, NIP);
        helper.runAfterDelay(NIP.windUp() + NIP.active(), () -> {
            helper.assertValueEqual(before.getHealth(), 12F, "health after the nip");
            helper.assertValueEqual(behind.getHealth(), 20F, "health behind the nip");
            before.setHealth(20);
            before.damageCooldownTime = 0;
            Arena.stand(helper, behind, CENTRE.add(0, 0, -3));
            Poses.attack(rat, FLAIL);
        });
        helper.runAfterDelay(NIP.windUp() + NIP.active() + FLAIL.windUp() + FLAIL.active(), () -> {
            helper.assertValueEqual(before.getHealth(), 9F, "health after the flail");
            helper.assertValueEqual(behind.getHealth(), 9F, "health behind the flail");
            Fixtures.leave(before);
            Fixtures.leave(behind);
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
