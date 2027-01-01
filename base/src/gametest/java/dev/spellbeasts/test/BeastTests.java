package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.binder.BinderModule;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What all beasts have in common. */
public final class BeastTests {
    @GameTest
    public void levelSetsHealthAndSize(GameTestHelper helper) {
        BeastEntity weak = Fixtures.beast(helper, EmberwolfModule.TYPE, 1, MIDDLE);
        BeastEntity strong = Fixtures.beast(helper, EmberwolfModule.TYPE, 5, MIDDLE.add(2, 0, 0));
        helper.assertValueEqual(weak.getMaxHealth(), Fixtures.healthOf(EmberwolfModule.TYPE) * 0.65F, "health at level I");
        helper.assertValueEqual(strong.getHealth(), Fixtures.healthOf(EmberwolfModule.TYPE) * 1.45F, "health at level V");
        // The game updates the hitbox in the next tick.
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(strong.getBbWidth() > weak.getBbWidth(), "A stronger beast should be bigger");
            helper.succeed();
        });
    }

    /** All numbers are for Hard. The game's own rule, which does much more, still goes for its own monsters. */
    @GameTest
    public void hitsLessHardOnEasierDifficulties(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        DamageSource ours = helper.getLevel().damageSources().mobAttack(Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(2, 0, 0)));
        DamageSource zombies = helper.getLevel().damageSources().mobAttack(helper.spawn(EntityTypes.ZOMBIE, MIDDLE.add(-2, 0, 0)));
        helper.assertValueEqual(taken(player, ours, Difficulty.HARD), 10F, "damage on Hard");
        helper.assertValueEqual(taken(player, ours, Difficulty.NORMAL), 8F, "damage on Normal");
        helper.assertValueEqual(taken(player, ours, Difficulty.EASY), 6F, "damage on Easy");
        helper.assertValueEqual(taken(player, zombies, Difficulty.HARD), 15F, "damage of a zombie on Hard");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** What a blow of 10 costs a player without armour. */
    private static float taken(ServerPlayer player, DamageSource source, Difficulty difficulty) {
        MinecraftServer server = player.level().getServer();
        Difficulty before = player.level().getDifficulty();
        server.setDifficulty(difficulty, true);
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), source, 10);
        server.setDifficulty(before, true);
        return player.getMaxHealth() - player.getHealth();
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

    @GameTest
    public void aRareOneSaysSoInItsName(GameTestHelper helper) {
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE);
        helper.assertValueEqual(beast.getName(), RazorbackModule.TYPE.entity().getDescription(), "usual name");
        beast.setRare(true);
        helper.assertValueEqual(beast.getName(), RazorbackModule.TYPE.rareName(), "rare name");
        BeastEntity boss = Fixtures.beast(helper, StormheronModule.TYPE, 3, MIDDLE);
        boss.setRare(true);
        helper.assertValueEqual(boss.getName(), StormheronModule.TYPE.entity().getDescription(), "name of a super rare boss");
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
    public void aWildOneIsAsStrongEverywhere(GameTestHelper helper) {
        for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
            for (int away : new int[] {0, 20000}) {
                BeastEntity beast = EmberwolfModule.TYPE.entity().create(level, EntitySpawnReason.NATURAL);
                beast.setPos(away, 64, away);
                beast.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.ZERO), EntitySpawnReason.REINFORCEMENT, null);
                helper.assertValueEqual(beast.beastLevel(), Fighter.WILD_LEVEL, "level in " + level.dimension().identifier());
                beast.discard();
            }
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
}
