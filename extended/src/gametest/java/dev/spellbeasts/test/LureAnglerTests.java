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

    /** A pool five blocks deep that fills the arena, with the player on the ground in the middle of it. The black lakes are ink. */
    private static ServerPlayer enterPool(GameTestHelper helper) {
        return enterPool(helper, BookwildBlocks.INK);
    }

    private static ServerPlayer enterPool(GameTestHelper helper, Block liquid) {
        ServerPlayer player = Arena.enter(helper);
        for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 23, 6, 23)) {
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
            helper.assertValueEqual(player.getHealth(), 14F, "health after the bite");
            helper.assertTrue(player.hasEffect(LureAnglerModule.CURSE.effect()), "It should leave its curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Through its target, and back again. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void rushesComeBack(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        Poses.attack(Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -5)), RUSH);
        // The clock of this player doesn't run.
        helper.onEachTick(() -> player.damageCooldownTime = 0);
        helper.runAfterDelay(RUSH.windUp() + 15, () -> helper.assertValueEqual(player.getHealth(), 16F, "health after the first rush"));
        helper.runAfterDelay(RUSH.windUp() + RUSH.active() + 1, () -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after three rushes");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Its eye pulls whoever looks into it, and nobody else. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void starePullsOnlyWhoLooks(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        LureAngler angler = Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -3));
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

    /** A blow while it stares hurts it, and it goes on. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void staresOnWhenHit(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        LureAngler angler = Arena.hunter(helper, LureAnglerModule.TYPE, player, CENTRE.add(0, 0, -3));
        Poses.attack(angler, STARE);
        helper.runAfterDelay(STARE.windUp(), () -> {
            angler.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertTrue(!angler.isOpen() && angler.currentAttack() == STARE, "It should go on staring");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Whoever stands on the bank is safe, and it attacks as soon as they are in the oil. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 300)
    public void attacksOnlyWhoIsInTheOil(GameTestHelper helper) {
        ServerPlayer player = enterPool(helper);
        for (BlockPos pos : BlockPos.betweenClosed(12, 2, 1, 22, 6, 22)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        Arena.stand(helper, player, new Vec3(12.5, 7, 12.5));
        LureAngler angler = helper.spawn(LureAnglerModule.TYPE.entity(), new Vec3(8.5, 3, 12.5));
        helper.onEachTick(() -> helper.assertTrue(helper.getTick() < 5 || angler.getFluidHeight(FluidTags.WATER) > 0, "It left the oil"));
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(angler.getTarget() == null && player.getHealth() == 20, "It should leave alone who is on land");
            Arena.stand(helper, player, new Vec3(8.5, 4, 8.5));
        });
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(player.getHealth() < 20, "It should attack who is in the oil");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Nobody should know that they are there, so not even the rod sticks out while it swims about. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 320)
    public void swimsAboutUnseen(GameTestHelper helper) {
        Fixtures.leave(enterPool(helper));
        LureAngler angler = helper.spawn(LureAnglerModule.TYPE.entity(), CENTRE.add(0, 1, 0));
        double[] swum = {0};
        Vec3[] last = {angler.position()};
        helper.onEachTick(() -> {
            swum[0] += angler.position().distanceTo(last[0]);
            last[0] = angler.position();
            double y = helper.relativeVec(angler.position()).y;
            helper.assertTrue(helper.getTick() < 5 || y < 6.9 - 1.5, "It is at " + y + ", and the surface at 6.9");
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(swum[0] > 8, "It should swim about, but swam only " + swum[0] + " blocks");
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
