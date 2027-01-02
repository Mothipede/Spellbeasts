package dev.spellbeasts.test;

import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.util.RandomSource;
import java.lang.reflect.Proxy;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.binder.BinderCommands;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.rune.RuneItems;
import java.util.ArrayList;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/**
 * The Binders' camp, the Key Hall, how their people answer archers, and what they drop. All but the drops happen far away from
 * the other tests.
 */
public final class CampTests {
    private static final BlockPos CAMP = new BlockPos(20001, 80, 1);
    static final int LOADING = 20;
    private static final TagKey<Item> TREASURE = TagKey.create(Registries.ITEM, Spellbeasts.id("binder_treasure"));

    /** Keeps the chunks around a building awake. */
    static void load(ServerLevel level, BlockPos pos, boolean awake) {
        ChunkPos middle = ChunkPos.containing(pos);
        for (int x = -1; x <= 3; x++) {
            for (int z = -1; z <= 3; z++) {
                level.setChunkForced(middle.x() + x, middle.z() + z, awake);
            }
        }
    }

    static <T extends Entity> List<T> at(ServerLevel level, BlockPos pos, Class<T> type) {
        return level.getEntitiesOfClass(type, new AABB(pos).inflate(36));
    }

    static void clear(ServerLevel level, BlockPos pos) {
        at(level, pos, Entity.class).forEach(Entity::discard);
        load(level, pos, false);
    }

    private static List<BlockPos> find(ServerLevel level, BlockPos corner, Predicate<BlockState> what) {
        return BlockPos.betweenClosedStream(corner, corner.offset(38, 20, 38)).filter(pos -> what.test(level.getBlockState(pos)))
                .map(BlockPos::immutable).toList();
    }

    /** The barrel of the camp, or what a mod like Lootr has put in its place. */
    private static RandomizableContainerBlockEntity stores(ServerLevel level) {
        return BlockPos.betweenClosedStream(CAMP, CAMP.offset(38, 20, 38)).map(level::getBlockEntity)
                .filter(RandomizableContainerBlockEntity.class::isInstance).map(RandomizableContainerBlockEntity.class::cast)
                .filter(stores -> stores.getLootTable() != null).findFirst().orElseThrow();
    }

    @GameTest(maxTicks = 200)
    public void campHasItsPeopleAndABeastThatFightsThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        load(level, CAMP, true);
        ServerPlayer opener = Fixtures.player(helper, MIDDLE);
        helper.runAfterDelay(LOADING, () -> {
            BlockPos end = CAMP.offset(38, -1, 38);
            fill(level, CAMP.below(2), end, Blocks.DIRT);
            BinderCommands.buildCamp(level, CAMP, Direction.SOUTH, 0, true);
            for (BlockPos pos : BlockPos.betweenClosed(CAMP.offset(10, -1, 10), end.offset(-10, 0, -10))) {
                helper.assertFalse(level.getBlockState(pos).is(BlockTags.SUPPORTS_VEGETATION), "A tree could grow in the camp at " + pos);
            }
            helper.assertValueEqual(at(level, CAMP, Catcher.class).size(), 2, "Catchers");
            helper.assertValueEqual(at(level, CAMP, Guard.class).size(), 1, "Guards");
            List<BeastEntity> beasts = at(level, CAMP, BeastEntity.class);
            helper.assertValueEqual(beasts.size(), 1, "beasts in the cage");
            helper.assertTrue(beasts.getFirst().isRare(), "The Binders keep only rare ones");
            helper.assertTrue(beasts.getFirst().isNoAi() && beasts.getFirst().isPermanentlyInvulnerable(), "It should be shut in");
            for (Binder binder : at(level, CAMP, Binder.class)) {
                helper.assertTrue(binder.isPersistenceRequired() && binder.hasHome(), binder + " should live here");
            }

            RandomizableContainerBlockEntity stores = stores(level);
            stores.unpackLootTable(null);
            helper.assertTrue(stores.getLootTable() != null && !stores.canOpen(opener)
                    && Fixtures.lookInto(opener, stores.getBlockPos()) == null, "It should be locked as long as they live");
        });
        helper.runAfterDelay(LOADING + 95, () -> {
            at(level, CAMP, Binder.class).forEach(Entity::discard);
            List<ItemStack> found = Fixtures.lookInto(opener, stores(level).getBlockPos());
            helper.assertTrue(found != null, "With nobody left it should open");
            helper.assertTrue(found.size() >= 4, "Only " + found.size() + " stacks in the barrel");
            helper.assertTrue(found.stream().anyMatch(stack -> stack.is(TREASURE)), "No treasure in the barrel");
            helper.assertTrue(found.stream().anyMatch(stack -> stack.is(RuneItems.FRAGMENT)), "No rune fragments in the barrel");
            helper.assertTrue(find(level, CAMP, state -> state.getBlock() instanceof DoorBlock).isEmpty(), "That side should be down");
            Fixtures.leave(opener);
            clear(level, CAMP);
            helper.succeed();
        });
        helper.runAfterDelay(LOADING + 25, () -> {
            BeastEntity beast = at(level, CAMP, BeastEntity.class).getFirst();
            helper.assertTrue(beast.isNoAi(), "A closed cage should hold it");
            BlockPos door = find(level, CAMP, state -> state.getBlock() instanceof DoorBlock).getFirst();
            level.setBlockAndUpdate(door, level.getBlockState(door).setValue(DoorBlock.OPEN, true));
            BinderTests.inPeaceful(helper, () -> {
                // It looks at the cage every tenth tick.
                for (int i = 0; i < 10; i++) {
                    beast.tickCount++;
                    beast.aiStep();
                }
                return null;
            });
            helper.assertTrue(beast.isNoAi(), "In Peaceful it would vanish as soon as it is out");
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
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlockAndUpdate(pos, block.defaultBlockState());
        }
    }

    // Archers. They stand further away than any other test has room for

    /** A Binder at one end of a path, and at the other a player who has just shot him. */
    private static void shootFrom(GameTestHelper helper, BlockPos corner, EntityType<? extends Binder> type, int distance,
                                  int wait, BiConsumer<Binder, ServerPlayer> then) {
        ServerLevel level = helper.getLevel();
        load(level, corner, true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // Without armor, who stands still that long may die.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        player.setHealth(200);
        helper.runAfterDelay(LOADING, () -> {
            fill(level, corner.offset(-2, -1, -3), corner.offset(2, -1, distance + 2), Blocks.STONE);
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
            helper.startSequence().thenExecuteAfter(5, () -> BinderTests.hit(player, binder));
            helper.startSequence().thenExecuteAfter(wait, () -> {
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

    /** Nobody can walk up to somebody on a pillar, but the chain gets there, so he has no reason to go away and heal. */
    @GameTest(maxTicks = 400)
    public void catcherChainsAnArcherOnAPillar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pillar = new BlockPos(36008, 80, 8);
        load(level, pillar, true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        helper.runAfterDelay(LOADING, () -> {
            fill(level, pillar.offset(-16, -1, -16), pillar.offset(16, -1, 16), Blocks.STONE);
            fill(level, pillar, pillar.above(2), Blocks.STONE);
            player.snapTo(Vec3.atBottomCenterOf(pillar.above(3)), 0, 0);
            Catcher catcher = BinderModule.CATCHER.create(level, EntitySpawnReason.COMMAND);
            catcher.setBeastLevel(3);
            catcher.setHealth(20);
            // Right below, where he could neither slap nor throw.
            catcher.snapTo(Vec3.atBottomCenterOf(pillar.south(2)), 180, 0);
            level.addFreshEntity(catcher);
            catcher.setTarget(player);
            helper.startSequence().thenExecuteAfter(300, () -> {
                helper.assertTrue(player.getHealth() < player.getMaxHealth(), "His chain should have hit the player");
                helper.assertValueEqual(catcher.getHealth(), 20F, "health of the Catcher, who should not go away to heal");
                Fixtures.leave(player);
                clear(level, pillar);
                helper.succeed();
            });
        });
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
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of the player, hit by " + player.getLastDamageSource()
                    + " with him " + binder.distanceTo(player) + " away");
            helper.assertValueEqual(binder.getHealth(), binder.getMaxHealth(), "health of the Keymaster");
        });
    }

    /**
     * New terrain is made on other threads. One that asks the real world for a block there waits for the server, and the
     * server for it. So this does everything with each creature that a camp or a hall does.
     */
    @GameTest
    public void creaturesAskTheWorldForNothingWhileItIsMade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(Fixtures.middleBlock());
        DifficultyInstance difficulty = level.getCurrentDifficultyAt(pos);
        // Land that is being made has chance of its own, and that of the world belongs to the server's thread.
        RandomSource chance = RandomSource.create();
        var land = (ServerLevelAccessor) Proxy.newProxyInstance(ServerLevelAccessor.class.getClassLoader(), new Class<?>[] {ServerLevelAccessor.class},
                (proxy, method, args) -> method.getName().equals("getRandom") ? chance : method.invoke(level, args));
        List<EntityType<? extends Fighter>> types = new ArrayList<>(List.of(BinderModule.CATCHER, BinderModule.GUARD,
                BinderModule.SCRIBE, BinderModule.KEYMASTER));
        BeastTypes.all().forEach(type -> types.add(type.entity()));
        for (EntityType<? extends Fighter> type : types) {
            // The server's own thread waits here meanwhile, so it can't answer.
            boolean done = CompletableFuture.supplyAsync(() -> {
                Fighter mob = type.create(level, EntitySpawnReason.STRUCTURE);
                mob.setBeastLevel(2);
                mob.snapTo(Vec3.atBottomCenterOf(pos), 90, 0);
                mob.finalizeSpawn(land, difficulty, EntitySpawnReason.REINFORCEMENT, null);
                mob.setPersistenceRequired();
                mob.setHomeTo(pos, 14);
                if (mob instanceof BeastEntity beast) {
                    beast.shutIn(pos);
                }
                // The game does this as soon as it is added.
                return mob.save(TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess()));
            }).completeOnTimeout(false, 5, TimeUnit.SECONDS).join();
            helper.assertTrue(done, type + " would freeze the game in new terrain");
        }
        helper.succeed();
    }

    /** The data of a structure is only read when a world starts, and a mistake in it leaves the structure out. */
    @GameTest
    public void campAndHoldArePartOfTheWorld(GameTestHelper helper) {
        var structures = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var sets = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        for (String place : List.of("binder_camp", "keymaster_hold")) {
            helper.assertTrue(structures.containsKey(Spellbeasts.id(place)), place + " is missing");
            helper.assertTrue(structures.getValue(Spellbeasts.id(place)).biomes().size() > 0, place + " has no biomes");
            helper.assertTrue(sets.containsKey(Spellbeasts.id(place + "s")), "Nothing places " + place);
        }
        helper.succeed();
    }

    // Drops

    /** A player kills many of them. Checks how often this item dropped. */
    static void drops(GameTestHelper helper, EntityType<? extends Binder> type, Item item, int least, int most) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        drops(helper, type, player.damageSources().playerAttack(player), item, least, most);
        Fixtures.leave(player);
    }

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
        drops(helper, BinderModule.CATCHER, Items.IRON_CHAIN, 20, 60);
    }

    @GameTest
    public void lootingGivesMoreChains(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        // Up to 3 more each, 100 in all on average.
        drops(helper, BinderModule.CATCHER, player.damageSources().playerAttack(player), Items.IRON_CHAIN, 70, 200);
        Fixtures.leave(player);
    }

    @GameTest
    public void guardsDropIron(GameTestHelper helper) {
        // 0 or 1 each.
        drops(helper, BinderModule.GUARD, Items.IRON_INGOT, 8, 32);
    }

    @GameTest
    public void scribesDropInk(GameTestHelper helper) {
        drops(helper, BinderModule.SCRIBE, Items.INK_SAC, 20, 60);
    }

    @GameTest
    public void bindersDropRuneFragments(GameTestHelper helper) {
        // 1 or 2 each.
        drops(helper, BinderModule.SCRIBE, RuneItems.FRAGMENT, 45, 75);
    }

    @GameTest
    public void bindersDropNothingWithoutAFight(GameTestHelper helper) {
        drops(helper, BinderModule.CATCHER, helper.getLevel().damageSources().lava(), RuneItems.FRAGMENT, 0, 0);
    }

    /** They leave everyone alone, but whoever hits one has the whole camp to deal with. */
    @GameTest(maxTicks = 200)
    public void bindersOnlyFightWhoeverHitsOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos camp = new BlockPos(38008, 80, 8);
        load(level, camp, true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        List<Binder> binders = new ArrayList<>();
        helper.runAfterDelay(LOADING, () -> {
            fill(level, camp.offset(-8, -1, -8), camp.offset(8, -1, 8), Blocks.STONE);
            for (EntityType<? extends Binder> type : List.of(BinderModule.CATCHER, BinderModule.GUARD, BinderModule.SCRIBE)) {
                Binder binder = type.create(level, EntitySpawnReason.STRUCTURE);
                binder.setBeastLevel(3);
                binder.snapTo(Vec3.atBottomCenterOf(camp.offset(binders.size() * 3 - 3, 0, 0)), 0, 0);
                binder.setHomeTo(camp, 18);
                level.addFreshEntity(binder);
                binders.add(binder);
            }
            player.snapTo(Vec3.atBottomCenterOf(camp.south(4)), 180, 0);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4));
        });
        helper.runAfterDelay(LOADING + 60, () -> {
            binders.forEach(binder -> helper.assertTrue(binder.getTarget() == null, binder + " should leave the player alone"));
            BinderTests.hit(player, binders.getFirst());
        });
        helper.runAfterDelay(LOADING + 75, () -> {
            binders.forEach(binder -> helper.assertTrue(binder.getTarget() == player, binder + " should help"));
            // Further from home than they go, however near the player is.
            fill(level, camp.offset(-8, -1, 42), camp.offset(8, -1, 50), Blocks.STONE);
            binders.forEach(binder -> binder.snapTo(Vec3.atBottomCenterOf(camp.south(43)), 0, 0));
            player.snapTo(Vec3.atBottomCenterOf(camp.south(47)), 180, 0);
        });
        helper.runAfterDelay(LOADING + 85, () -> {
            binders.forEach(binder -> helper.assertTrue(binder.getTarget() == null, binder + " should give up so far from home"));
            Fixtures.leave(player);
            binders.forEach(Entity::discard);
            clear(level, camp);
            helper.succeed();
        });
    }
}
