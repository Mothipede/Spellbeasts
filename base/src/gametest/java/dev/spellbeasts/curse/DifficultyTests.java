package dev.spellbeasts.curse;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** That everything of ours is easier on Normal and on Easy. All numbers in the mod are for Hard. */
public final class DifficultyTests {
    private static final Map<Difficulty, Float> SCALE = Map.of(Difficulty.HARD, 1F, Difficulty.NORMAL, 0.8F, Difficulty.EASY, 0.6F);

    /** Each creature there is, so that a new one can't be forgotten: beasts and bosses, also their rare ones, and the Archivists. */
    @GameTest
    public void everyCreatureHitsLessHardOnEasierDifficulties(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        int creatures = 0;
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            Entity entity = !BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(Spellbeasts.MOD_ID) ? null
                    : type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
            if (!(entity instanceof Mob mob)) {
                continue;
            }
            creatures++;
            // With Extended, curse beasts leave their curse with every blow.
            player.removeAttached(DeathCurse.CURSES);
            player.removeAllEffects();
            for (boolean rare : mob instanceof BeastEntity ? List.of(false, true) : List.of(false)) {
                if (mob instanceof BeastEntity beast) {
                    beast.setRare(rare);
                }
                SCALE.forEach((difficulty, scale) -> assertTakes(helper, player, mob.damageSources().mobAttack(mob), difficulty, 10 * scale,
                        (rare ? "a rare " : "") + type));
            }
        }
        Spellbeasts.LOGGER.info("{} creatures follow the difficulty", creatures);
        helper.assertTrue(creatures > 30, "Found only " + creatures + " creatures");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The game's own rule, which does much more, still goes for its own monsters. */
    @GameTest
    public void otherMonstersFollowTheGame(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Mob zombie = helper.spawn(EntityTypes.ZOMBIE, Fixtures.MIDDLE.add(-2, 0, 0));
        DamageSource blow = zombie.damageSources().mobAttack(zombie);
        assertTakes(helper, player, blow, Difficulty.HARD, 15, "a zombie");
        assertTakes(helper, player, blow, Difficulty.EASY, 6, "a zombie");
        assertTakes(helper, player, player.damageSources().onFire(), Difficulty.EASY, 10, "fire after a zombie");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The fire, the poison and the fall after a blow have nobody's name on them. */
    @GameTest
    public void whatFollowsABlowIsScaledToo(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, Fixtures.MIDDLE.add(2, 0, 0));
        List<DamageSource> following = List.of(player.damageSources().onFire(), player.damageSources().magic(), player.damageSources().fall());
        following.forEach(after -> assertTakes(helper, player, after, Difficulty.EASY, 10, after.getMsgId() + " by itself"));
        player.hurtServer(player.level(), wolf.damageSources().mobAttack(wolf), 1);
        // Also when the beast is dead by then.
        wolf.discard();
        for (DamageSource after : following) {
            SCALE.forEach((difficulty, scale) -> assertTakes(helper, player, after, difficulty, 10 * scale, after.getMsgId() + " after a blow"));
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Slowness and the like are shorter. Poison isn't, because it hurts less instead. */
    @GameTest
    public void effectsAreShorterOnEasierDifficulties(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, Fixtures.MIDDLE.add(2, 0, 0));
        SCALE.forEach((difficulty, scale) -> Fixtures.on(difficulty, helper.getLevel(), () -> {
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100), wolf);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 100), wolf);
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100));
            helper.assertValueEqual(player.getEffect(MobEffects.SLOWNESS).getDuration(), Math.round(100 * scale), "slowness on " + difficulty);
            helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 100, "poison on " + difficulty);
            helper.assertValueEqual(player.getEffect(MobEffects.BLINDNESS).getDuration(), 100, "blindness that isn't from a beast");
        }));
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The curse of a beast that killed somebody is weaker, and follows when the difficulty is changed. */
    @GameTest(maxTicks = 100)
    public void deathCursesAreWeakerOnEasierDifficulties(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        for (Affliction affliction : Affliction.LEFT_BY_ANY) {
            player.setAttached(DeathCurse.CURSES, List.of(new DeathCurse.Curse(RazorbackModule.TYPE.id(), Optional.of(affliction))));
            for (Difficulty difficulty : List.of(Difficulty.HARD, Difficulty.EASY, Difficulty.NORMAL, Difficulty.PEACEFUL)) {
                // On Peaceful like on Easy.
                float scale = SCALE.getOrDefault(difficulty, 0.6F);
                Fixtures.on(difficulty, helper.getLevel(), () -> {
                    affliction.keepOn(player, MobEffectInstance.INFINITE_DURATION);
                    String when = affliction.name() + " on " + difficulty;
                    helper.assertValueEqual(player.getMaxHealth(), affliction == Affliction.GONE_CAT ? 20F - Math.round(4 * scale) : 20F, "most health with " + when);
                    assertNear(helper, player.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            affliction == Affliction.CLINGER ? speed * (1 - 0.15 * scale) : speed, "speed with " + when);
                    assertNear(helper, DeathCurse.exhaustion(player, 1), affliction == Affliction.GLUTTON_HOUND ? 1 + scale : 1, "hunger with " + when);
                });
            }
            Fixtures.run(player, "spellbeasts uncurse");
            helper.assertValueEqual(player.getMaxHealth(), 20F, "most health afterwards");
            assertNear(helper, player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed, "speed afterwards");
        }
        DeathCurseTests.done(helper, player);
    }

    /** What a blow of 10 costs a player without armour. */
    private static void assertTakes(GameTestHelper helper, ServerPlayer player, DamageSource source, Difficulty difficulty, float expected, String from) {
        Fixtures.on(difficulty, helper.getLevel(), () -> {
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            // The blow of a curse beast can take away some of the most health as well.
            float before = player.getHealth();
            player.hurtServer(player.level(), source, 10);
            assertNear(helper, before - player.getHealth(), expected, "damage of " + from + " on " + difficulty);
        });
    }

    private static void assertNear(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01, what + " should be " + expected + ", not " + actual);
    }
}
