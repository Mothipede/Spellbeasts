package dev.spellbeasts.boss;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Fortress;
import dev.spellbeasts.binder.FortressKeymaster;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What all bosses share: waking, phases, falling asleep again, and never being lost, doubled or stuck. */
public final class BossTests {
    /** Room for any arena. */
    public static final String STRUCTURE = "spellbeasts_test:boss_arena";
    public static final int WAKING = Boss.PHASE_CHANGE.length() + 2;

    @GameTest(structure = STRUCTURE)
    public void onlyItsKeyWakesIt(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(Items.STICK));
        lectern.use(player, Essence.of(EmberwolfModule.TYPE, 64));
        helper.assertTrue(lectern.boss() == null, "Neither a stick nor essence wakes it for the first time");
        helper.assertTrue(isDoorOpen(lectern), "The door is open while it sleeps");
        // The door shuts where the player stands.
        Vec3 doorway = lectern.arena().standAt(0, 1, TestBoss.RADIUS + 1);
        player.snapTo(doorway);
        ItemStack key = new ItemStack(TestBoss.TYPE.key());
        lectern.use(player, key);
        helper.assertTrue(lectern.boss() != null && key.getCount() == 1, "The key wakes it and isn't used up");
        helper.assertFalse(isDoorOpen(lectern), "The door shuts");
        helper.assertTrue(lectern.arena().contains(player.position()), "Nobody is left in the doorway");
        lectern.use(player, key);
        helper.assertValueEqual(bosses(helper.getLevel(), lectern), 1, "bosses");
        finish(helper, player);
    }

    /** Or whoever dies in the fight and loses the key could never come back. */
    @GameTest(structure = STRUCTURE)
    public void needsItsKeyOnlyOnce(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        Boss first = wake(lectern, player);
        first.discard();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(lectern.boss() == null && !isBeaten(lectern), "It sleeps again, and nobody has beaten it");
            lectern.use(player, ItemStack.EMPTY);
            helper.assertTrue(lectern.boss() != null && lectern.boss() != first, "Now it wakes without the key");
            leave(player, lectern);
            helper.succeed();
        });
    }

    @GameTest
    public void keysDoNotBurn(GameTestHelper helper) {
        for (BossType<?> type : BossType.all()) {
            // The last boss has none of its own.
            helper.assertFalse(type.key() != null && new ItemStack(type.key()).canBeHurtBy(helper.getLevel().damageSources().lava()),
                    "Lava burns the key of " + type.id());
        }
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 400)
    public void threePhasesAndAnEnd(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        ItemStack key = new ItemStack(TestBoss.TYPE.key());
        player.getInventory().setItem(10, key);
        lectern.use(player, key);
        TestBoss boss = (TestBoss) lectern.boss();
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        hit(boss, player, 10000);
        helper.assertValueEqual(boss.getHealth(), 90F, "health after a blow while it wakes");
        helper.startSequence()
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(boss.phase(), 1, "phase once awake");
                    hit(boss, player, 10000);
                    helper.assertValueEqual(boss.getHealth(), 60F, "health at the end of phase 1");
                    helper.assertTrue(boss.currentAttack() == Boss.PHASE_CHANGE, "The change begins");
                    boss.damageCooldownTime = 0;
                    hit(boss, player, 10000);
                    helper.assertValueEqual(boss.getHealth(), 60F, "health during the change");
                    helper.assertFalse(boss.open(100), "It can't be opened during the change");
                })
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(boss.phase(), 2, "phase");
                    hit(boss, player, 10000);
                    helper.assertValueEqual(boss.getHealth(), 30F, "health at the end of phase 2");
                })
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    BeastItems.heat(sword, helper.getLevel());
                    hit(boss, player, 10000);
                    helper.assertTrue(boss.isDeadOrDying(), "Phase 3 is the last");
                    helper.assertValueEqual(boss.phases, List.of(1, 2, 3), "phases");
                    helper.assertTrue(isBeaten(lectern) && isDoorOpen(lectern), "The lectern remembers, and the door opens");
                    helper.assertTrue(key.hasFoil(), "The key glows");
                    helper.assertTrue(Fixtures.has(player, "respect_your_elders"), "Advancement");
                    helper.assertValueEqual(BeastItems.level(sword, EmberwolfModule.TYPE.id()), 7, "level in the hot sword");
                    helper.assertTrue(BeastItems.get(sword, EmberwolfModule.TYPE.id()).elder(), "It is the Elder");
                    helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 16, "essence");
                    // Once more, without the key.
                    lectern.use(player, key);
                    helper.assertTrue(lectern.boss() == null, "The key is not enough after it has been beaten");
                    ItemStack essence = Essence.of(EmberwolfModule.TYPE, 10);
                    lectern.use(player, essence);
                    helper.assertValueEqual(essence.getCount(), 2, "essence left");
                    helper.assertTrue(lectern.boss() != null && lectern.boss() != boss, "Essence wakes it again");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(boss.isRemoved(), "The dead one is gone after its animation");
                    helper.assertValueEqual(bosses(helper.getLevel(), lectern), 1, "bosses");
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 400)
    public void sleepsWhenEveryoneIsDead(GameTestHelper helper) {
        sleepsAfter(helper, player -> player.hurtServer(player.level(), player.damageSources().genericKill(), 10000));
    }

    @GameTest(structure = STRUCTURE, maxTicks = 400)
    public void sleepsWhenEveryoneHasLeft(GameTestHelper helper) {
        sleepsAfter(helper, player -> player.snapTo(player.position().add(0, 20, 0)));
    }

    @GameTest(structure = STRUCTURE, maxTicks = 400)
    public void sleepsWhenEveryoneLoggedOut(GameTestHelper helper) {
        sleepsAfter(helper, Fixtures::leave);
    }

    private static void sleepsAfter(GameTestHelper helper, Consumer<ServerPlayer> goes) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        Boss boss = lectern.boss();
        helper.startSequence()
                .thenIdle(WAKING)
                .thenExecute(() -> goes.accept(player))
                .thenIdle(ArenaLecternBlockEntity.RESET_AFTER - 10)
                .thenExecute(() -> helper.assertTrue(lectern.boss() == boss && !boss.isRemoved(), "It waits a while for someone to come back"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(lectern.boss() == null && boss.isRemoved(), "It sleeps again");
                    helper.assertTrue(isDoorOpen(lectern) && !isBeaten(lectern), "The door is open and nothing was won");
                    helper.assertValueEqual(bosses(helper.getLevel(), lectern), 0, "bosses");
                    if (!player.hasDisconnected()) {
                        Fixtures.leave(player);
                    }
                })
                .thenSucceed();
    }

    /** The game gives nothing more than 1024 health. What a boss should have beyond that makes it take less instead. */
    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void healthBeyondTheLimitCountsToo(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, NineSwordsModule.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        Boss boss = wake(lectern, player);
        helper.startSequence()
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    float before = boss.getHealth();
                    double wanted = boss.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
                    helper.assertTrue(wanted > before, "This test needs a boss with more health than the game allows");
                    hit(boss, player, 100);
                    helper.assertTrue(Math.abs(before - boss.getHealth() - 100 * 0.4 * before / wanted) < 0.1, "It lost " + (before - boss.getHealth()));
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 500)
    public void twoPlayers(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer first = playerIn(helper, lectern);
        ServerPlayer second = playerIn(helper, lectern);
        lectern.use(first, new ItemStack(TestBoss.TYPE.key()));
        TestBoss boss = (TestBoss) lectern.boss();
        helper.startSequence()
                .thenIdle(WAKING + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(boss.getMaxHealth(), 135F, "health against two");
                    helper.assertValueEqual(boss.getHealth(), 135F, "it starts with all of it");
                    first.hurtServer(first.level(), first.damageSources().genericKill(), 10000);
                })
                .thenIdle(ArenaLecternBlockEntity.RESET_AFTER + 40)
                .thenExecute(() -> {
                    helper.assertTrue(lectern.boss() == boss, "The fight goes on while one is alive");
                    helper.assertTrue(boss.getTarget() == second, "It turns to the one who is left");
                    helper.assertTrue(boss.done.size() > 3, "It keeps attacking");
                    for (int i = 2; i < boss.done.size(); i++) {
                        helper.assertFalse(boss.done.get(i) == boss.done.get(i - 1) && boss.done.get(i) == boss.done.get(i - 2),
                                "The same attack three times in a row");
                    }
                    Fixtures.leave(first);
                    leave(second, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void nothingMovesItOut(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        TestBoss boss = (TestBoss) lectern.boss();
        // So that it moves for no other reason.
        boss.options = List.of();
        Vec3 before = boss.position();
        boss.push(3, 1, 0);
        boss.knockback(3, 1, 0, player.damageSources().playerAttack(player), 1);
        helper.assertTrue(boss.getDeltaMovement().horizontalDistance() < 0.01, "Neither a push nor a blow moves it");
        helper.assertFalse(boss.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 3)), "Effects do nothing");
        Arena arena = lectern.arena();
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(boss.position().distanceTo(before) < 0.5, "It stays where it was");
                    boss.setPos(arena.standAt(0, -4, 0));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(arena.contains(boss.position()), "It comes back from a hole");
                    boss.setPos(arena.standAt(TestBoss.RADIUS + 8, 1, 0));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(arena.contains(boss.position()), "It comes back from outside");
                    // Head and shoulders in the wall, its middle still inside.
                    boss.setPos(arena.standAt(TestBoss.RADIUS, 1, 0).add(0.45, 0, 0));
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertFalse(boss.isInWall(), "It comes out of a wall");
                    helper.assertValueEqual(boss.getHealth(), boss.getMaxHealth(), "health after all that");
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE)
    public void blocksAreSafeWhileItIsAwake(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        Arena arena = lectern.arena();
        ServerPlayer player = playerIn(helper, lectern);
        BlockPos floor = arena.at(2, 0, 2);
        BlockPos hole = arena.at(-2, 0, 2);
        BlockPos dirt = arena.at(3, 1, 3);
        helper.assertTrue(player.gameMode.destroyBlock(hole), "While it sleeps, blocks can be broken");
        level.setBlockAndUpdate(dirt, Blocks.DIRT.defaultBlockState());
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        helper.assertTrue(level.getBlockState(hole).is(Blocks.STONE), "The hole is mended before the fight");
        helper.assertTrue(level.getBlockState(dirt).isAir(), "What didn't belong is gone");
        helper.assertValueEqual(Fixtures.count(helper, Items.DIRT), 1, "dirt that dropped");
        helper.assertFalse(player.gameMode.destroyBlock(floor), "While it is awake, they can't");
        helper.assertTrue(level.getBlockState(floor).is(Blocks.STONE), "The floor is still there");
        ItemStack cobble = Fixtures.hold(player, Items.COBBLESTONE);
        player.gameMode.useItemOn(player, level, cobble, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false));
        helper.assertTrue(level.getBlockState(floor.above()).isAir() && cobble.getCount() == 1, "Nothing can be placed");
        // The switches of a trick work, whatever is in the hand.
        BlockPos lever = floor.above();
        level.setBlockAndUpdate(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        BlockHitResult onLever = new BlockHitResult(Vec3.atCenterOf(lever), Direction.UP, lever, false);
        player.gameMode.useItemOn(player, level, cobble, InteractionHand.MAIN_HAND, onLever);
        helper.assertTrue(level.getBlockState(lever).getValue(LeverBlock.POWERED), "A lever can be pulled");
        // A sneaking player's game asks for the other hand too, and that must not push it back.
        player.gameMode.useItemOn(player, level, player.getOffhandItem(), InteractionHand.OFF_HAND, onLever);
        helper.assertTrue(level.getBlockState(lever).getValue(LeverBlock.POWERED), "One click pulls it once");
        // A bell ignores a click on its top, and then the game would place the block.
        level.setBlockAndUpdate(lever, Blocks.BELL.defaultBlockState());
        player.gameMode.useItemOn(player, level, cobble, InteractionHand.MAIN_HAND, onLever);
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, level, cobble, InteractionHand.MAIN_HAND, onLever);
        helper.assertTrue(level.getBlockState(lever.above()).isAir() && cobble.getCount() == 1, "Nothing is placed on a switch");
        finish(helper, player);
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void cannotBeHurtFromOutside(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        Boss boss = lectern.boss();
        helper.runAfterDelay(WAKING, () -> {
            player.snapTo(lectern.arena().standAt(0, 1, TestBoss.RADIUS + 3));
            hit(boss, player, 10);
            helper.assertValueEqual(boss.getHealth(), 90F, "health after a hit from outside");
            player.snapTo(lectern.arena().standAt(0, 1, 3));
            hit(boss, player, 10);
            helper.assertValueEqual(boss.getHealth(), 80F, "health after a hit from inside");
            finish(helper, player);
        });
    }

    @GameTest(structure = STRUCTURE)
    public void standsBehindItsDoorway(GameTestHelper helper) {
        for (Direction door : Direction.Plane.HORIZONTAL) {
            Arena arena = new Arena(TestBoss.TYPE, helper.absolutePos(new BlockPos(16, 3, 16)), door);
            BlockPos front = arena.at(0, 1, TestBoss.RADIUS + 2);
            helper.assertValueEqual(Arena.behind(TestBoss.TYPE, front, door.getOpposite()), arena, "the arena behind its doorway");
            arena.build(helper.getLevel(), arena.bounds());
            BlockPos inTheDoor = front.relative(door.getOpposite());
            helper.assertTrue(helper.getLevel().getBlockState(inTheDoor).isAir(), "The doorway is right behind that block");
            helper.assertFalse(helper.getLevel().getBlockState(inTheDoor.below()).isAir(), "It has a floor");
        }
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE)
    public void elderIsFoundWhereItWorks(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        ItemStack sword = ExtendedFixtures.with(Items.IRON_SWORD, EmberwolfModule.TYPE, BoundBeast.MAX_LEVEL);
        player.setItemInHand(InteractionHand.OFF_HAND, sword);
        helper.assertFalse(Elders.has(player, TestBoss.TYPE), "A level VII beast is no Elder");
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        BeastItems.bind(helmet, new BoundBeast(EmberwolfModule.TYPE.id(), BoundBeast.MAX_LEVEL, true));
        player.getInventory().setItem(20, helmet);
        helper.assertFalse(Elders.has(player, TestBoss.TYPE), "In the pack it does nothing");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertTrue(Elders.has(player, TestBoss.TYPE), "Worn, it works");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, helmet);
        helper.assertTrue(Elders.has(player, TestBoss.TYPE), "In the other hand, too");
        helper.assertTrue(Elders.tryUse(player, TestBoss.TYPE, 5), "Its power is ready");
        helper.assertFalse(Elders.tryUse(player, TestBoss.TYPE, 5), "Now it rests");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(Elders.tryUse(player, TestBoss.TYPE, 5), "Ready again after the pause");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void shieldStopsOneBlow(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        TestBoss boss = (TestBoss) lectern.boss();
        boss.options = List.of();
        ItemStack shield = Fixtures.hold(player, Items.SHIELD);
        helper.startSequence()
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    // Beside the lectern, looking at the boss.
                    boss.setPos(lectern.arena().standAt(2, 1, -3));
                    player.snapTo(lectern.arena().standAt(2, 1, 1), 180, 0);
                    player.startUsingItem(InteractionHand.MAIN_HAND);
                    Fixtures.tick(player, 10);
                    helper.assertTrue(player.isBlocking(), "The shield is up");
                    boss.setTarget(player);
                    Poses.attack(boss, TestBoss.POKE);
                })
                .thenIdle(TestBoss.POKE.length() + 2)
                .thenExecute(() -> {
                    helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health behind the shield");
                    helper.assertTrue(player.getCooldowns().isOnCooldown(shield) && !player.isBlocking(), "The blow knocks it down");
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 400)
    public void latePowerBringsTheElderToo(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        TestBoss boss = wake(lectern, player);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        helper.startSequence()
                .thenIdle(WAKING)
                .thenExecute(() -> hit(boss, player, 10000))
                .thenIdle(WAKING)
                .thenExecute(() -> hit(boss, player, 10000))
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    BeastItems.heat(sword, helper.getLevel());
                    hit(boss, player, 1);
                    boss.damageCooldownTime = 0;
                    // Some powers strike a moment after the blow, when the player may hold something else.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                    player.getInventory().setItem(20, sword);
                    PowerDamage.hurt(player, boss, 10000);
                    helper.assertTrue(boss.isDeadOrDying(), "The power kills it");
                    BoundBeast elder = BeastItems.get(sword, EmberwolfModule.TYPE.id());
                    helper.assertTrue(elder != null && elder.elder(), "The sword in the pack holds the Elder");
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void fullSwordIsAnnouncedInTime(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        TestBoss boss = wake(lectern, player);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        for (BeastType<?> type : BeastTypes.all()) {
            if (type != TestBoss.TYPE.beast() && BeastItems.freePlaces(sword) > 0) {
                BeastItems.put(sword, new BoundBeast(type, 1));
            }
        }
        helper.startSequence()
                .thenIdle(WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(BeastItems.freePlaces(sword), 0, "free places");
                    hit(boss, player, 1);
                    helper.assertTrue(Fixtures.messages(player).contains(Component.translatable("spellbeasts.bind.full", sword.getHoverName())),
                            "The first blow says that there is no room for the Elder");
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest(structure = STRUCTURE)
    public void insideReachesToTheBars(GameTestHelper helper) {
        Arena arena = arena(helper, TestBoss.TYPE).arena();
        Vec3 door = arena.standAt(0, 1, TestBoss.RADIUS + 1);
        // The bars are 2 pixels thick, a player is 0.6 wide.
        helper.assertTrue(arena.contains(door.add(0, 0, -0.0625 - 0.3)), "Pressed against the bars from inside");
        helper.assertFalse(arena.contains(door.add(0, 0, 0.0625 + 0.3)), "Pressed against them from outside");
        helper.assertTrue(arena.contains(arena.standAt(TestBoss.RADIUS, 1, TestBoss.RADIUS).add(0.2, 0, 0.2)), "In a corner");
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE)
    public void doorwayKeepsWhatPlayersPutThere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        BlockPos doorway = lectern.arena().at(0, 1, TestBoss.RADIUS + 1);
        for (Block block : List.of(Blocks.IRON_BARS, Blocks.CHEST)) {
            level.setBlockAndUpdate(doorway, block.defaultBlockState());
            ArenaLecternBlockEntity again = reloaded(lectern);
            ArenaLecternBlockEntity.serverTick(level, lectern.getBlockPos(), lectern.getBlockState(), again);
            helper.assertTrue(level.getBlockState(doorway).is(block), "Loading the arena leaves alone what a player put in the doorway");
        }
        ServerPlayer player = playerIn(helper, lectern);
        wake(lectern, player);
        helper.assertTrue(level.getBlockState(doorway).is(Blocks.IRON_BARS), "The bars take its place");
        helper.assertValueEqual(Fixtures.count(helper, Items.CHEST), 1, "chests that dropped");
        leave(player, lectern);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE)
    public void boatsAreNoWayUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        Boat inside = boat(level, lectern.arena().standAt(2, 1, 2));
        Boat onTop = boat(level, lectern.arena().standAt(2, 1, 2).add(0, 0.6, 0));
        Boat outside = boat(level, lectern.arena().standAt(0, 1, TestBoss.RADIUS + 4));
        ServerPlayer player = playerIn(helper, lectern);
        wake(lectern, player);
        helper.assertTrue(inside.isRemoved() && onTop.isRemoved() && !outside.isRemoved(), "Those inside break, and only those");
        helper.assertValueEqual(Fixtures.count(helper, Items.OAK_BOAT), 2, "boats that dropped");
        ItemStack another = Fixtures.hold(player, Items.OAK_BOAT);
        player.snapTo(player.getX(), player.getY(), player.getZ(), 0, 90);
        player.gameMode.useItem(player, level, another, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(another.getCount(), 1, "boats in the hand after trying to place one");
        outside.discard();
        leave(player, lectern);
        helper.succeed();
    }

    private static Boat boat(ServerLevel level, Vec3 at) {
        Boat boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
        boat.snapTo(at);
        level.addFreshEntity(boat);
        return boat;
    }

    @GameTest(structure = STRUCTURE)
    public void noWaterThroughTheBars(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer inside = playerIn(helper, lectern);
        ServerPlayer outside = playerIn(helper, lectern);
        Vec3 before = lectern.arena().standAt(0, 1, TestBoss.RADIUS + 3);
        // The door is in the south, so the way in is to the north.
        outside.snapTo(before.x, before.y, before.z, 180, 0);
        BlockPos bars = lectern.arena().at(0, 2, TestBoss.RADIUS + 1);
        level.setBlockAndUpdate(bars, Blocks.IRON_BARS.defaultBlockState());
        emptyBucket(outside);
        helper.assertTrue(level.getBlockState(bars).getValue(IronBarsBlock.WATERLOGGED), "Bars take water anywhere else");
        level.setBlockAndUpdate(bars, Blocks.AIR.defaultBlockState());
        Boss boss = wake(lectern, inside);
        emptyBucket(outside);
        helper.assertFalse(level.getBlockState(bars).getValue(IronBarsBlock.WATERLOGGED), "Not those of an arena");
        helper.assertFalse(boss.isPushedByFluid(), "And water wouldn't carry it away");
        Fixtures.leave(outside);
        leave(inside, lectern);
        helper.succeed();
    }

    private static void emptyBucket(ServerPlayer player) {
        ItemStack bucket = Fixtures.hold(player, Items.WATER_BUCKET);
        player.gameMode.useItem(player, player.level(), bucket, InteractionHand.MAIN_HAND);
    }

    @GameTest(structure = STRUCTURE)
    public void friendAtTheDoorStaysOutside(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        ServerPlayer friend = playerIn(helper, lectern);
        // So near that they touch the doorway.
        Vec3 place = lectern.arena().standAt(0, 1, TestBoss.RADIUS + 2).add(0, 0, -0.35);
        friend.snapTo(place);
        wake(lectern, player);
        helper.assertValueEqual(friend.position(), place, "place of the friend");
        Fixtures.leave(friend);
        leave(player, lectern);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE)
    public void ownsItsWallsAndNotTheCornersOfARoundRoom(GameTestHelper helper) {
        for (Direction door : Direction.Plane.HORIZONTAL) {
            Arena round = new Arena(GrandmotherShellModule.TYPE, helper.absolutePos(new BlockPos(16, 3, 16)), door);
            int wall = GrandmotherShellModule.TYPE.arena().radius + 1;
            helper.assertTrue(round.owns(round.at(0, 0, 0)) && round.owns(round.at(wall, 1, 0)) && round.owns(round.at(0, 1, wall)),
                    "Floor, wall and doorway");
            helper.assertFalse(round.owns(round.at(wall, 1, wall)), "The corner outside");
            helper.assertFalse(round.owns(round.at(0, 1, wall + 1)), "The place in front of the door");
        }
        helper.succeed();
    }

    @GameTest
    public void keymasterHasItsKey(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        for (BossType<?> type : List.of(OldCinderModule.TYPE, LongThunderModule.TYPE, GrandmotherShellModule.TYPE, TheQuietOneModule.TYPE,
                FatherFathomModule.TYPE, NineSwordsModule.TYPE, SlowWinterModule.TYPE)) {
            Keymaster keymaster = BinderModule.KEYMASTER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
            keymaster.snapTo(helper.absoluteVec(Fixtures.MIDDLE));
            ((FortressKeymaster) keymaster).setFortress(Fortress.valueOf(type.id().getPath().toUpperCase(Locale.ROOT)));
            helper.getLevel().addFreshEntity(keymaster);
            keymaster.hurtServer(helper.getLevel(), Fixtures.deadlyBlow(player), Float.MAX_VALUE);
            helper.assertValueEqual(Fixtures.count(helper, type.key()), 1, "keys of " + type.id());
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE)
    public void explosionsSpareTheArena(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        wake(lectern, player);
        player.snapTo(player.position().add(0, 30, 0));
        Vec3 floor = lectern.arena().standAt(2, 1, 0);
        level.explode(null, floor.x, floor.y, floor.z, 4, true, Level.ExplosionInteraction.BLOCK);
        BlockPos below = lectern.arena().at(2, 0, 0);
        helper.assertTrue(level.getBlockState(below).is(Blocks.STONE) && level.getBlockState(below.above()).isAir(), "Neither a hole nor fire");
        leave(player, lectern);
        ArenaLecternBlockEntity.serverTick(level, lectern.getBlockPos(), lectern.getBlockState(), lectern);
        level.explode(null, floor.x, floor.y, floor.z, 4, false, Level.ExplosionInteraction.BLOCK);
        helper.assertTrue(level.getBlockState(below).isAir(), "While it sleeps, they work as everywhere");
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void nobodyElseWinsTheFight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        // Watches through the bars.
        ServerPlayer watcher = playerIn(helper, lectern);
        watcher.snapTo(lectern.arena().standAt(0, 1, TestBoss.RADIUS + 3));
        TestBoss boss = wake(lectern, player);
        IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        golem.snapTo(lectern.arena().standAt(3, 1, 0));
        level.addFreshEntity(golem);
        helper.startSequence()
                .thenIdle(WAKING + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(boss.getMaxHealth(), 90F, "health with a watcher outside");
                    boss.hurtServer(level, level.damageSources().mobAttack(golem), 20);
                    helper.assertValueEqual(boss.getHealth(), 90F, "health after a blow from a golem");
                    golem.discard();
                    // A rod pulls anything else.
                    Vec3 before = boss.getDeltaMovement();
                    ItemStack rod = Fixtures.hold(player, Items.FISHING_ROD);
                    FishingHook hook = new FishingHook(player, level, 0, 0);
                    hook.setPos(boss.getX(), boss.getY(0.5), boss.getZ() + 2);
                    hook.setDeltaMovement(0, 0, -1);
                    level.addFreshEntity(hook);
                    hook.tick();
                    hook.tick();
                    helper.assertTrue(hook.getHookedIn() == boss, "The hook holds it");
                    hook.retrieve(rod);
                    helper.assertValueEqual(boss.getDeltaMovement(), before, "movement after a pull with a rod");
                    Fixtures.leave(watcher);
                    leave(player, lectern);
                })
                .thenSucceed();
    }

    @GameTest
    public void isKnownAsABoss(GameTestHelper helper) {
        for (BossType<?> type : BossType.all()) {
            helper.assertFalse(Targets.canControl(type.entity().create(helper.getLevel(), EntitySpawnReason.LOAD)),
                    type.id() + " must be in the tag c:bosses, or powers could freeze or rob it");
        }
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, environment = "spellbeasts_test:peaceful")
    public void sleepsInPeaceful(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        ItemStack key = new ItemStack(TestBoss.TYPE.key());
        lectern.use(player, key);
        helper.assertTrue(lectern.boss() == null && isDoorOpen(lectern), "It doesn't wake in Peaceful");
        var server = helper.getLevel().getServer();
        server.setDifficulty(Difficulty.NORMAL, true);
        lectern.use(player, key);
        Boss boss = lectern.boss();
        helper.assertTrue(boss != null, "It wakes in Normal");
        server.setDifficulty(Difficulty.PEACEFUL, true);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(lectern.boss() == null && boss.isRemoved() && isDoorOpen(lectern), "Peaceful sends it back to sleep");
            finish(helper, player);
        });
    }

    /** Far away from the other tests, because the game keeps their chunks loaded. */
    @GameTest(structure = STRUCTURE, maxTicks = 1200)
    public void chunkUnloadsInMidFight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(3000, 0, 3000);
        Arena arena = new Arena(TestBoss.TYPE, far, Direction.SOUTH);
        ChunkPos chunk = ChunkPos.containing(far);
        setForced(level, chunk, true);
        arena.build(level, arena.bounds());
        ArenaLecternBlockEntity lectern = (ArenaLecternBlockEntity) level.getBlockEntity(far);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        Boss boss = lectern.boss();
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(lectern.boss() == boss && !boss.isRemoved(), "The fight is on");
                    Fixtures.leave(player);
                    setForced(level, chunk, false);
                })
                // The chunk stays in memory for a while after nothing needs it any more.
                // The boss may stand in another chunk than the lectern, and that one may go a little later.
                .thenWaitUntil(() -> helper.assertTrue(lectern.isRemoved() && boss.isRemoved(), "Lectern or boss is still loaded"))
                .thenExecute(() -> {
                    setForced(level, chunk, true);
                    ArenaLecternBlockEntity again = (ArenaLecternBlockEntity) level.getBlockEntity(far);
                    helper.assertTrue(again != lectern, "The lectern was loaded anew");
                    // The door may have been saved open or shut, depending on what was unloaded first. Test the worse one.
                    again.arena().setDoor(level, true);
                    helper.assertFalse(isDoorOpen(again), "The door is shut");
                })
                // It may take a moment until the loaded chunk moves again.
                .thenWaitUntil(() -> helper.assertTrue(isDoorOpen((ArenaLecternBlockEntity) level.getBlockEntity(far)), "The door is still shut"))
                .thenExecute(() -> {
                    ArenaLecternBlockEntity again = (ArenaLecternBlockEntity) level.getBlockEntity(far);
                    helper.assertTrue(again.boss() == null, "It sleeps");
                    helper.assertValueEqual(bosses(level, again), 0, "bosses");
                    setForced(level, chunk, false);
                })
                .thenSucceed();
    }

    /** What a restart does: only what was saved is left. */
    @GameTest(structure = STRUCTURE)
    public void remembersOnlyItsKeyAndWhetherItWasBeaten(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = arena(helper, TestBoss.TYPE);
        ServerPlayer player = playerIn(helper, lectern);
        lectern.use(player, new ItemStack(TestBoss.TYPE.key()));
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        helper.assertFalse(lectern.boss().save(output), "The boss itself is never saved");
        helper.assertFalse(isBeaten(reloaded(lectern)), "Not beaten yet");
        helper.assertTrue(isUnlocked(reloaded(lectern)), "Its key was used");
        helper.assertTrue(reloaded(lectern).boss() == null, "A loaded lectern has no boss");
        lectern.onBeaten(helper.getLevel());
        helper.assertTrue(isBeaten(reloaded(lectern)), "Beaten");
        finish(helper, player);
    }

    private static ArenaLecternBlockEntity reloaded(ArenaLecternBlockEntity lectern) {
        var registries = lectern.getLevel().registryAccess();
        var again = (ArenaLecternBlockEntity) BlockEntity.loadStatic(lectern.getBlockPos(), lectern.getBlockState(),
                lectern.saveWithFullMetadata(registries), registries);
        again.setLevel(lectern.getLevel());
        return again;
    }

    // For the tests of each boss too

    /** Builds an arena in the middle of the test, with its door to the south. */
    public static ArenaLecternBlockEntity arena(GameTestHelper helper, BossType<?> type) {
        Arena arena = new Arena(type, helper.absolutePos(new BlockPos(16, 3, 16)), Direction.SOUTH);
        arena.build(helper.getLevel(), arena.bounds());
        return (ArenaLecternBlockEntity) helper.getLevel().getBlockEntity(arena.lectern());
    }

    /** A player between the lectern and the door. */
    public static ServerPlayer playerIn(GameTestHelper helper, ArenaLecternBlockEntity lectern) {
        ServerPlayer player = Fixtures.player(helper, Vec3.ZERO);
        player.snapTo(lectern.arena().standAt(0, 1, 3));
        return player;
    }

    public static void hit(Boss boss, ServerPlayer player, float damage) {
        boss.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    /** What it takes from a blow like this, without the pause that the game makes between two, and as if it had all its health. */
    public static float loss(Boss boss, ServerPlayer player, float damage) {
        boss.damageCooldownTime = 0;
        float before = boss.getHealth();
        hit(boss, player, damage);
        return Math.round((before - boss.getHealth()) / boss.partOfItsHealth() * 100) / 100F;
    }

    /** Ends the fight with the test, so that nothing of it is left for the next one. */
    public static void leave(ServerPlayer player, ArenaLecternBlockEntity lectern) {
        Fixtures.leave(player);
        if (lectern.boss() != null) {
            lectern.boss().discard();
        }
    }

    /** Wakes the boss of a new arena. It is still roaring for {@link #WAKING} ticks. */
    @SuppressWarnings("unchecked")
    public static <T extends Boss> T wake(ArenaLecternBlockEntity lectern, ServerPlayer player) {
        if (lectern.arena().boss().key() == null) {
            lectern.wakeBy(player);
        } else {
            lectern.use(player, new ItemStack(lectern.arena().boss().key()));
        }
        return (T) lectern.boss();
    }

    /** A key as it is after its Elder has been beaten. */
    public static ItemStack glowingKey(BossType<?> elder) {
        ItemStack key = new ItemStack(elder.key());
        ArenaLecternBlockEntity.glow(key);
        return key;
    }

    private static void finish(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }

    private static boolean isUnlocked(ArenaLecternBlockEntity lectern) {
        return hasSaved(lectern, "Unlocked");
    }

    public static boolean isBeaten(ArenaLecternBlockEntity lectern) {
        return hasSaved(lectern, "Beaten");
    }

    private static boolean hasSaved(ArenaLecternBlockEntity lectern, String what) {
        return lectern.saveWithFullMetadata(lectern.getLevel().registryAccess()).getBooleanOr(what, false);
    }

    public static boolean isDoorOpen(ArenaLecternBlockEntity lectern) {
        Arena arena = lectern.arena();
        boolean isOpen = true;
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 4; y++) {
                isOpen &= lectern.getLevel().getBlockState(arena.at(x, y, arena.boss().arena().radius + 1)).isAir();
            }
        }
        return isOpen;
    }

    private static int bosses(ServerLevel level, ArenaLecternBlockEntity lectern) {
        return level.getEntitiesOfClass(Boss.class, AABB.of(lectern.arena().bounds()), Entity::isAlive).size();
    }

    private static void setForced(ServerLevel level, ChunkPos middle, boolean forced) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setChunkForced(middle.x() + x, middle.z() + z, forced);
            }
        }
    }
}
