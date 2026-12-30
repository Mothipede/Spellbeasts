package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.binder.ChainHook;
import dev.spellbeasts.binder.Chains;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.binder.InkShot;
import dev.spellbeasts.binder.Scribe;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.journal.Journal;
import dev.spellbeasts.journal.Page;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** The fights against the three Binders. */
public final class BinderTests {
    private static boolean knowsTrick(ServerPlayer player, Fighter foe) {
        return Journal.of(player).page(BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType())).has(Page.Note.TRICK);
    }

    /** A Binder of level III that looks to the south. */
    static <T extends Fighter> T binder(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T binder = helper.spawn(type, at);
        binder.setBeastLevel(3);
        binder.setYRot(0);
        binder.setYHeadRot(0);
        binder.setYBodyRot(0);
        return binder;
    }

    static void hit(ServerPlayer player, Fighter victim) {
        victim.hurtServer(player.level(), player.damageSources().playerAttack(player), 5);
    }

    // Catcher

    /** Lets him slap the player three times. The game's pause between two hits is over by then. */
    private static void slapThrice(GameTestHelper helper, Catcher catcher) {
        for (int i = 0; i < 3; i++) {
            helper.runAfterDelay(i * 40, () -> {
                // In between he darts away.
                catcher.setPos(helper.absoluteVec(MIDDLE.add(0, 0, -1)));
                Poses.attack(catcher, Catcher.SLAP);
            });
        }
    }

    private static final int THIRD_SLAP_DONE = 2 * 40 + 20;

    /** The beast books in the player's inventory. */
    static List<ItemStack> books(ServerPlayer player) {
        return player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(ModItems.BEAST_BOOK)).toList();
    }

    /** A Catcher who has just robbed the player of an Emberwolf of level IV. */
    private static void afterRobbery(GameTestHelper helper, BiConsumer<ServerPlayer, Catcher> then) {
        Fixtures.floor(helper);
        Catcher catcher = binder(helper, BinderModule.CATCHER, MIDDLE.add(0, 0, -1));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 1));
        ItemStack sword = Fixtures.with(Items.DIAMOND_SWORD, EmberwolfModule.TYPE, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        catcher.setTarget(player);
        slapThrice(helper, catcher);
        helper.runAfterDelay(THIRD_SLAP_DONE, () -> {
            helper.assertFalse(BeastItems.hasBeasts(sword), "The beast should be out of the sword");
            helper.assertTrue(catcher.isPersistenceRequired(), "He must not vanish with a beast");
            helper.assertTrue(books(player).isEmpty(), "Nothing comes back while he has it");
            then.accept(player, catcher);
        });
    }

    private static void hasItBackOnce(GameTestHelper helper, ServerPlayer player) {
        hasBackOnce(helper, player, new BoundBeast(EmberwolfModule.TYPE, 4));
    }

    /** Checks that the player has got this beast back as a book, exactly once. */
    static void hasBackOnce(GameTestHelper helper, ServerPlayer player, BoundBeast beast) {
        List<ItemStack> books = books(player);
        helper.assertValueEqual(books.size(), 1, "books");
        helper.assertValueEqual(BeastItems.beasts(books.getFirst()), List.of(beast), "beasts in the book");
    }

    @GameTest(maxTicks = 200)
    public void killedCatcherGivesTheBeastBackOnce(GameTestHelper helper) {
        afterRobbery(helper, (player, catcher) -> {
            catcher.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10000);
            // His body is removed a second later. That must not give a second book.
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(catcher.isRemoved(), "He should be gone");
                hasItBackOnce(helper, player);
                Fixtures.leave(player);
                helper.succeed();
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void discardedCatcherGivesTheBeastBack(GameTestHelper helper) {
        afterRobbery(helper, (player, catcher) -> {
            catcher.discard();
            hasItBackOnce(helper, player);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** He is saved without it, because from the robbery on it is owed to the player anyway. */
    @GameTest(maxTicks = 200)
    public void unloadedCatcherGivesTheBeastBackOnce(GameTestHelper helper) {
        afterRobbery(helper, (player, catcher) -> {
            TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            catcher.saveWithoutId(saved);
            catcher.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            hasItBackOnce(helper, player);
            // In Peaceful the game leaves out every monster that isn't allowed there.
            Entity loaded = inPeaceful(helper, () -> {
                Entity again = EntityType.create(BinderModule.CATCHER, TagValueInput.create(ProblemReporter.DISCARDING,
                        helper.getLevel().registryAccess(), saved.buildResult()), helper.getLevel(), EntitySpawnReason.LOAD).orElseThrow();
                helper.getLevel().addFreshEntity(again);
                again.checkDespawn();
                return again;
            });
            helper.assertTrue(loaded.isAlive(), "He should still be there");
            helper.assertFalse(loaded.isCurrentlyGlowing(), "He has nothing any more that would be worth a chase");
            loaded.kill(helper.getLevel());
            hasItBackOnce(helper, player);
            Fixtures.leave(player);
            helper.succeed();
        });
    }
    /** Does something in a Peaceful world. All within one tick, so that the other tests don't notice. */
    static <T> T inPeaceful(GameTestHelper helper, Supplier<T> what) {
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty before = helper.getLevel().getDifficulty();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        try {
            return what.get();
        } finally {
            server.setDifficulty(before, true);
        }
    }

    @GameTest(maxTicks = 200)
    public void catcherInTheVoidGivesTheBeastBack(GameTestHelper helper) {
        afterRobbery(helper, (player, catcher) -> {
            catcher.setHealth(1);
            catcher.setPos(catcher.getX(), helper.getLevel().getMinY() - 80, catcher.getZ());
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(catcher.isRemoved(), "The void should have taken him");
                hasItBackOnce(helper, player);
                Fixtures.leave(player);
                helper.succeed();
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void beastWaitsForAnOwnerWhoIsAway(GameTestHelper helper) {
        afterRobbery(helper, (player, catcher) -> {
            Fixtures.leave(player);
            catcher.kill(helper.getLevel());
            ServerPlayer back = Fixtures.player(helper, MIDDLE, player.getGameProfile());
            hasItBackOnce(helper, back);
            Fixtures.leave(back);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void catcherWithoutABeastToTakeWeakens(GameTestHelper helper) {
        Fixtures.floor(helper);
        Catcher catcher = binder(helper, BinderModule.CATCHER, MIDDLE.add(0, 0, -1));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 1));
        // An Elder is too big for his book.
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        BeastItems.put(sword, new BoundBeast(EmberwolfModule.TYPE.id(), 5, true));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        catcher.setTarget(player);
        slapThrice(helper, catcher);
        helper.runAfterDelay(THIRD_SLAP_DONE, () -> {
            helper.assertTrue(BeastItems.hasBeasts(sword), "The Elder stays");
            helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS), "He should be weak instead");
            helper.assertValueEqual(Chains.on(player), 0, "chains after the third");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void hittingTheCatcherTakesAChainOff(GameTestHelper helper) {
        Fixtures.floor(helper);
        Catcher catcher = binder(helper, BinderModule.CATCHER, MIDDLE.add(0, 0, -1));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 1));
        catcher.setTarget(player);
        Poses.attack(catcher, Catcher.SLAP);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), 4F, "damage");
            helper.assertValueEqual(Chains.on(player), 1, "chains after a slap");
            hit(player, catcher);
            helper.assertValueEqual(Chains.on(player), 0, "chains after hitting back");
            helper.assertTrue(knowsTrick(player, catcher), "The journal should know how");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void chainPullsAndComesBack(GameTestHelper helper) {
        Fixtures.floor(helper);
        Catcher catcher = binder(helper, BinderModule.CATCHER, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        catcher.setTarget(player);
        Poses.attack(catcher, Catcher.CHAIN_THROW);
        helper.runAfterDelay(Catcher.CHAIN_THROW.windUp() + 8, () -> {
            helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), 2.5F, "damage");
            helper.assertTrue(player.getDeltaMovement().z < -0.4, "He should be pulled to the Catcher");
        });
        helper.runAfterDelay(Catcher.CHAIN_THROW.length(), () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ChainHook.class, helper.getBounds().inflate(12)).isEmpty(),
                    "The chain should be back in his hand");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Guard

    @GameTest
    public void guardShieldStopsTheFrontOnly(GameTestHelper helper) {
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE);
        guard.setNoAi(true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        hit(player, guard);
        helper.assertValueEqual(guard.getHealth(), guard.getMaxHealth(), "health after a hit from the front");
        helper.assertFalse(knowsTrick(player, guard), "Nothing learned from the front");
        Vec3 behind = helper.absoluteVec(MIDDLE.add(0, 0, -2));
        player.setPos(behind);
        hit(player, guard);
        helper.assertTrue(guard.getHealth() < guard.getMaxHealth(), "His back should be bare");
        helper.assertTrue(knowsTrick(player, guard), "The journal should know how");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void chargedAxeJamsTheShield(GameTestHelper helper) {
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE);
        guard.setNoAi(true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        helper.runAfterDelay(1, () -> {
            // Only a connected client makes a player tick, and only that charges the next swing.
            for (int i = 0; i < 30; i++) {
                player.doTick();
            }
            player.attack(guard);
            helper.assertValueEqual(guard.getHealth(), guard.getMaxHealth(), "health after the hit that jams the shield");
            helper.assertTrue(knowsTrick(player, guard), "The journal should know how");
            // The next swing isn't charged, but nothing is in its way.
            player.attack(guard);
            helper.assertTrue(guard.getHealth() < guard.getMaxHealth(), "The jammed shield still blocks");
        });
        helper.runAfterDelay(120, () -> {
            float before = guard.getHealth();
            hit(player, guard);
            helper.assertValueEqual(guard.getHealth(), before, "health once the shield is up again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void weakAxeHitDoesNotJam(GameTestHelper helper) {
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE);
        guard.setNoAi(true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        helper.runAfterDelay(2, () -> {
            player.attack(guard);
            player.attack(guard);
            helper.assertValueEqual(guard.getHealth(), guard.getMaxHealth(), "health after two quick swings");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void guardShoveHitsAndThrows(GameTestHelper helper) {
        Fixtures.floor(helper);
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE.add(0, 0, -2));
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        guard.setTarget(player);
        Poses.attack(guard, Guard.SHOVE);
        helper.runAfterDelay(Guard.SHOVE.windUp() - 2, () ->
                helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health during the wind-up"));
        helper.runAfterDelay(Guard.SHOVE.windUp() + Guard.SHOVE.active(), () -> {
            helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), 4F, "damage");
            helper.assertTrue(player.getDeltaMovement().horizontalDistance() > 0.5, "He should be thrown far");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void guardSmashHitsWhoStays(GameTestHelper helper) {
        Fixtures.floor(helper);
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        guard.setTarget(player);
        Poses.attack(guard, Guard.SMASH);
        helper.runAfterDelay(Guard.SMASH.windUp() + 5, () -> {
            helper.assertTrue(guard.getY() > helper.absoluteVec(MIDDLE).y + 1.8, "He should be in the air");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health while he is in the air");
        });
        helper.runAfterDelay(Guard.SMASH.windUp() + Guard.SMASH.active() + 2, () -> {
            helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), 10.5F, "damage");
            helper.assertTrue(guard.distanceTo(player) < 1.5, "He should land on his target");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void guardIsOpenAfterASmashThatMissed(GameTestHelper helper) {
        Fixtures.floor(helper);
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        guard.setTarget(player);
        Poses.attack(guard, Guard.SMASH);
        // As late as he can: under the leap to the other side.
        helper.runAfterDelay(Guard.SMASH.windUp() - 3, () -> player.setPos(helper.absoluteVec(MIDDLE.add(0, 0, -3.5))));
        helper.runAfterDelay(Guard.SMASH.windUp() + Guard.SMASH.active() + 5, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of someone who ran under him");
            // From the front, and twice the damage.
            player.setPos(helper.absoluteVec(MIDDLE.add(0, 0, 5)));
            hit(player, guard);
            helper.assertValueEqual(guard.getMaxHealth() - guard.getHealth(), 10F, "damage while his mace is stuck");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void guardTurnsSlowly(GameTestHelper helper) {
        Fixtures.floor(helper);
        Guard guard = binder(helper, BinderModule.GUARD, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2.5));
        guard.setTarget(player);
        helper.runAfterDelay(10, () -> {
            hit(player, guard);
            helper.assertTrue(guard.getHealth() < guard.getMaxHealth(), "His back should still be bare");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Scribe

    @GameTest(maxTicks = 100)
    public void inkHurtsAndBlinds(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scribe scribe = binder(helper, BinderModule.SCRIBE, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        scribe.setTarget(player);
        Poses.attack(scribe, Scribe.INK_SHOT);
        helper.runAfterDelay(35, () -> {
            helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), 4F, "damage");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "He should be blind for a moment");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** A shot this slow could be run through, because the game doesn't look at who is already inside it. */
    @GameTest(maxTicks = 100)
    public void runningIntoInkIsNoWayThroughIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scribe scribe = binder(helper, BinderModule.SCRIBE, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        scribe.setTarget(player);
        Poses.attack(scribe, Scribe.INK_SHOT);
        helper.runAfterDelay(Scribe.INK_SHOT.windUp() + 4, () -> {
            InkShot ink = helper.getLevel().getEntitiesOfClass(InkShot.class, helper.getBounds().inflate(1)).getFirst();
            // From outside to around it in one step.
            player.setPos(ink.position().subtract(0, 1, 0));
        });
        helper.runAfterDelay(Scribe.INK_SHOT.windUp() + 7, () -> {
            helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), 4F, "damage");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void inkHitBackOpensTheScribe(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scribe scribe = binder(helper, BinderModule.SCRIBE, MIDDLE.add(0, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        player.setYRot(180);
        player.setYHeadRot(180);
        scribe.setTarget(player);
        Poses.attack(scribe, Scribe.INK_SHOT);
        helper.runAfterDelay(Scribe.INK_SHOT.windUp() + 4, () -> player.attack(helper.getLevel()
                .getEntitiesOfClass(InkShot.class, helper.getBounds().inflate(1)).getFirst()));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(scribe.isOpen(), "His own ink should open him");
            helper.assertValueEqual(scribe.getMaxHealth() - scribe.getHealth(), 8F, "damage, doubled because he is open");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of the player");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void blotHurtsWhoStaysAndNobodyElse(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scribe scribe = binder(helper, BinderModule.SCRIBE, MIDDLE.add(-3, 0, -3));
        ServerPlayer stays = Fixtures.player(helper, MIDDLE.add(3, 0, 3));
        ServerPlayer walks = Fixtures.player(helper, MIDDLE.add(3, 0, 2));
        scribe.setTarget(stays);
        Poses.attack(scribe, Scribe.BLOT);
        helper.runAfterDelay(Scribe.BLOT.windUp() - 2, () -> walks.setPos(helper.absoluteVec(MIDDLE.add(3, 0, -3))));
        helper.runAfterDelay(Scribe.BLOT.windUp() + 25, () -> {
            helper.assertTrue(stays.getHealth() <= stays.getMaxHealth() - 3, "Two blows should have landed");
            helper.assertTrue(stays.hasEffect(MobEffects.SLOWNESS), "The stain should slow");
            helper.assertValueEqual(walks.getHealth(), walks.getMaxHealth(), "health of the one who walked off");
            List<ClientboundLevelParticlesPacket> stain = Fixtures.take(stays, ClientboundLevelParticlesPacket.class).stream()
                    .filter(packet -> packet.particle().getType() == ParticleTypes.DUST).toList();
            helper.assertTrue(!stain.isEmpty() && stain.stream().allMatch(ClientboundLevelParticlesPacket::overrideLimiter),
                    "The Particles setting would hide the stain");
            Fixtures.leave(stays);
            Fixtures.leave(walks);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void scribeMovesOnWhileHisStainLies(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scribe scribe = binder(helper, BinderModule.SCRIBE, MIDDLE.add(-3, 0, -3));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(3, 0, 3));
        scribe.setTarget(player);
        Poses.attack(scribe, Scribe.BLOT);
        helper.runAfterDelay(Scribe.BLOT.windUp() + 40, () -> {
            helper.assertTrue(scribe.currentAttack() != Scribe.BLOT, "He should be free to move again");
            // Only the stain can hurt from here on.
            scribe.setNoAi(true);
            float before = player.getHealth();
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(player.getHealth() < before, "His stain should still hurt");
                Fixtures.leave(player);
                helper.succeed();
            });
        });
    }

    /** What he does when somebody has got to him. */
    @GameTest(maxTicks = 100)
    public void scribeBurnsWhoStaysClose(GameTestHelper helper) {
        Fixtures.floor(helper);
        Scribe scribe = binder(helper, BinderModule.SCRIBE, MIDDLE.add(0, 0, -1));
        ServerPlayer stays = Fixtures.player(helper, MIDDLE.add(0, 0, 1));
        ServerPlayer leaves = Fixtures.player(helper, MIDDLE.add(1, 0, 1));
        scribe.setTarget(stays);
        helper.onEachTick(() -> {
            if (scribe.currentAttack() == Scribe.BURN && Poses.attackTicks(scribe) == Scribe.BURN.windUp() - 2) {
                leaves.setPos(helper.absoluteVec(MIDDLE.add(1, 0, 4)));
            }
            helper.assertTrue(leaves.getHealth() == leaves.getMaxHealth() && !leaves.isOnFire(), "It should miss whoever steps back");
            if (stays.getHealth() < stays.getMaxHealth()) {
                helper.assertValueEqual(scribe.currentAttack(), Scribe.BURN, "what hurt");
                helper.assertTrue(stays.isOnFire(), "The paper burns");
                Fixtures.leave(stays);
                Fixtures.leave(leaves);
                helper.succeed();
            }
        });
    }
}
