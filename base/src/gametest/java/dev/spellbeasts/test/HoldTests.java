package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.binder.BinderCommands;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.CampPiece;
import dev.spellbeasts.binder.HoldPiece;
import dev.spellbeasts.binder.KeyTrap;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.lair.LairTests;
import dev.spellbeasts.places.PlaceTests;
import dev.spellbeasts.rune.RuneItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.BinderTests.binder;
import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Keymaster in his own hold: his ring of keys, what he drops, and the cage that only his key opens. */
public final class HoldTests {
    private static final BlockPos HOLD = new BlockPos(45001, 80, 1);
    private static final BlockPos CAMPS = new BlockPos(46001, 80, 1);
    private static final int LOADING = 20;
    /** So long after the start of the attack the ring has shut. */
    private static final int SHUT = Keymaster.SHUT.windUp() + 3;

    private static Keymaster keymaster(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        Keymaster keymaster = binder(helper, BinderModule.KEYMASTER, at);
        keymaster.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(keymaster.blockPosition()),
                EntitySpawnReason.COMMAND, null);
        keymaster.keepHold();
        return keymaster;
    }

    @GameTest(maxTicks = 100)
    public void ringShutsOnWhoeverStands(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        keymaster.setTarget(player);
        Poses.attack(keymaster, Keymaster.SHUT);
        helper.runAfterDelay(SHUT - 6, () -> helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health before it shuts"));
        helper.runAfterDelay(SHUT, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth() && player.hasEffect(MobEffects.SLOWNESS), "The ring should have caught the player");
            helper.assertFalse(keymaster.isOpen(), "He stands outside of it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void whoeverLeavesTheRingIsSafe(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(-3, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-3, 0, 3));
        keymaster.setTarget(player);
        Poses.attack(keymaster, Keymaster.SHUT);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(KeyTrap.class, helper.getBounds().inflate(2)).size(), 1, "rings");
            player.snapTo(player.getX() + 3.5, player.getY(), player.getZ());
        });
        helper.runAfterDelay(SHUT, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health outside of the ring");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void ringOnHimselfDoesNotHoldHim(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 1.5));
        keymaster.setTarget(player);
        Poses.attack(keymaster, Keymaster.SHUT);
        // Lured, and then stepped aside.
        helper.runAfterDelay(20, () -> player.snapTo(player.getX() + 1, player.getY(), player.getZ() + 4));
        helper.runAfterDelay(SHUT, () -> {
            helper.assertFalse(keymaster.isOpen(), "No boss gets stuck in its own attack");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of the player who got away");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void hurtHeCallsTwoRings(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -3));
        helper.assertValueEqual(keymaster.getMaxHealth(), 300F, "health in his hold");
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        keymaster.setTarget(player);
        // Not before, because players nearby give him more health as the fight begins.
        keymaster.setHealth(100);
        Poses.attack(keymaster, Keymaster.SHUT);
        helper.runAfterDelay(28, () -> {
            helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(KeyTrap.class, helper.getBounds().inflate(2)).size(), 2, "rings");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void dropsARuneAndTheKeyOnlyAfterAFight(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE);
        keymaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 10000);
        helper.assertTrue(keymaster.isAlive() && keymaster.getHealth() == keymaster.getMaxHealth(), "Lava is no way to beat him");
        helper.assertValueEqual(Fixtures.count(helper, RuneItems.RUNE), 0, "runes after lava");
        // For a moment nothing hurts him again.
        helper.runAfterDelay(25, () -> {
            ServerPlayer player = Fixtures.player(helper, MIDDLE);
            keymaster.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10000);
            Fixtures.leave(player);
            helper.assertValueEqual(Fixtures.count(helper, RuneItems.RUNE), 1, "runes");
            helper.assertValueEqual(Fixtures.count(helper, BinderModule.CAGE_KEY), 1, "keys");
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void onlyHisKeyOpensTheCage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CampTests.load(level, HOLD, true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        AABB around = new AABB(HOLD).inflate(40);
        helper.runAfterDelay(LOADING, () -> {
            ground(level, HOLD);
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                HoldPiece piece = new HoldPiece(HOLD, ahead);
                asNew(level, piece);
                PlaceTests.stairsJoin(helper, level, "hold " + ahead + ": ", piece.getBoundingBox());
                level.getEntities((Entity) null, around).forEach(Entity::discard);
                ground(level, HOLD);
            }
            BinderCommands.buildHold(level, HOLD, Direction.SOUTH);
            PlaceTests.nothingFloats(helper, level, "hold: ", box(HOLD, 43));
            List<Keymaster> masters = level.getEntitiesOfClass(Keymaster.class, around);
            helper.assertTrue(masters.size() == 1, "One Keymaster should keep it, not " + masters);
            // Out of the way, or the beast would go for him.
            masters.getFirst().discard();
            BeastEntity captive = level.getEntitiesOfClass(BeastEntity.class, around).getFirst();
            helper.assertTrue(captive.isRare() && captive.isNoAi(), "A rare one should be locked in");
            BlockPos bars = captive.blockPosition().offset(-2, 1, 0);
            helper.assertTrue(level.getBlockState(bars).getBlock() instanceof IronBarsBlock, "Bars at " + bars);
            player.snapTo(captive.getX(), captive.getY() - 1, captive.getZ() - 5);
            player.gameMode.destroyBlock(bars);
            helper.assertTrue(level.getBlockState(bars).getBlock() instanceof IronBarsBlock, "Nobody should get through the bars");
            // However a hole came there.
            level.setBlockAndUpdate(bars, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(LOADING + 25, () -> {
            BeastEntity captive = level.getEntitiesOfClass(BeastEntity.class, around).getFirst();
            helper.assertTrue(captive.isNoAi(), "It should stay in without the key");
            ItemStack key = new ItemStack(BinderModule.CAGE_KEY);
            player.setItemInHand(InteractionHand.MAIN_HAND, key);
            BlockPos door = captive.blockPosition().offset(0, 0, -2);
            player.gameMode.useItemOn(player, level, key, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(door), Direction.NORTH, door, false));
            helper.assertTrue(key.isEmpty(), "The key should be used up");
        });
        helper.runAfterDelay(LOADING + 50, () -> {
            helper.assertFalse(level.getEntitiesOfClass(BeastEntity.class, around).getFirst().isNoAi(), "It should be free");
            Fixtures.leave(player);
            level.getEntities((Entity) null, around).forEach(Entity::discard);
            CampTests.load(level, HOLD, false);
            helper.succeed();
        });
    }

    /** Each layout the other way round, so that all four directions are tried as well. */
    @GameTest(maxTicks = 300)
    public void nothingFloatsInAnyCamp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CampTests.load(level, CAMPS, true);
        helper.runAfterDelay(LOADING, () -> {
            for (int look = 0; look < 4; look++) {
                ground(level, CAMPS);
                BinderCommands.buildCamp(level, CAMPS, Direction.from2DDataValue(look), look, look % 2 == 0);
                PlaceTests.nothingFloats(helper, level, "camp " + look + ": ", box(CAMPS, 39));
                ground(level, CAMPS);
                asNew(level, new CampPiece(CAMPS, Direction.from2DDataValue(look), look, false));
                PlaceTests.stairsJoin(helper, level, "camp " + look + ": ", box(CAMPS, 39));
            }
            CampTests.clear(level, CAMPS);
            helper.succeed();
        });
    }

    private static void asNew(ServerLevel level, StructurePiece piece) {
        piece.postProcess(LairTests.asWhenNew(level), level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                piece.getBoundingBox(), ChunkPos.containing(piece.getBoundingBox().getCenter()), piece.getBoundingBox().getCenter());
    }

    private static BoundingBox box(BlockPos corner, int size) {
        return new BoundingBox(corner.getX(), corner.getY() - 3, corner.getZ(), corner.getX() + size - 1, corner.getY() + 28, corner.getZ() + size - 1);
    }

    /** Level earth, and nothing on it. */
    private static void ground(ServerLevel level, BlockPos corner) {
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-1, -3, -1), corner.offset(43, 28, 43))) {
            level.setBlockAndUpdate(pos, (pos.getY() < corner.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState());
        }
    }
}
