package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.beast.mendingstag.MendingHind;
import dev.spellbeasts.beast.mendingstag.MendingStag;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.Instruments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Bramblehorn: its attacks, its powers, and the herd that the add-on gives back to it. */
public final class MendingStagTests {
    /** Where the stag stands in the attack tests. It looks along the z axis. */
    private static final Vec3 START = new Vec3(4, 2, 1);
    /** Every hind heals once in this many ticks. */
    private static final int ONE_HEALING = 20;
    /** What one hind gives a stag of level III at once. */
    private static final float HEALING = Fixtures.healthOf(MendingStagModule.TYPE) * 0.015F;
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";

    // Attacks

    @GameTest(maxTicks = 60)
    public void tossHitsWhoStaysClose(GameTestHelper helper) {
        attack(helper, "antler_toss", new Vec3(4, 2, 3.5), null, 16, 19);
    }

    @GameTest(maxTicks = 60)
    public void tossMissesWhoStepsBack(GameTestHelper helper) {
        attack(helper, "antler_toss", new Vec3(4, 2, 3.5), new Vec3(4, 2, 6.5), 0, 0);
    }

    @GameTest(maxTicks = 60)
    public void vaultKicksWhoStaysBehind(GameTestHelper helper) {
        attack(helper, "vault_kick", new Vec3(4, 2, 4), null, 26, 27);
    }

    @GameTest(maxTicks = 60)
    public void vaultMissesWhoRunsUnderIt(GameTestHelper helper) {
        attack(helper, "vault_kick", new Vec3(4, 2, 4), new Vec3(4, 2, 1), 0, 0);
    }

    @GameTest(maxTicks = 60)
    public void tiltHitsWhoStandsInItsWay(GameTestHelper helper) {
        attack(helper, "tilt", new Vec3(4, 2, 6), null, 20, 30);
    }

    @GameTest(maxTicks = 60)
    public void tiltMissesWhoStepsAside(GameTestHelper helper) {
        attack(helper, "tilt", new Vec3(4, 2, 6), new Vec3(6.5, 2, 6), 0, 0);
    }

    /**
     * Runs one attack against a player. Checks that it hits between these two ticks, counted from its start, or that it
     * never hits if the player moves to {@code dodge} when the aim has locked.
     */
    private static void attack(GameTestHelper helper, String name, Vec3 at, Vec3 dodge, int from, int to) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, at);
        BeastEntity stag = Fixtures.beast(helper, MendingStagModule.TYPE, 3, START);
        stag.setNoAi(false);
        stag.setTarget(player);
        Attack attack = named(name);
        int[] tick = {0};
        int[] hitAt = {-1};
        Poses.attack(stag, attack);
        helper.onEachTick(() -> {
            player.setOnGround(true);
            if (dodge != null && tick[0] == attack.windUp() - 4) {
                Vec3 pos = helper.absoluteVec(dodge);
                player.snapTo(pos.x, pos.y, pos.z);
            }
            if (hitAt[0] < 0 && player.getHealth() < player.getMaxHealth()) {
                hitAt[0] = tick[0];
            }
            tick[0]++;
        });
        helper.runAfterDelay(attack.windUp() + attack.active() + 3, () -> {
            if (dodge == null) {
                // The test counts one tick more or less than the stag, depending on who goes first.
                helper.assertValueInBetween(from, hitAt[0], to + 1, "tick of the hit");
                helper.assertValueEqual(player.getMaxHealth() - player.getHealth(), attack.damage(), "damage");
            } else {
                helper.assertValueEqual(hitAt[0], -1, "tick of the hit");
            }
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static Attack named(String name) {
        return MendingStagModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
    }

    @GameTest(maxTicks = 60)
    public void whirlHitsWhoeverIsNear(GameTestHelper helper) {
        attack(helper, "whirl", new Vec3(4, 2, 4), null, 18, 19);
    }

    /** The brambles drag whoever they catch in front of the antlers, which come at once. */
    @GameTest(maxTicks = 100)
    public void whirlDragsInForTheToss(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4.8));
        BeastEntity stag = Fixtures.beast(helper, MendingStagModule.TYPE, 3, START);
        stag.setRare(true);
        stag.setNoAi(false);
        stag.setTarget(player);
        Poses.attack(stag, named("whirl"));
        helper.runAfterDelay(26, () -> {
            helper.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "The brambles should hold the player");
            helper.assertTrue(player.getDeltaMovement().z < -0.1, "They should pull towards the stag, not " + player.getDeltaMovement());
        });
        helper.runAfterDelay(42, () -> {
            helper.assertValueEqual(stag.currentAttack(), named("antler_toss"), "what follows");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void whirlMissesWhoStepsBack(GameTestHelper helper) {
        attack(helper, "whirl", new Vec3(4, 2, 4), new Vec3(4, 2, 7), 0, 0);
    }

    @GameTest(maxTicks = 60)
    public void roarHitsWhoStandsBeforeIt(GameTestHelper helper) {
        attack(helper, "roar", new Vec3(4, 2, 6), null, 22, 23);
    }

    @GameTest(maxTicks = 60)
    public void roarMissesWhoGetsBesideIt(GameTestHelper helper) {
        attack(helper, "roar", new Vec3(4, 2, 4), new Vec3(7, 2, 1), 0, 0);
    }

    @GameTest(maxTicks = 80)
    public void aTossTearsTheShieldAside(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 3.5));
        BeastEntity stag = Fixtures.beast(helper, MendingStagModule.TYPE, 3, START);
        ItemStack shield = new ItemStack(Items.SHIELD);
        raiseShield(helper, player, shield);
        helper.runAfterDelay(8, () -> {
            stag.setNoAi(false);
            stag.setTarget(player);
            Poses.attack(stag, named("antler_toss"));
        });
        helper.runAfterDelay(34, () -> {
            helper.assertTrue(player.getCooldowns().isOnCooldown(shield), "The shield should be down");
            helper.assertFalse(stag.isOpen(), "Only a tilt gets stuck");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void theStampsRingHitsWhoDoesNotJump(GameTestHelper helper) {
        attack(helper, "stamp", new Vec3(4, 2, 5), null, 19, 32);
    }

    /** Brambles grow out of its tracks, and one blow cuts them. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void aRareOneRunsRoundItsTargetAndFencesItIn(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Vec3 middle = Arena.CENTRE;
        BeastEntity stag = Fixtures.beast(helper, MendingStagModule.TYPE, 3, middle.add(0, 0, 5));
        stag.setRare(true);
        stag.setNoAi(false);
        stag.setTarget(player);
        Attack briars = named("briars");
        Poses.attack(stag, briars);
        helper.runAfterDelay(briars.windUp() + briars.active() + 2, () -> {
            List<Show> thorns = helper.getLevel().getEntitiesOfClass(Show.class, player.getBoundingBox().inflate(9));
            helper.assertTrue(thorns.size() >= 9, thorns.size() + " brambles");
            helper.assertTrue(thorns.stream().allMatch(one -> one.distanceTo(player) > 3), "They should stand round it, not on it");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of who stands still");
            thorns.getFirst().hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1);
            helper.assertTrue(thorns.getFirst().isRemoved(), "One blow should cut a bramble");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Only a rare one roars and grows brambles, and in a long fight it does both. */
    @GameTest(structure = ARENA, maxTicks = 5000)
    public void aRareOneHasTwoMoreAttacks(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, MendingStagModule.TYPE, true, 4800);
    }

    @GameTest(structure = ARENA, maxTicks = 1500)
    public void aUsualOneNeverUsesThem(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, MendingStagModule.TYPE, false, 1400);
    }

    /** Holds a shield up towards the stag. A player without a client has to be ticked by hand for it to come up. */
    private static void raiseShield(GameTestHelper helper, ServerPlayer player, ItemStack shield) {
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        player.startUsingItem(InteractionHand.OFF_HAND);
        player.setYRot(180);
        player.setYHeadRot(180);
        helper.onEachTick(player::doTick);
    }

    @GameTest(maxTicks = 140)
    public void shieldStopsATiltAndOpensIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 6));
        BeastEntity stag = Fixtures.beast(helper, MendingStagModule.TYPE, 3, START);
        raiseShield(helper, player, new ItemStack(Items.SHIELD));
        helper.runAfterDelay(8, () -> {
            stag.setNoAi(false);
            stag.setTarget(player);
            Poses.attack(stag, named("tilt"));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(stag.isOpen(), "The shield should have opened it");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health behind the shield");
        });
        helper.runAfterDelay(105, () -> {
            helper.assertFalse(stag.isOpen(), "It should be open for 60 ticks only");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The herd

    /** One long test and not many short ones, because every herd nearby hears the same horn. */
    @GameTest(maxTicks = 1200)
    public void hindsHealUntilTheyKneelOrScatter(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        MendingStag stag = stag(helper, MIDDLE);
        List<MendingHind> hinds = List.of(hind(helper, stag, MIDDLE.add(2, 0, 0)), hind(helper, stag, MIDDLE.add(0, 0, 2)),
                hind(helper, stag, MIDDLE.add(-2, 0, 0)));
        BlockPos bell = new BlockPos(1, 2, 6);
        List<Long> tilts = new ArrayList<>();
        boolean[] wasTilting = {false};
        helper.setBlock(bell, Blocks.BELL);
        helper.startSequence()
                .thenExecute(() -> {
                    stag.setHealth(20);
                    // Too far away to be heard. Straight up, where no other test is.
                    helper.getLevel().gameEvent(player, GameEvent.INSTRUMENT_PLAY, stag.blockPosition().above(20));
                })
                .thenExecuteAfter(ONE_HEALING, () -> {
                    assertHealth(helper, stag, 20 + 3 * HEALING, "three hinds");
                    helper.assertTrue(hinds.stream().allMatch(hind -> hind.healedStag() == stag), "All should show their line");
                    hurt(helper, hinds.getFirst(), 1000);
                    helper.assertTrue(hinds.getFirst().isAlive(), "A hind can't die");
                    helper.assertTrue(hinds.getFirst().healedStag() == null, "The line should be gone");
                    stag.setHealth(20);
                })
                .thenExecuteAfter(ONE_HEALING, () -> {
                    assertHealth(helper, stag, 20 + 2 * HEALING, "two hinds");
                    helper.assertFalse(hurt(helper, hinds.getFirst(), 1000), "Kneeling she can't be hurt again");
                })
                .thenExecuteAfter(100, () -> {
                    helper.assertValueEqual(hinds.getFirst().getHealth(), hinds.getFirst().getMaxHealth(), "her health when she is up again");
                    ItemStack horn = InstrumentItem.create(Items.GOAT_HORN, helper.getLevel().registryAccess()
                            .lookupOrThrow(Registries.INSTRUMENT).getOrThrow(Instruments.PONDER_GOAT_HORN));
                    player.setItemInHand(InteractionHand.MAIN_HAND, horn);
                    horn.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
                    stag.setHealth(20);
                })
                .thenExecuteAfter(150, () -> {
                    assertHealth(helper, stag, 20, "no hind after the horn");
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(stag.getHealth() > 20, "They should be back after 160 ticks");
                    ((BellBlock) Blocks.BELL).attemptToRing(helper.getLevel(), helper.absolutePos(bell), Direction.NORTH);
                    stag.setHealth(20);
                })
                .thenExecuteAfter(150, () -> {
                    assertHealth(helper, stag, 20, "no hind after the bell");
                    stag.setHealth(stag.getMaxHealth());
                })
                .thenExecuteAfter(40, () -> {
                    Vec3 middle = helper.absoluteVec(MIDDLE);
                    stag.snapTo(middle.x, middle.y, middle.z);
                    stag.setNoAi(false);
                    stag.setTarget(player);
                    helper.onEachTick(() -> player.setHealth(player.getMaxHealth()));
                })
                .thenExecuteFor(150, () -> helper.assertFalse(isTilting(stag), "No tilt while it has its hinds"))
                .thenExecute(() -> {
                    hinds.forEach(hind -> hind.setNoAi(false));
                    player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
                    helper.onEachTick(() -> {
                        if (isTilting(stag) && (tilts.isEmpty() || !wasTilting[0])) {
                            tilts.add(helper.getTick());
                        }
                        wasTilting[0] = isTilting(stag);
                    });
                })
                // Nothing but this floor is there to run on. The nearest one starts 3 blocks away.
                .thenWaitUntil(() -> helper.assertTrue(hinds.stream().allMatch(hind -> hind.distanceTo(player) > 5),
                        "They should run away, but are at " + hinds.stream().map(hind -> helper.relativeVec(hind.position())).toList()))
                .thenWaitUntil(() -> helper.assertTrue(tilts.size() >= 3, "Alone it should tilt three times, not " + tilts.size()))
                // Each takes 60 ticks at most, with 4 in between. After the third it would rest for 60.
                .thenExecute(() -> helper.assertTrue(tilts.get(2) - tilts.get(0) < 140, "The three should follow each other: " + tilts))
                .thenExecute(() -> Fixtures.leave(player))
                .thenSucceed();
    }

    private static boolean isTilting(MendingStag stag) {
        return stag.currentAttack() == named("tilt");
    }

    @GameTest
    public void dropsMoreWithLooting(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MendingStag stag = stag(helper, MIDDLE);
        IntSummaryStatistics plain = leather(player, stag);
        helper.assertValueEqual(plain.getMin(), 1, "least leather");
        helper.assertValueEqual(plain.getMax(), 3, "most leather");
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        helper.assertValueEqual(leather(player, stag).getMax(), 6, "most leather with Looting III");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The leather of 500 kills. Checks the flowers on the way. */
    private static IntSummaryStatistics leather(ServerPlayer player, MendingStag stag) {
        LootParams params = new LootParams.Builder(player.level()).withParameter(LootContextParams.THIS_ENTITY, stag)
                .withParameter(LootContextParams.ORIGIN, stag.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().playerAttack(player))
                .withParameter(LootContextParams.ATTACKING_ENTITY, player)
                .create(LootContextParamSets.ENTITY);
        LootTable table = player.level().getServer().reloadableRegistries().getLootTable(stag.getLootTable().orElseThrow());
        return IntStream.range(0, 500).map(roll -> {
            int leather = 0;
            int flowers = 0;
            for (ItemStack drop : table.getRandomItems(params)) {
                if (drop.is(Items.LEATHER)) {
                    leather += drop.getCount();
                } else {
                    flowers += drop.getCount();
                }
            }
            if (flowers < 1 || flowers > 3) {
                throw new IllegalStateException(flowers + " flowers");
            }
            return leather;
        }).summaryStatistics();
    }

    @GameTest(maxTicks = 100)
    public void attacksOnSight(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MendingStag stag = stag(helper, MIDDLE.add(3, 0, 0));
        stag.setNoAi(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(stag.getTarget() == player, "It should go for whoever it sees");
            Fixtures.leave(player);
        });
    }

    // Long enough for her to calm down if the horn of the test above has scared her.
    @GameTest(maxTicks = 500)
    public void runsToAHindOnceAtLowHealth(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        MendingStag stag = stag(helper, new Vec3(2, 2, 2));
        // Out of the range of an attack on the way.
        hind(helper, stag, new Vec3(6.5, 2, 6.5));
        stag.setNoAi(false);
        stag.setTarget(player);
        stag.setHealth(10);
        // How much it got in a single tick. She also heals it slowly, by 2.55 at a time.
        float[] before = {10};
        float[] most = {0};
        helper.onEachTick(() -> {
            most[0] = Math.max(most[0], stag.getHealth() - before[0]);
            before[0] = stag.getHealth();
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(most[0] >= Fixtures.healthOf(MendingStagModule.TYPE) * 0.18F, "It should get a fifth of its health from her at once"))
                .thenExecute(() -> {
                    stag.setHealth(10);
                    before[0] = 10;
                    most[0] = 0;
                })
                .thenExecuteAfter(100, () -> {
                    helper.assertTrue(most[0] < 30, "Only once");
                    Fixtures.leave(player);
                })
                .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void fightsOnIfItCannotGetToAHind(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(3, 2, 3));
        MendingStag stag = stag(helper, new Vec3(1.5, 2, 1.5));
        for (int y = 2; y < 5; y++) {
            helper.setBlock(6, y, 6, Blocks.STONE);
        }
        hind(helper, stag, new Vec3(6.5, 5, 6.5));
        stag.setNoAi(false);
        stag.setTarget(player);
        stag.setHealth(5);
        helper.succeedWhen(() -> {
            helper.assertTrue(stag.currentAttack() != null, "It should attack instead of waiting below her");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 200)
    public void comesLookingWhenItLosesSight(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 7.3));
        for (int x = 0; x < 5; x++) {
            for (int y = 2; y < 6; y++) {
                helper.setBlock(x, y, 4, Blocks.STONE);
            }
        }
        MendingStag stag = stag(helper, new Vec3(1.5, 2, 0.8));
        stag.setNoAi(false);
        stag.setTarget(player);
        helper.runAfterDelay(1, () -> helper.assertFalse(stag.hasLineOfSight(player), "The wall should hide the player"));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 5 && stag.hasLineOfSight(player), "It should have walked round the wall");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 100)
    public void hindsFollowTheirStag(GameTestHelper helper) {
        Fixtures.floor(helper);
        MendingStag stag = stag(helper, new Vec3(0.8, 2, 0.8));
        MendingHind hind = hind(helper, stag, new Vec3(7.2, 2, 7.2));
        hind.setNoAi(false);
        helper.succeedWhen(() -> helper.assertTrue(hind.distanceTo(stag) < 4.5, "She should come closer"));
    }

    @GameTest(maxTicks = 40)
    public void aLoadedHindStillKnowsItsStag(GameTestHelper helper) {
        Fixtures.floor(helper);
        MendingStag stag = stag(helper, MIDDLE);
        stag.setHealth(20);
        MendingHind saved = hind(helper, stag, MIDDLE.add(2, 0, 0));
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        saved.saveWithoutId(output);
        saved.discard();
        MendingHind loaded = MendingStagModule.HIND.create(helper.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
        helper.getLevel().addFreshEntity(loaded);
        helper.runAfterDelay(ONE_HEALING + 1, () -> {
            helper.assertTrue(loaded.healedStag() == stag, "She should go on healing it");
            helper.succeed();
        });
    }

    @GameTest
    public void appearsWithoutHinds(GameTestHelper helper) {
        Fixtures.floor(helper);
        MendingStag stag = helper.spawn(MendingStagModule.TYPE.entity(), MIDDLE, EntitySpawnReason.SPAWN_ITEM_USE);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(MendingHind.class, stag.getBoundingBox().inflate(8)).isEmpty(),
                    "In the base mod it is a loner");
            helper.succeed();
        });
    }

    static MendingStag stag(GameTestHelper helper, Vec3 at) {
        return (MendingStag) Fixtures.beast(helper, MendingStagModule.TYPE, 3, at);
    }

    /** A hind that stays where she is. */
    static MendingHind hind(GameTestHelper helper, MendingStag stag, Vec3 at) {
        MendingHind hind = helper.spawn(MendingStagModule.HIND, at);
        hind.setNoAi(true);
        hind.join(stag);
        return hind;
    }

    static boolean hurt(GameTestHelper helper, LivingEntity victim, float amount) {
        return victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), amount);
    }

    static void assertHealth(GameTestHelper helper, LivingEntity entity, float expected, String what) {
        helper.assertTrue(Math.abs(entity.getHealth() - expected) < 0.01, what + ": expected " + expected + " HP, got " + entity.getHealth());
    }
}
