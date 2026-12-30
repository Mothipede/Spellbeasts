package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.item.BoundBeast;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** What Extended adds to {@link GoldwingTests}. */
public final class GoldwingExtendedTests {
    /** One that the Keymaster has pulled out of an item fights, but it isn't saved, so it must not hold anyone's things. */
    @GameTest(maxTicks = 60)
    public void aBorrowedBirdFightsButNeverSteals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = GoldwingTests.rich(helper, Items.DIAMOND, 5);
        Goldwing bird = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        ExtendedBeast.of(bird).pullOut(new BoundBeast(GoldwingModule.TYPE, 3), 1);
        helper.assertTrue(bird.canAttack(player), "It should fight");
        GoldwingTests.begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 5, "diamonds left");
            GoldwingTests.finish(helper, player, bird);
        });
    }

    // Whom it bothers

    @GameTest
    public void leavesThoseAloneWhoHaveNothing(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = GoldwingTests.rich(helper, Items.STICK, 5);
        Goldwing bird = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        helper.assertFalse(bird.canAttack(player), "It attacks someone without gems or ingots");
        player.getInventory().setItem(GoldwingTests.POCKET, new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(bird.canAttack(player), "It should want the ingot");
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_INGOT));
        helper.assertFalse(bird.canAttack(player), "It wants more while its beak is full");
        GoldwingTests.hit(helper, bird, player, 1);
        helper.assertTrue(bird.canAttack(player), "It should fight back");
        GoldwingTests.finish(helper, player, bird);
    }

    @GameTest
    public void waitsAfterATheftAlsoWhenReloaded(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = GoldwingTests.rich(helper, Items.DIAMOND, 5);
        Goldwing bird = GoldwingTests.carrier(helper, GoldwingTests.IN_THE_AIR);
        bird.open(40);
        helper.assertFalse(bird.canAttack(player), "It steals again at once");
        Goldwing again = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        helper.assertTrue(again.canAttack(player), "Another bird should want the diamonds");
        GoldwingTests.load(again, GoldwingTests.save(bird));
        helper.assertFalse(again.canAttack(player), "After loading it steals again at once");
        GoldwingTests.finish(helper, player, bird, again);
    }

    // The nest

    @GameTest(maxTicks = 300)
    public void bringsTheLootHome(GameTestHelper helper) {
        Fixtures.floor(helper);
        GoldwingTests.nest(helper);
        Goldwing bird = GoldwingTests.birdWithNest(helper, GoldwingTests.NEST);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(GoldwingTests.container(helper).countItem(Items.AMETHYST_SHARD), 2, "shards in the nest");
            helper.assertTrue(bird.getMainHandItem().isEmpty(), "It still holds what is in the nest");
            GoldwingTests.assertOnTheGround(helper, 0);
        });
    }

    @GameTest(maxTicks = 300)
    public void whatDoesntFitFallsBesideTheNest(GameTestHelper helper) {
        Fixtures.floor(helper);
        GoldwingTests.nest(helper);
        Container nest = GoldwingTests.container(helper);
        nest.setItem(0, new ItemStack(Items.AMETHYST_SHARD, 63));
        for (int slot = 1; slot < nest.getContainerSize(); slot++) {
            nest.setItem(slot, new ItemStack(Items.DIRT));
        }
        Goldwing bird = GoldwingTests.birdWithNest(helper, GoldwingTests.NEST);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(GoldwingTests.container(helper).countItem(Items.AMETHYST_SHARD), 64, "shards in the nest");
            GoldwingTests.assertOnTheGround(helper, 1);
        });
    }

    /**
     * In free air, because it flies out of its own area. The padding keeps other tests away and lifts this one off the ground,
     * so the bird starts under it, where no walls are. It starts 31 blocks up, because a steep way down ends just beside the
     * perch. The land around is loaded, or it would find no place to sit.
     */
    @GameTest(maxTicks = 2000, padding = 34, environment = "spellbeasts_test:alone")
    public void withoutANestItDropsTheLootWhereItLands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos middle = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
        List<ChunkPos> land = ChunkPos.rangeClosed(middle, 2).toList();
        land.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        // Makes the land at once, with the two chunks around it that it needs to be awake. The test server runs a thousand ticks
        // in a second, so waiting for it by ticks would be a race against the disk.
        ChunkPos.rangeClosed(middle, 4).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
        level.waitForEntities(middle, 2);
        Goldwing bird = GoldwingTests.birdWithNest(helper, null);
        bird.snapTo(helper.absoluteVec(new Vec3(4.5, -4, 4.5)));
        Vec3 start = bird.position();
        // Looking down must not shorten its flight.
        bird.setXRot(80);
        // Something that no other test uses, because it flies out of this one.
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.RESIN_BRICK, 2));
        bird.setNoAi(true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(chunk -> level.isPositionEntityTicking(chunk.getMiddleBlockPosition(0))),
                        "The land isn't awake yet"))
                .thenExecute(() -> bird.setNoAi(false))
                .thenWaitUntil(() -> {
                    helper.assertTrue(bird.getMainHandItem().isEmpty(), "It is still carrying");
                    List<ItemEntity> found = GoldwingTests.onTheGroundAround(helper, Items.RESIN_BRICK, 2, 40);
                    helper.assertTrue(found.getFirst().distanceTo(bird) < 6, "The bricks are not where it landed");
                    double flown = bird.position().subtract(start).horizontalDistance();
                    helper.assertTrue(flown > 10 && flown < 23, "It should fly once, not " + flown + " blocks");
                    found.forEach(Entity::discard);
                    bird.discard();
                })
                .thenSucceed();
    }

    @GameTest(maxTicks = 500)
    public void nestBrokenOnTheWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        GoldwingTests.nest(helper);
        Goldwing bird = GoldwingTests.birdWithNest(helper, GoldwingTests.NEST);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.ECHO_SHARD, 2));
        helper.runAfterDelay(4, () -> {
            GoldwingTests.assertCarries(helper, bird, Items.ECHO_SHARD, 2);
            helper.destroyBlock(GoldwingTests.NEST);
        });
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(GoldwingModule.NEST_BLOCK, GoldwingTests.NEST);
            helper.assertTrue(bird.getMainHandItem().isEmpty(), "It is still carrying");
            GoldwingTests.onTheGroundAround(helper, Items.ECHO_SHARD, 2, 60).forEach(Entity::discard);
            bird.discard();
        });
    }

    /**
     * Three birds one after the other: the first finds only planted leaves, the second builds, and the third moves in. Not at
     * the same time as the other tests, and farther from their places than a bird looks, because these birds would also move
     * into nests that those have left behind.
     */
    @GameTest(skyAccess = true, padding = 34, environment = "spellbeasts_test:alone")
    public void nestsOnlyOnNaturalLeavesAndSharesThem(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos planted = new BlockPos(2, 4, 2);
        List<BlockPos> natural = List.of(new BlockPos(6, 4, 6), new BlockPos(6, 4, 2), new BlockPos(2, 4, 6), new BlockPos(4, 4, 4));
        helper.setBlock(planted, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        // Always the latest of the three.
        Goldwing[] bird = {helper.spawn(GoldwingModule.TYPE.entity(), GoldwingTests.IN_THE_AIR)};
        helper.startSequence()
                .thenWaitUntil(() -> assertHasLookedForNest(helper, bird[0]))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, planted.above());
                    bird[0].discard();
                    // Next to a trunk as far as the leaves know, so they don't wither.
                    natural.forEach(pos -> helper.setBlock(pos, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1)));
                    bird[0] = helper.spawn(GoldwingModule.TYPE.entity(), GoldwingTests.IN_THE_AIR);
                })
                .thenWaitUntil(() -> assertHasLookedForNest(helper, bird[0]))
                .thenExecute(() -> {
                    helper.assertValueEqual(nestsOn(helper, natural).size(), 1, "nests after the second bird, whose own is at " + nestOf(bird[0]));
                    Container nest = helper.getBlockEntity(nestsOn(helper, natural).getFirst(), BaseContainerBlockEntity.class);
                    helper.assertValueEqual(nest.countItem(Items.GOLD_INGOT), 1, "ingots in a new nest");
                    bird[0].discard();
                    bird[0] = helper.spawn(GoldwingModule.TYPE.entity(), GoldwingTests.IN_THE_AIR);
                })
                .thenWaitUntil(() -> assertHasLookedForNest(helper, bird[0]))
                .thenExecute(() -> {
                    List<BlockPos> nests = nestsOn(helper, natural);
                    helper.assertValueEqual(nests.size(), 1, "nests after the third bird");
                    helper.assertValueEqual(nestOf(bird[0]), helper.absolutePos(nests.getFirst()), "nest of the third bird");
                    bird[0].discard();
                })
                .thenSucceed();
    }

    /** A bird looks once, in its first tick, and that comes later if the land around it isn't awake yet. */
    private static void assertHasLookedForNest(GameTestHelper helper, Goldwing bird) {
        helper.assertTrue(GoldwingTests.save(bird).getBooleanOr("LookedForNest", false), "The bird hasn't looked for a nest yet");
    }

    private static BlockPos nestOf(Goldwing bird) {
        return GoldwingTests.save(bird).read("Nest", BlockPos.CODEC).orElse(null);
    }
    private static List<BlockPos> nestsOn(GameTestHelper helper, List<BlockPos> leaves) {
        return leaves.stream().map(BlockPos::above).filter(pos -> helper.getBlockState(pos).is(GoldwingModule.NEST_BLOCK)).toList();
    }
}
