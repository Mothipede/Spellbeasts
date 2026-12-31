package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.lureangler.LureAngler;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Lure Angler's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class LureAnglerTests {
    private static final Attack BITE = Arena.attack(LureAnglerModule.TYPE, "bite");
    private static final Attack RUSH = Arena.attack(LureAnglerModule.TYPE, "rush");
    private static final Attack STARE = Arena.attack(LureAnglerModule.TYPE, "stare");

    /** A pool three blocks deep that fills the arena, with the player on the ground in the middle of it. The black lakes are ink. */
    private static ServerPlayer enterPool(GameTestHelper helper) {
        return enterPool(helper, BookwildBlocks.INK);
    }

    private static ServerPlayer enterPool(GameTestHelper helper, Block liquid) {
        ServerPlayer player = Arena.enter(helper);
        for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 23, 4, 23)) {
            boolean isWall = pos.getX() == 0 || pos.getZ() == 0 || pos.getX() == 23 || pos.getZ() == 23;
            helper.setBlock(pos, isWall ? Blocks.STONE : liquid);
        }
        return player;
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void biteHitsAndCurses(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        Poses.attack(Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -1.6)), BITE);
        helper.runAfterDelay(BITE.windUp() + BITE.active() + 1, () -> {
            helper.assertValueEqual(player.getHealth(), 12F, "health after the bite");
            helper.assertTrue(player.hasEffect(LureAnglerModule.CURSE.effect()), "It should leave its curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void rushReachesWhoIsFarAway(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        Poses.attack(Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -6)), RUSH);
        helper.runAfterDelay(RUSH.windUp() + RUSH.active() + 1, () -> {
            helper.assertValueEqual(player.getHealth(), 10F, "health after the rush");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Its eye pulls whoever looks into it, and nobody else. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void starePullsOnlyWhoLooks(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        LureAngler angler = Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -7));
        Poses.attack(angler, STARE);
        lookAt(player, player.position().add(0, 1, 5));
        helper.runAfterDelay(STARE.windUp() + 10, () -> {
            helper.assertFalse(isPulled(player, angler), "Who looks away should be safe");
            lookAt(player, angler.position().add(0, 1.5, 0));
        });
        helper.runAfterDelay(STARE.windUp() + 20, () -> {
            helper.assertTrue(isPulled(player, angler), "Who looks should be pulled");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void lookAt(ServerPlayer player, Vec3 point) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static boolean isPulled(ServerPlayer player, LureAngler angler) {
        return player.getDeltaMovement().dot(angler.position().subtract(player.position()).multiply(1, 0, 1)) > 0.01;
    }

    /** A blow while it stares puts the eye out. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void hitWhileItStaresBlindsIt(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        LureAngler angler = Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -7));
        Poses.attack(angler, STARE);
        helper.runAfterDelay(STARE.windUp(), () -> {
            angler.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertTrue(angler.isOpen() && Fixtures.trickWorked(angler), "It should be blinded");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** It never leaves the water, also when the one it hunts stands on the bank. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 200)
    public void staysInTheWater(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        for (BlockPos pos : BlockPos.betweenClosed(12, 2, 1, 22, 4, 22)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        Arena.stand(helper, player, new Vec3(13.5, 5, 12.5));
        LureAngler angler = Arena.hunter(helper, LureAnglerModule.TYPE, player, new Vec3(4.5, 3, 12.5));
        helper.onEachTick(() -> {
            player.setHealth(20);
            helper.assertTrue(helper.getTick() < 5 || angler.getFluidHeight(FluidTags.WATER) > 0, "It left the water, at " + helper.relativeVec(angler.position()));
        });
        helper.runAfterDelay(190, () -> {
            helper.assertTrue(angler.distanceTo(player) < 7, "It should wait at the bank, not " + angler.distanceTo(player) + " blocks away");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Nobody can see through the ink, so its teeth and its rod have to stick out while it waits. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void waitsAtTheSurface(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        Fixtures.leave(player);
        LureAngler angler = helper.spawn(LureAnglerModule.TYPE.entity(), CENTRE);
        helper.runAfterDelay(100, () -> {
            double y = helper.relativeVec(angler.position()).y;
            helper.assertTrue(y > 4.2 && y < 4.7, "It is at " + y + ", and the surface at 4.9");
            helper.succeed();
        });
    }

    /** No more than two of a group attack at once. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 300)
    public void groupTakesTurns(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        LureAngler[] group = new LureAngler[6];
        for (int i = 0; i < group.length; i++) {
            group[i] = Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(3 * Math.cos(i), 0, 3 * Math.sin(i)));
        }
        int[] most = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            int now = 0;
            for (LureAngler angler : group) {
                now += angler.currentAttack() != null ? 1 : 0;
            }
            most[0] = Math.max(most[0], now);
        });
        helper.runAfterDelay(280, () -> {
            helper.assertValueEqual(most[0], 2, "how many attacked at once");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Air runs out twice as fast. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void shortBreathLosesAirFaster(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper, Blocks.WATER);
        DeathCurse.prolong(player, LureAnglerModule.TYPE, 1200);
        helper.runAfterDelay(21, () -> {
            player.setAirSupply(200);
            Fixtures.tick(player, 20);
            helper.assertValueEqual(player.getAirSupply(), 160, "air after a second under water");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
