package dev.spellbeasts.test;

import static dev.spellbeasts.test.BinderTests.binder;
import static dev.spellbeasts.test.BinderTests.books;
import static dev.spellbeasts.test.BinderTests.hasBackOnce;
import static dev.spellbeasts.test.BinderTests.hit;
import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Fortress;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.Targets;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Keymaster, and above all that a beast he has pulled out always comes back, and only once. */
public final class KeymasterTests {
    private static final BoundBeast EMBERWOLF = new BoundBeast(EmberwolfModule.TYPE, 4);
    private static final BoundBeast ELDER = new BoundBeast(EmberwolfModule.TYPE.id(), 5, true);

    /** A fight in which he has just pulled a beast out of the player's sword. */
    private record Duel(GameTestHelper helper, Keymaster keymaster, ServerPlayer player, ItemStack sword, BeastEntity beast) {
        /** @param present the player, who may have died or left and come back since */
        private void end(ServerPlayer present) {
            helper.assertTrue(beast.isRemoved(), "The pulled beast should be gone");
            helper.assertFalse(keymaster.isWaiting(), "He should not wait any longer");
            keymaster.discard();
            Fixtures.leave(present);
            helper.succeed();
        }
    }

    private static Keymaster keymaster(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        Keymaster keymaster = binder(helper, BinderModule.KEYMASTER, at);
        keymaster.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(keymaster.blockPosition()),
                EntitySpawnReason.COMMAND, null);
        return keymaster;
    }

    private static <T extends Entity> List<T> near(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(3));
    }

    private static void duel(GameTestHelper helper, BoundBeast inSword, Consumer<Duel> then) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        BeastItems.put(sword, inSword);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        keymaster.setTarget(player);
        Poses.attack(keymaster, Keymaster.TURNKEY);
        helper.runAfterDelay(Keymaster.TURNKEY.windUp() + 2, () -> {
            helper.assertFalse(BeastItems.hasBeasts(sword), "The beast should be out of the sword");
            List<BeastEntity> beasts = near(helper, BeastEntity.class);
            helper.assertValueEqual(beasts.size(), 1, "pulled beasts");
            BeastEntity beast = beasts.getFirst();
            helper.assertFalse(beast.shouldBeSaved(), "It must not be saved, or there would be two");
            helper.assertTrue(keymaster.isWaiting(), "He should stand back");
            // So that it neither kills the player nor moves away.
            beast.setNoAi(true);
            then.accept(new Duel(helper, keymaster, player, sword, beast));
        });
    }

    /** Beats a champion with whatever the player holds. */
    private static void beat(ServerPlayer player, LivingEntity champion) {
        champion.hurtServer(player.level(), player.damageSources().playerAttack(player), 10000);
    }

    // Winning the beast back

    @GameTest(maxTicks = 200)
    public void beatenBeastJumpsBackIntoItsItem(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            hit(duel.player, duel.keymaster);
            helper.assertValueEqual(duel.keymaster.getHealth(), duel.keymaster.getMaxHealth(), "health of the one who waits");
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                helper.assertValueEqual(BeastItems.beasts(duel.sword), List.of(EMBERWOLF), "beasts in the sword");
                helper.assertTrue(books(duel.player).isEmpty(), "There must be no book as well");
                helper.assertTrue(duel.keymaster.isOpen(), "He should be open now");
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void elderComesOutStrongAndGoesBackAsItWas(GameTestHelper helper) {
        duel(helper, ELDER, duel -> {
            helper.assertValueEqual(duel.beast.beastLevel(), 7, "level of a pulled Elder");
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                helper.assertValueEqual(BeastItems.beasts(duel.sword), List.of(ELDER), "beasts in the sword");
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void onlyTheItemHurtsTheBeastFully(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            float full = duel.beast.getHealth();
            helper.assertTrue(Math.abs(full - duel.beast.getMaxHealth() * 0.6F) < 0.01F, "It should come out with 60 % of its health");
            duel.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            duel.player.setItemInHand(InteractionHand.OFF_HAND, duel.sword);
            hit(duel.player, duel.beast);
            float afterOther = duel.beast.getHealth();
            helper.runAfterDelay(25, () -> {
                duel.player.setItemInHand(InteractionHand.MAIN_HAND, duel.sword);
                hit(duel.player, duel.beast);
                float other = full - afterOther;
                float own = afterOther - duel.beast.getHealth();
                helper.assertTrue(other > 0 && own > 3.5F * other, "Its own item did " + own + ", another one " + other);
                beat(duel.player, duel.beast);
                helper.runAfterDelay(3, () -> duel.end(duel.player));
            });
        });
    }

    // Everything that can go wrong

    @GameTest(maxTicks = 200)
    public void chainedBookDoesNotCatchTheBeast(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.beast.setHealth(1);
            CaptureTests.throwBook(helper, duel.player, duel.beast);
            helper.assertTrue(duel.beast.isAlive() && books(duel.player).isEmpty(), "Caught, it would exist twice");
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                helper.assertValueEqual(BeastItems.beasts(duel.sword), List.of(EMBERWOLF), "beasts in the sword");
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void droppedItemMeansABook(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.player.drop(true);
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void thrownTridentGetsItsBeastBack(GameTestHelper helper) {
        duel(helper, ELDER, duel -> {
            duel.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // Any item can be thrown like this.
            ThrownTrident trident = new ThrownTrident(helper.getLevel(), duel.player, duel.sword);
            helper.getLevel().addFreshEntity(trident);
            duel.beast.hurtServer(helper.getLevel(), duel.player.damageSources().trident(trident, duel.player), 10000);
            helper.runAfterDelay(3, () -> {
                helper.assertValueEqual(BeastItems.beasts(trident.getWeaponItem()), List.of(ELDER), "beasts in the trident");
                helper.assertTrue(books(duel.player).isEmpty(), "There must be no book as well");
                trident.discard();
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void itemOnTheMousePointerGetsItsBeastBack(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            duel.player.containerMenu.setCarried(duel.sword);
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                helper.assertValueEqual(BeastItems.beasts(duel.sword), List.of(EMBERWOLF), "beasts in the sword");
                helper.assertTrue(books(duel.player).isEmpty(), "There must be no book as well");
                duel.player.containerMenu.setCarried(ItemStack.EMPTY);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void brokenItemMeansABook(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.sword.shrink(1);
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void itemFilledMeanwhileMeansABook(GameTestHelper helper) {
        duel(helper, ELDER, duel -> {
            // The same kind of beast again: putting the Elder on top would destroy this one.
            BeastItems.put(duel.sword, EMBERWOLF);
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                helper.assertValueEqual(BeastItems.beasts(duel.sword), List.of(EMBERWOLF), "beasts in the sword");
                hasBackOnce(helper, duel.player, ELDER);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void itemInOtherHandsGivesTheBeastToItsOwner(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            ServerPlayer friend = Fixtures.player(helper, MIDDLE.add(2, 0, 2));
            duel.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            friend.setItemInHand(InteractionHand.MAIN_HAND, duel.sword);
            beat(friend, duel.beast);
            helper.runAfterDelay(3, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                helper.assertFalse(BeastItems.hasBeasts(duel.sword), "The friend's sword should stay empty");
                helper.assertTrue(books(friend).isEmpty(), "The friend gets nothing");
                Fixtures.leave(friend);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void bookWaitsUntilThereIsRoom(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            for (int slot = 0; slot < duel.player.getInventory().getNonEquipmentItems().size(); slot++) {
                duel.player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
            beat(duel.player, duel.beast);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(books(duel.player).isEmpty(), "There is no room for it");
                helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_BOOK), 0, "books on the ground, where they could burn");
                duel.player.getInventory().setItem(20, ItemStack.EMPTY);
            });
            // It looks for room once a second.
            helper.runAfterDelay(30, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void playerWhoDiesGetsABook(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.player.kill(helper.getLevel());
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(books(duel.player).isEmpty(), "The dead get nothing yet");
                ServerPlayer back = helper.getLevel().getServer().getPlayerList()
                        .respawn(duel.player, false, Entity.RemovalReason.KILLED);
                hasBackOnce(helper, back, EMBERWOLF);
                duel.end(back);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void playerWhoLeavesFindsABookLater(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            Fixtures.leave(duel.player);
            helper.runAfterDelay(3, () -> {
                ServerPlayer back = Fixtures.player(helper, MIDDLE, duel.player.getGameProfile());
                hasBackOnce(helper, back, EMBERWOLF);
                duel.end(back);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void killCommandGivesTheBeastBack(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.keymaster.kill(helper.getLevel());
            helper.assertFalse(duel.keymaster.isAlive(), "The command should work at any time");
            hasBackOnce(helper, duel.player, EMBERWOLF);
            // His body is removed a second later. That must not give a second book.
            helper.runAfterDelay(30, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void unloadingGivesTheBeastBack(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            // What the game itself calls when his chunk goes to sleep.
            duel.keymaster.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            hasBackOnce(helper, duel.player, EMBERWOLF);
            duel.end(duel.player);
        });
    }

    @GameTest(maxTicks = 200)
    public void playerWhoGoesFarAwayGetsABook(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            duel.player.setPos(duel.player.position().add(0, 45, 0));
            helper.runAfterDelay(3, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void playerWhoLeavesTheDimensionGetsABook(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            duel.player.teleport(new TeleportTransition(nether, new Vec3(0, 100, 0), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
            helper.runAfterDelay(3, () -> {
                hasBackOnce(helper, duel.player, EMBERWOLF);
                duel.end(duel.player);
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void peacefulEndsTheDuelAndKeepsHim(GameTestHelper helper) {
        duel(helper, EMBERWOLF, duel -> {
            BinderTests.inPeaceful(helper, () -> {
                duel.keymaster.checkDespawn();
                duel.keymaster.tick();
                return null;
            });
            helper.assertTrue(duel.keymaster.isAlive(), "Without him nobody could get his key any more");
            helper.assertValueEqual(BeastItems.beasts(duel.sword), List.of(EMBERWOLF), "beasts in the sword");
            helper.assertTrue(books(duel.player).isEmpty(), "There must be no book as well");
            duel.end(duel.player);
        });
    }

    @GameTest(maxTicks = 200)
    public void withoutABeastHeSendsAWolf(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        keymaster.setTarget(player);
        Poses.attack(keymaster, Keymaster.TURNKEY);
        helper.runAfterDelay(Keymaster.TURNKEY.windUp() + 2, () -> {
            List<Wolf> wolves = near(helper, Wolf.class);
            helper.assertValueEqual(wolves.size(), 1, "wolves");
            Wolf wolf = wolves.getFirst();
            helper.assertFalse(wolf.shouldBeSaved(), "It would stay in the hall if the server stopped now");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 64));
            for (int i = 0; i < 64; i++) {
                wolf.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            }
            helper.assertFalse(wolf.isTame(), "Nobody should tame it");
            beat(player, wolf);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(keymaster.isOpen(), "He should be open now");
                keymaster.discard();
                Fixtures.leave(player);
                helper.succeed();
            });
        });
    }

    /** In Peaceful there is no Turnkey, so there his health has nothing to stop for. */
    @GameTest
    public void canBeBeatenInPeaceful(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        BinderTests.inPeaceful(helper, () -> {
            beat(player, keymaster);
            return null;
        });
        helper.assertFalse(keymaster.isAlive(), "He should be beaten");
        keymaster.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    /** One key each, also for the one whose first blow is the last, and they wait on the ground for as long as it takes. */
    @GameTest
    public void everyoneWhoFoughtGetsAKeyThatStays(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        keymaster.setFortress(Fortress.OLD_CINDER);
        ServerPlayer first = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ServerPlayer last = Fixtures.player(helper, MIDDLE.add(1, 0, 2));
        BinderTests.inPeaceful(helper, () -> {
            hit(first, keymaster);
            beat(last, keymaster);
            return null;
        });
        helper.assertFalse(keymaster.isAlive(), "He should be beaten");
        List<ItemEntity> keys = near(helper, ItemEntity.class).stream().filter(item -> item.getItem().is(OldCinderModule.TYPE.key())).toList();
        helper.assertValueEqual(keys.size(), 2, "keys");
        for (ItemEntity key : keys) {
            // The game counts up from here only for items that vanish some day.
            helper.assertValueEqual(key.getAge(), -32768, "age of a key");
        }
        keymaster.discard();
        Fixtures.leave(first);
        Fixtures.leave(last);
        helper.succeed();
    }

    /** Far from the other tests, because any of their players would do for him. */
    @GameTest(maxTicks = 300)
    public void turnkeyWaitsForAPlayerNearby(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos hall = new BlockPos(38008, 80, 8);
        CampTests.load(level, hall, true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.with(Items.DIAMOND_SWORD, EmberwolfModule.TYPE, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        helper.runAfterDelay(20, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(hall.offset(-10, -1, -10), hall.offset(10, -1, 10))) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            Keymaster keymaster = BinderModule.KEYMASTER.create(level, EntitySpawnReason.COMMAND);
            keymaster.snapTo(Vec3.atBottomCenterOf(hall), 0, 0);
            keymaster.finalizeSpawn(level, level.getCurrentDifficultyAt(hall), EntitySpawnReason.COMMAND, null);
            level.addFreshEntity(keymaster);
            BeastEntity beast = AnvilbackModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            beast.setBeastLevel(3);
            beast.setNoAi(true);
            beast.snapTo(Vec3.atBottomCenterOf(hall.north(5)), 0, 0);
            level.addFreshEntity(beast);
            // Just out of reach.
            player.snapTo(Vec3.atBottomCenterOf(hall.south(30)), 180, 0);
            keymaster.setTarget(beast);
            keymaster.setHealth(1);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(keymaster.currentAttack() != Keymaster.TURNKEY && !keymaster.isWaiting(), "There is nobody to pull from");
                helper.assertTrue(BeastItems.hasBeasts(sword), "The player is too far away");
                player.snapTo(Vec3.atBottomCenterOf(hall.south(6)), 180, 0);
                keymaster.setTarget(beast);
            });
            helper.runAfterDelay(60 + Keymaster.TURNKEY.windUp() + 5, () -> {
                helper.assertTrue(keymaster.isWaiting(), "Now something should fight for him");
                helper.assertFalse(BeastItems.hasBeasts(sword), "The beast should be out of the sword");
                Fixtures.leave(player);
                CampTests.clear(level, hall);
                helper.succeed();
            });
        });
    }

    // Each kind of beast

    /**
     * What a beast can do besides its attacks must not outlive the duel: no pack, no decoys, and nothing stolen. One duel
     * after the other, about 260 ticks for each kind there is.
     */
    @GameTest(maxTicks = 12000)
    public void noKindOfBeastLeavesAnythingBehind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from the other tests, because these beasts are free to do what they want.
        BlockPos hall = new BlockPos(34008, 80, 8);
        CampTests.load(level, hall, true);
        helper.runAfterDelay(20, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(hall.offset(-20, -3, -20), hall.offset(20, -1, 20))) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            // The stand-ins of the test mod look like beasts, but can't fight.
            duelWithNext(helper, hall, BeastTypes.all().stream().filter(type -> !type.id().getPath().startsWith("test_")).iterator());
        });
    }

    private static void duelWithNext(GameTestHelper helper, BlockPos hall, Iterator<? extends BeastType<?>> kinds) {
        ServerLevel level = helper.getLevel();
        if (!kinds.hasNext()) {
            CampTests.clear(level, hall);
            helper.succeed();
            return;
        }
        BoundBeast bound = new BoundBeast(kinds.next(), 4);
        Keymaster keymaster = BinderModule.KEYMASTER.create(level, EntitySpawnReason.COMMAND);
        keymaster.snapTo(Vec3.atBottomCenterOf(hall), 0, 0);
        keymaster.finalizeSpawn(level, level.getCurrentDifficultyAt(hall), EntitySpawnReason.COMMAND, null);
        level.addFreshEntity(keymaster);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.snapTo(Vec3.atBottomCenterOf(hall.south(6)), 180, 0);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 10000, 4));
        // A Goldwing would love these.
        player.getInventory().setItem(5, new ItemStack(Items.GOLD_INGOT, 16));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        BeastItems.put(sword, bound);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        keymaster.setTarget(player);
        Poses.attack(keymaster, Keymaster.TURNKEY);
        // Long enough for all its tricks.
        helper.runAfterDelay(Keymaster.TURNKEY.windUp() + 200, () -> {
            AABB around = new AABB(hall).inflate(40);
            List<BeastEntity> pulled = level.getEntitiesOfClass(BeastEntity.class, around, BeastEntity::isBorrowed);
            helper.assertValueEqual(pulled.size(), 1, "pulled beasts of the kind " + bound.type());
            pulled.getFirst().kill(level);
            helper.runAfterDelay(20, () -> {
                helper.assertValueEqual(BeastItems.beasts(sword), List.of(bound), "beasts in the sword");
                helper.assertTrue(books(player).isEmpty(), "There must be no book as well as " + bound);
                helper.assertValueEqual(player.getInventory().countItem(Items.GOLD_INGOT), 16, "gold after " + bound.type());
                List<Mob> left = level.getEntitiesOfClass(Mob.class, around, mob -> mob != keymaster && mob.isAlive());
                helper.assertTrue(left.isEmpty(), bound.type() + " left something behind: " + left);
                keymaster.discard();
                Fixtures.leave(player);
                duelWithNext(helper, hall, kinds);
            });
        });
    }

    // The fight itself

    /** Of a boss, that is: no throws, and half as much damage again while he is open. */
    @GameTest
    public void hasTheRulesOfABoss(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        keymaster.setNoAi(true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        Targets.toss(keymaster, new Vec3(0, 0, -1), 1);
        helper.assertValueEqual(keymaster.getDeltaMovement(), Vec3.ZERO, "movement after a throw");
        helper.assertFalse(Targets.canControl(keymaster), "No power should hold him");
        keymaster.open(100);
        hit(player, keymaster);
        helper.assertValueEqual(keymaster.getMaxHealth() - keymaster.getHealth(), 7.5F, "damage of a blow of 5 while he is open");
        keymaster.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Each of them gets a key when he dies, even if the world was closed in between. */
    @GameTest
    public void remembersEveryoneWhoFought(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer first = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ServerPlayer second = Fixtures.player(helper, MIDDLE.add(1, 0, 2));
        ServerPlayer watches = Fixtures.player(helper, MIDDLE.add(2, 0, 2));
        hit(first, keymaster);
        // The game lets nobody be hurt twice within half a second, unless it hurts more.
        beat(second, keymaster);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        keymaster.saveWithoutId(saved);
        List<UUID> fighters = TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult())
                .read("Fighters", UUIDUtil.CODEC.listOf()).orElseThrow();
        helper.assertValueEqual(Set.copyOf(fighters), Set.of(first.getUUID(), second.getUUID()), "those who get a key");
        keymaster.kill(helper.getLevel());
        helper.assertTrue(Fixtures.has(first, "wheres_the_fire") && Fixtures.has(second, "wheres_the_fire"), "Advancement for both");
        helper.assertFalse(Fixtures.has(watches, "wheres_the_fire"), "Watching is no fight");
        List.of(first, second, watches).forEach(Fixtures::leave);
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void noBlowSkipsATurnkey(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        keymaster.setTarget(player);
        // Players in the tests next door make him stronger, like any others.
        float threeQuarters = keymaster.getMaxHealth() * 0.75F;
        beat(player, keymaster);
        helper.assertValueEqual(keymaster.getHealth(), threeQuarters, "health after a blow that would have killed him");
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(keymaster.currentAttack() == Keymaster.TURNKEY, "He should be turning the key");
            beat(player, keymaster);
            helper.assertValueEqual(keymaster.getHealth(), threeQuarters, "health while he turns the key");
            keymaster.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void keysHitWhoStaysAndMissBetweenThem(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -3));
        ServerPlayer stays = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        // Six blocks away, halfway between the middle key and the next.
        ServerPlayer between = Fixtures.player(helper, MIDDLE.add(6 * Math.tan(Math.toRadians(8)), 0, 3));
        keymaster.setTarget(stays);
        Poses.attack(keymaster, Keymaster.KEY_FAN);
        helper.runAfterDelay(Keymaster.KEY_FAN.windUp() + 12, () -> {
            helper.assertValueEqual(stays.getMaxHealth() - stays.getHealth(), 6F, "damage");
            helper.assertValueEqual(between.getHealth(), between.getMaxHealth(), "health between two keys");
            keymaster.discard();
            Fixtures.leave(stays);
            Fixtures.leave(between);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void sweepPassesBelowWhoJumps(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE);
        ServerPlayer stands = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        ServerPlayer jumps = Fixtures.player(helper, MIDDLE.add(3, 0, 0));
        keymaster.setTarget(stands);
        Poses.attack(keymaster, Keymaster.CHAIN_SWEEP);
        helper.runAfterDelay(Keymaster.CHAIN_SWEEP.windUp() - 2, () -> {
            helper.assertValueEqual(stands.getHealth(), stands.getMaxHealth(), "health during the wind-up");
            // As high as a jump, for as long as the chain hurts.
            jumps.setNoGravity(true);
            jumps.setPos(jumps.position().add(0, 1, 0));
        });
        helper.runAfterDelay(Keymaster.CHAIN_SWEEP.windUp() + 8, () -> {
            helper.assertValueEqual(stands.getMaxHealth() - stands.getHealth(), 8F, "damage");
            helper.assertValueEqual(jumps.getHealth(), jumps.getMaxHealth(), "health of the one who jumped");
            keymaster.discard();
            Fixtures.leave(stands);
            Fixtures.leave(jumps);
            helper.succeed();
        });
    }
}
