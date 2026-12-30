package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.Targets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** What all beasts have in common. */
public final class BeastTests {

    @GameTest
    public void levelSetsHealthAndSize(GameTestHelper helper) {
        BeastEntity weak = Fixtures.beast(helper, EmberwolfModule.TYPE, 1, MIDDLE);
        BeastEntity strong = Fixtures.beast(helper, EmberwolfModule.TYPE, 5, MIDDLE.add(2, 0, 0));
        helper.assertValueEqual(Math.round(weak.getMaxHealth() * 2), 91, "twice the health at level I");
        helper.assertValueEqual(Math.round(strong.getHealth() * 2), 203, "twice the health at level V");
        // The game updates the hitbox in the next tick.
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(strong.getBbWidth() > weak.getBbWidth(), "A stronger beast should be bigger");
            helper.succeed();
        });
    }

    @GameTest
    public void aRareOneIsBigger(GameTestHelper helper) {
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE);
        float usual = beast.getScale();
        beast.setRare(true);
        assertNear(helper, beast.getScale(), usual * RazorbackModule.TYPE.rareScale());
        beast.setRare(false);
        assertNear(helper, beast.getScale(), usual);
        helper.succeed();
    }

    private static void assertNear(GameTestHelper helper, float actual, float expected) {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, "Expected a size of " + expected + ", got " + actual);
    }

    @GameTest
    public void bothSkinsAppearAndAreKept(GameTestHelper helper) {
        bothSkins(helper, EmberwolfModule.TYPE.entity());
        bothSkins(helper, BinderModule.SCRIBE);
        bothSkins(helper, BinderModule.KEYMASTER);
        helper.succeed();
    }

    private static void bothSkins(GameTestHelper helper, EntityType<? extends Fighter> type) {
        ServerLevel level = helper.getLevel();
        Set<Boolean> seen = new HashSet<>();
        // The chance that all of them look the same is one in 2^39.
        for (int i = 0; i < 40; i++) {
            Fighter beast = type.spawn(level, helper.absolutePos(BlockPos.containing(MIDDLE)), EntitySpawnReason.NATURAL);
            seen.add(beast.showsSecondSkin());
            TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            beast.saveWithoutId(saved);
            Fighter loaded = type.create(level, EntitySpawnReason.LOAD);
            loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
            helper.assertValueEqual(loaded.showsSecondSkin(), beast.showsSecondSkin(), "second skin after loading");
            beast.discard();
        }
        helper.assertValueEqual(seen.size(), 2, "number of skins");
    }

    @GameTest
    public void theNetherCountsEightfoldAndTheEndIsStrong(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        BlockPos spawn = server.overworld().getRespawnData().pos();
        // Three levels' worth of distance in the Overworld, seen from the Nether.
        int away = 3 * SpellbeastsConfig.get().blocksPerLevel / 8 + 1;
        BlockPos far = new BlockPos(spawn.getX() / 8 + away, 64, spawn.getZ() / 8);
        // The level is partly chance.
        for (int i = 0; i < 50; i++) {
            int nether = BeastEntity.wildLevel(server.getLevel(Level.NETHER), far);
            helper.assertTrue(nether >= 4, "Expected at least level IV far out in the Nether, got " + nether);
            int end = BeastEntity.wildLevel(server.getLevel(Level.END), BlockPos.ZERO);
            helper.assertTrue(end >= 3 && end <= 5, "Expected level III to V in the End, got " + end);
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 120)
    public void openTakesDoubleDamageOnceInAWhile(GameTestHelper helper) {
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        var level = helper.getLevel();
        beast.hurtServer(level, level.damageSources().generic(), 2);
        float once = beast.getMaxHealth() - beast.getHealth();
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(beast.open(10), "It should open");
            float before = beast.getHealth();
            beast.hurtServer(level, level.damageSources().generic(), 2);
            helper.assertValueEqual(before - beast.getHealth(), once * 2, "damage while open");
        });
        helper.runAfterDelay(40, () -> {
            helper.assertFalse(beast.isOpen(), "It should have closed again");
            helper.assertFalse(beast.open(10), "It must not open again so soon");
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(beast.open(10), "It should open again after 60 ticks");
            helper.succeed();
        });
    }

    @GameTest
    public void levelFromACommandStaysInTheTables(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.run(player, "summon spellbeasts:emberwolf ~ ~ ~ {BeastLevel:99,NoAI:1b}");
        BeastEntity beast = helper.getLevel().getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(2)).getFirst();
        helper.assertValueEqual(beast.beastLevel(), 7, "level");
        beast.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 165)
    public void backsOffSoonFromAPlayerOutOfReach(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int y = 2; y < 6; y++) {
            helper.setBlock(4, y, 4, Blocks.STONE);
        }
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0.5, 4, 0.5));
        BeastEntity wolf = helper.spawn(EmberwolfModule.TYPE.entity(), MIDDLE.add(-2, 0, -2));
        wolf.setTarget(player);
        wolf.setHealth(5);
        // It heals while it backs off. That should begin after 5 seconds, or at the end of the attack it is in by then.
        helper.succeedWhen(() -> {
            helper.assertTrue(wolf.getHealth() > 5, "It still tries");
            wolf.discard();
            Fixtures.leave(player);
        });
    }

    /** Whoever stays on the pillar must not make it turn round again and again: then it would neither heal nor come back. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 700, skyAccess = true)
    public void keepsBackingOffFromAPlayerOutOfReach(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(22, 2, 22, 22, 5, 22).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(22.5, 6, 22.5));
        BeastEntity wolf = helper.spawn(EmberwolfModule.TYPE.entity(), new Vec3(20, 2, 20));
        wolf.setTarget(player);
        wolf.setHealth(1);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(wolf.getHealth() > 1, "It still tries"))
                .thenExecuteFor(200, () -> helper.assertTrue(wolf.currentAttack() == null, "It turned round to attack"))
                .thenExecute(() -> {
                    // Five percent a second for ten seconds, and what it had healed when the count began.
                    helper.assertTrue(wolf.getHealth() > wolf.getMaxHealth() * 0.5F, "It has only " + wolf.getHealth() + " health");
                    helper.assertTrue(wolf.distanceTo(player) > 10, "It is only " + wolf.distanceTo(player) + " away");
                    wolf.discard();
                    Fixtures.leave(player);
                })
                .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void emberwolfFightsAPlayer(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-2, 0, -2));
        BeastEntity wolf = helper.spawn(EmberwolfModule.TYPE.entity(), MIDDLE.add(2, 0, 2));
        wolf.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The wolf never hit the player");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 100)
    public void bookCallsAHelper(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, EmberwolfModule.TYPE, 3);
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
        first.stopHelping(false);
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
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, EmberwolfModule.TYPE, 3);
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
        ItemStack book = Fixtures.with(ModItems.BEAST_BOOK, EmberwolfModule.TYPE, 5);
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
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(ModItems.BEAST_BOOK, EmberwolfModule.TYPE, 3));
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
