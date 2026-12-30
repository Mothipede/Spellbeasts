package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.power.Targets;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link BeastTests}. */
public final class BeastExtendedTests {
    @GameTest(maxTicks = 100)
    public void bookCallsAHelper(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, EmberwolfModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        BeastEntity helperBeast = helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds().inflate(2)).getFirst();
        helper.assertTrue(helperBeast.isHelper() && !helperBeast.shouldBeSaved(), "It should help, and not be saved");
        helper.assertTrue(BeastItems.hasBeasts(book), "The book keeps the beast");
        helper.assertTrue(player.getCooldowns().isOnCooldown(book), "The rest should have started");
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, Fixtures.middleBlock().east(2));
        player.setLastHurtMob(cow);
        helper.runAfterDelay(60, () -> {
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a harmless cow");
            helperBeast.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000);
            helper.assertTrue(helperBeast.isRemoved(), "A beaten helper goes back into the book");
            helper.assertTrue(BeastItems.hasBeasts(book), "The book still holds it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void helperFightsWhatItsOwnerFights(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        callHelper(helper, player);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(2, 0, 2));
        player.setLastHurtMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The helper should attack the husk");
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void beatenHelperRestsTwiceAsLong(GameTestHelper helper) {
        // Level III rests for 160 seconds, see docs/POWERS.md.
        int rest = 160 * 20;
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity first = callHelper(helper, player);
        ItemStack book = player.getMainHandItem();
        ExtendedBeast.of(first).stopHelping(false);
        player.gameMode.useItem(player, helper.getLevel(), book, InteractionHand.MAIN_HAND);
        helper.assertTrue(helpers(helper).isEmpty(), "It must rest first");
        letCooldownsPass(player, rest);
        helper.assertFalse(player.getCooldowns().isOnCooldown(book), "It has rested enough");

        callHelper(helper, player).hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000);
        letCooldownsPass(player, rest);
        helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "A beaten one isn't done yet");
        letCooldownsPass(player, rest);
        helper.assertFalse(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "But now it is");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void helperIsSparedByItsOwnersSweepAndByGolems(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = callHelper(helper, player);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock());
        husk.snapTo(player.position().add(0, 0, 1.5));
        beast.snapTo(player.position().add(1.2, 0, 1.5));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Fixtures.tick(player, 30);
        player.setOnGround(true);
        player.attack(husk);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The blow should land");
        helper.assertValueEqual(beast.getHealth(), beast.getMaxHealth(), "health of the helper");

        IronGolem golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        BeastEntity wild = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        helper.assertTrue(golem.canAttack(wild) && !golem.canAttack(beast), "Golems should only go for wild beasts");
        // What an Anvilback does: it draws mobs away from its player.
        helper.assertFalse(Targets.isHostile(wild), "It hasn't noticed anyone");
        wild.setTarget(beast);
        helper.assertTrue(Targets.isHostile(wild), "Whoever is after the helper is still an enemy");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Calls a level III helper from a new book in the player's hand. */
    private static BeastEntity callHelper(GameTestHelper helper, ServerPlayer player) {
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, EmberwolfModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        return helpers(helper).getFirst();
    }

    private static List<BeastEntity> helpers(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds().inflate(2), BeastEntity::isHelper);
    }

    private static void letCooldownsPass(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.getCooldowns().tick();
        }
    }

    @GameTest
    public void sneakingSetsTheBeastFree(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, EmberwolfModule.TYPE, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        player.setShiftKeyDown(true);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        BeastEntity wild = helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds().inflate(2)).getFirst();
        helper.assertValueEqual(wild.beastLevel(), 5, "level");
        helper.assertFalse(wild.isHelper(), "It should be wild");
        helper.assertTrue(player.getMainHandItem().is(Items.BOOK), "The book should be empty");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void beastSetFreeAtLavaStaysWithThePlayer(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 3.5));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, EmberwolfModule.TYPE, 3));
        player.setShiftKeyDown(true);
        // Three blocks to the south, where the player looks.
        helper.setBlock(3, 1, 6, Blocks.LAVA);
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        // Before it runs over the floor.
        helper.setBlock(3, 1, 6, Blocks.STONE);
        BeastEntity wild = helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds().inflate(2)).getFirst();
        helper.assertTrue(wild.position().distanceTo(player.position()) < 0.01, "It was put over the lava");
        Fixtures.leave(player);
        helper.succeed();
    }
}
