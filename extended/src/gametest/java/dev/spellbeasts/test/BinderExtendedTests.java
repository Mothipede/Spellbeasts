package dev.spellbeasts.test;

import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.binder.Chains;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link BinderTests}. */
public final class BinderExtendedTests {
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
        return player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(ExtendedItems.BEAST_BOOK)).toList();
    }

    /** A Catcher who has just robbed the player of an Emberwolf of level IV. */
    private static void afterRobbery(GameTestHelper helper, BiConsumer<ServerPlayer, Catcher> then) {
        Fixtures.floor(helper);
        Catcher catcher = BinderTests.binder(helper, BinderModule.CATCHER, MIDDLE.add(0, 0, -1));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 1));
        ItemStack sword = ExtendedFixtures.with(Items.DIAMOND_SWORD, EmberwolfModule.TYPE, 4);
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
            Entity loaded = BinderTests.inPeaceful(helper, () -> {
                Entity again = EntityType.create(BinderModule.CATCHER, TagValueInput.create(ProblemReporter.DISCARDING,
                        helper.getLevel().registryAccess(), saved.buildResult()), helper.getLevel(), EntitySpawnReason.LOAD).orElseThrow();
                helper.getLevel().addFreshEntity(again);
                again.checkDespawn();
                return again;
            });
            helper.assertTrue(loaded.isAlive(), "He should still be there");
            helper.assertValueEqual(((Catcher) loaded).getHomePosition(), helper.absolutePos(BlockPos.containing(MIDDLE.add(0, 0, -1))), "his home from before the robbery");
            helper.assertValueEqual(((Catcher) loaded).getHomeRadius(), 16, "how far he goes from there");
            helper.assertFalse(loaded.isCurrentlyGlowing(), "He has nothing any more that would be worth a chase");
            loaded.kill(helper.getLevel());
            hasItBackOnce(helper, player);
            Fixtures.leave(player);
            helper.succeed();
        });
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
        Catcher catcher = BinderTests.binder(helper, BinderModule.CATCHER, MIDDLE.add(0, 0, -1));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 1));
        // An Elder is too big for his book.
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        BeastItems.put(sword, new BoundBeast(EmberwolfModule.TYPE.id(), 5, true));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        catcher.setTarget(player);
        slapThrice(helper, catcher);
        helper.runAfterDelay(THIRD_SLAP_DONE, () -> {
            ItemStack thrown = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4)).getFirst().getItem();
            helper.assertTrue(player.getMainHandItem().isEmpty() && BeastItems.hasBeasts(thrown), "He throws the sword away, and the Elder stays in it");
            helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS), "He should be weak instead");
            helper.assertValueEqual(Chains.on(player), 0, "chains after the third");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
