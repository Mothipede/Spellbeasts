package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.binder.BinderCommands;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.binder.Fortress;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.binder.KeyHallPiece;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.item.ModItems;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Binders' camp, the Key Hall, how their people answer archers, and what they drop. All but the drops happen far away from
 * the other tests.
 */
public final class CampTests {
    private static final BlockPos CAMP = new BlockPos(20001, 80, 1);
    private static final BlockPos HALL = new BlockPos(24008, 80, 8);
    private static final int LOADING = 20;
    private static final TagKey<Item> TREASURE = TagKey.create(Registries.ITEM, Spellbeasts.id("binder_treasure"));

    /** Keeps the chunks around a building awake. */
    static void load(ServerLevel level, BlockPos pos, boolean awake) {
        ChunkPos middle = ChunkPos.containing(pos);
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) {
                level.setChunkForced(middle.x() + x, middle.z() + z, awake);
            }
        }
    }

    private static <T extends Entity> List<T> at(ServerLevel level, BlockPos pos, Class<T> type) {
        return level.getEntitiesOfClass(type, new AABB(pos).inflate(24));
    }

    static void clear(ServerLevel level, BlockPos pos) {
        at(level, pos, Entity.class).forEach(Entity::discard);
        load(level, pos, false);
    }

    private static List<BlockPos> find(ServerLevel level, BlockPos corner, Predicate<BlockState> what) {
        return BlockPos.betweenClosedStream(corner, corner.offset(12, 4, 12)).filter(pos -> what.test(level.getBlockState(pos)))
                .map(BlockPos::immutable).toList();
    }

    @GameTest(maxTicks = 200)
    public void campHasItsPeopleAndABeastThatFightsThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        load(level, CAMP, true);
        ServerPlayer opener = Fixtures.player(helper, MIDDLE);
        helper.runAfterDelay(LOADING, () -> {
            BinderCommands.buildCamp(level, CAMP, Direction.SOUTH);
            helper.assertValueEqual(at(level, CAMP, Catcher.class).size(), 1, "Catchers");
            helper.assertValueEqual(at(level, CAMP, Guard.class).size(), 1, "Guards");
            List<BeastEntity> beasts = at(level, CAMP, BeastEntity.class);
            helper.assertValueEqual(beasts.size(), 1, "beasts in the cage");
            helper.assertTrue(beasts.getFirst().isNoAi() && beasts.getFirst().isPermanentlyInvulnerable(), "It should be shut in");
            for (Binder binder : at(level, CAMP, Binder.class)) {
                helper.assertTrue(binder.isPersistenceRequired() && binder.hasHome(), binder + " should live here");
            }

            BlockPos barrel = find(level, CAMP, state -> state.is(Blocks.BARREL)).getFirst();
            BarrelBlockEntity stores = (BarrelBlockEntity) level.getBlockEntity(barrel);
            stores.unpackLootTable(null);
            int stacks = 0;
            int treasure = 0;
            for (int slot = 0; slot < stores.getContainerSize(); slot++) {
                ItemStack stack = stores.getItem(slot);
                stacks += stack.isEmpty() ? 0 : 1;
                treasure += stack.is(TREASURE) ? 1 : 0;
            }
            helper.assertTrue(stacks >= 4, "Only " + stacks + " stacks in the barrel");
            helper.assertValueEqual(treasure, 1, "treasures in the barrel");
        });
        helper.runAfterDelay(LOADING + 25, () -> {
            BeastEntity beast = at(level, CAMP, BeastEntity.class).getFirst();
            helper.assertTrue(beast.isNoAi(), "A closed cage should hold it");
            BlockPos door = find(level, CAMP, state -> state.getBlock() instanceof DoorBlock).getFirst();
            level.setBlockAndUpdate(door, level.getBlockState(door).setValue(DoorBlock.OPEN, true));
            // Whoever opens the door is the nearest of all. Nobody should die before the end.
            opener.snapTo(door.getX() + 0.5, door.getY(), door.getZ() - 1.5);
            opener.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4));
            at(level, CAMP, Binder.class).forEach(binder -> binder.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4)));
        });
        // For a while, because its other goals only have their say after a few ticks.
        for (int ticks = 40; ticks <= 90; ticks += 10) {
            helper.runAfterDelay(LOADING + ticks, () -> {
                BeastEntity beast = at(level, CAMP, BeastEntity.class).getFirst();
                helper.assertFalse(beast.isNoAi() || beast.isPermanentlyInvulnerable(), "It should be free");
                helper.assertTrue(beast.getTarget() instanceof Binder, "It should go for the Binders first, not for " + beast.getTarget());
            });
        }
        helper.runAfterDelay(LOADING + 95, () -> {
            helper.assertTrue(find(level, CAMP, state -> state.getBlock() instanceof DoorBlock).isEmpty(), "That side should be down");
            Fixtures.leave(opener);
            clear(level, CAMP);
            helper.succeed();
        });
    }

    // Archers. They stand further away than any other test has room for

    /** A Binder at one end of a path, and at the other a player who has just shot him. */
    private static void shootFrom(GameTestHelper helper, BlockPos corner, EntityType<? extends Binder> type, int distance,
                                  int wait, BiConsumer<Binder, ServerPlayer> then) {
        ServerLevel level = helper.getLevel();
        load(level, corner, true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        helper.runAfterDelay(LOADING, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-2, -1, -3), corner.offset(2, -1, distance + 2))) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            Binder binder = type.create(level, EntitySpawnReason.STRUCTURE);
            binder.setBeastLevel(3);
            binder.snapTo(Vec3.atBottomCenterOf(corner), 0, 0);
            binder.finalizeSpawn(level, level.getCurrentDifficultyAt(corner), EntitySpawnReason.REINFORCEMENT, null);
            if (!binder.hasHome()) {
                // As in a camp.
                binder.setHomeTo(corner, 14);
            }
            level.addFreshEntity(binder);
            player.snapTo(Vec3.atBottomCenterOf(corner.south(distance)), 180, 0);
            // The game overlooks a hit in the very first tick of a mob.
            helper.runAfterDelay(5, () -> BinderTests.hit(player, binder));
            helper.runAfterDelay(wait, () -> {
                helper.assertTrue(binder.getTarget() == player, "He should go for the player, not for " + binder.getTarget());
                then.accept(binder, player);
                Fixtures.leave(player);
                clear(level, corner);
                helper.succeed();
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void campBindersComeForAnArcher(GameTestHelper helper) {
        shootFrom(helper, new BlockPos(28008, 80, 8), BinderModule.CATCHER, 25, 100, (binder, player) ->
                helper.assertTrue(binder.distanceTo(player) < 14, "He is still " + binder.distanceTo(player) + " away"));
    }

    @GameTest(maxTicks = 300)
    public void keymasterStepsOutToAnArcher(GameTestHelper helper) {
        shootFrom(helper, new BlockPos(30008, 80, 8), BinderModule.KEYMASTER, 25, 200, (binder, player) -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "His keys should have hit the player");
            helper.assertTrue(binder.getHomePosition().closerThan(binder.blockPosition(), 14), "He left his hall behind");
        });
    }

    @GameTest(maxTicks = 300)
    public void keymasterHealsIfAnArcherIsOutOfReach(GameTestHelper helper) {
        shootFrom(helper, new BlockPos(32008, 80, 8), BinderModule.KEYMASTER, 36, 220, (binder, player) -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of the player");
            helper.assertValueEqual(binder.getHealth(), binder.getMaxHealth(), "health of the Keymaster");
        });
    }

    /** New terrain is made on other threads. One that asks the world for a block there waits for the server, and the server for it. */
    @GameTest
    public void everyKindCanBeShutInWhileTheWorldIsMade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos cage = helper.absolutePos(Fixtures.middleBlock());
        for (BeastType<?> type : BeastTypes.all()) {
            BeastEntity beast = type.entity().create(level, EntitySpawnReason.STRUCTURE);
            // The server's own thread waits here meanwhile, so it can't answer.
            boolean done = CompletableFuture.supplyAsync(() -> {
                beast.setBeastLevel(2);
                beast.snapTo(cage, 0, 0);
                beast.shutIn(cage);
                return true;
            }).completeOnTimeout(false, 5, TimeUnit.SECONDS).join();
            helper.assertTrue(done, type.id() + " would freeze the game in a new camp");
        }
        helper.succeed();
    }

    /** The data of a structure is only read when a world starts, and a mistake in it leaves the structure out. */
    @GameTest
    public void campIsPartOfTheWorld(GameTestHelper helper) {
        var structures = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE);
        helper.assertTrue(structures.containsKey(Spellbeasts.id("binder_camp")), "The camp is missing");
        helper.assertTrue(structures.getValue(Spellbeasts.id("binder_camp")).biomes().size() > 0, "The camp has no biomes");
        helper.assertTrue(helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .containsKey(Spellbeasts.id("binder_camps")), "Nothing places the camp");
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void keyHallIsOpenOnBothSidesAndHasOneKeymaster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        load(level, HALL, true);
        helper.runAfterDelay(LOADING, () -> {
            BinderCommands.buildHall(level, Fortress.THE_QUIET_ONE, HALL, Direction.SOUTH);
            List<Keymaster> keymasters = at(level, HALL, Keymaster.class);
            helper.assertValueEqual(keymasters.size(), 1, "Keymasters");
            helper.assertValueEqual(keymasters.getFirst().fortress(), Fortress.THE_QUIET_ONE, "fortress");
            helper.assertValueEqual(keymasters.getFirst().getMaxHealth(), 140F, "health");
            for (BlockPos way : List.of(HALL, KeyHallPiece.wayOut(HALL, Direction.SOUTH))) {
                for (BlockPos pos : BlockPos.betweenClosed(way.offset(-1, 0, 0), way.offset(1, 3, 0))) {
                    helper.assertTrue(level.isEmptyBlock(pos), "Something is in the way at " + pos);
                }
                helper.assertFalse(level.isEmptyBlock(way.offset(2, 0, 0)) || level.isEmptyBlock(way.offset(-2, 0, 0))
                        || level.isEmptyBlock(way.above(4)) || level.isEmptyBlock(way.below()), "The way should have a frame");
            }
            clear(level, HALL);
            helper.succeed();
        });
    }

    // Drops

    private static DamageSource kill(GameTestHelper helper) {
        return helper.getLevel().damageSources().genericKill();
    }

    /** Kills many of them and checks how often this item dropped. */
    private static void drops(GameTestHelper helper, EntityType<? extends Binder> type, DamageSource source, Item item, int least, int most) {
        Fixtures.floor(helper);
        for (int i = 0; i < 40; i++) {
            helper.spawn(type, MIDDLE).hurtServer(helper.getLevel(), source, 10000);
        }
        int count = Fixtures.count(helper, item);
        helper.assertTrue(count >= least && count <= most, "40 dropped " + count + " of " + item);
        helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(1), entity -> !(entity instanceof ServerPlayer))
                .forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest
    public void catchersDropChains(GameTestHelper helper) {
        // 0 to 2 each.
        drops(helper, BinderModule.CATCHER, kill(helper), Items.IRON_CHAIN, 20, 60);
    }

    @GameTest
    public void lootingGivesMoreChains(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        // Up to 3 more each, 100 in all on average.
        drops(helper, BinderModule.CATCHER, player.damageSources().playerAttack(player), Items.IRON_CHAIN, 70, 200);
        Fixtures.leave(player);
    }

    @GameTest
    public void guardsDropIron(GameTestHelper helper) {
        // 0 or 1 each.
        drops(helper, BinderModule.GUARD, kill(helper), Items.IRON_INGOT, 8, 32);
    }

    @GameTest
    public void scribesDropInk(GameTestHelper helper) {
        drops(helper, BinderModule.SCRIBE, kill(helper), Items.INK_SAC, 20, 60);
    }

    @GameTest
    public void keymastersDropAChainedBook(GameTestHelper helper) {
        drops(helper, BinderModule.KEYMASTER, kill(helper), ModItems.CHAINED_BOOK, 40, 40);
    }
}
