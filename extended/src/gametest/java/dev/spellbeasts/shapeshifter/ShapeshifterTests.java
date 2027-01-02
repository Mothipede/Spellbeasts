package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** The fights of the Shifters and of the boss of the bosses, from the first step to what they leave. */
public final class ShapeshifterTests {
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 MIDDLE = new Vec3(12, 2, 12);

    private static ServerPlayer enter(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 6));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100000, 4));
        return player;
    }

    private static <T extends Shapeshifter> T place(GameTestHelper helper, BeastType<T> type) {
        T one = helper.spawn(type.entity(), MIDDLE);
        one.setBeastLevel(Fighter.WILD_LEVEL);
        return one;
    }

    /** Beats every shape as soon as it has fought for a moment, then the Shifter, and notes what it has turned into. */
    private static void fight(GameTestHelper helper, ServerPlayer player, Shapeshifter one, List<BeastType<?>> met, Set<BeastType<?>> attacked, int shapeFightsFor) {
        int[] since = {0};
        BeastEntity[] last = {null};
        helper.onEachTick(() -> {
            if (!one.isAlive()) {
                return;
            }
            BeastEntity shape = one.shape();
            if (shape != null && shape != last[0]) {
                last[0] = shape;
                since[0] = 0;
                met.add(shape.beastType());
                helper.assertTrue(one.isInvisible() && !one.isPickable(), "Only the shape is there");
            }
            if (shape != null) {
                if (shape.currentAttack() != null) {
                    attacked.add(shape.beastType());
                }
                if (++since[0] > shapeFightsFor) {
                    Fixtures.kill(player, shape);
                }
            } else if (one instanceof Founder founder ? founder.isItself() : one.isOpen() && met.size() >= 2 && ++since[0] > shapeFightsFor + 40) {
                // The Founder only dies of it once its bosses are beaten.
                Fixtures.kill(player, one);
            }
        });
    }

    /** Each piece can be won: the Shifter turns into beasts of its lands and leaves its piece, once. */
    @GameTest(structure = ARENA, maxTicks = 1500)
    public void leavesItsPiece(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Shapeshifter one = place(helper, ShapeshifterModule.SHAPESHIFTER);
        one.setLands(Lands.RED_FOREST);
        List<BeastType<?>> met = new ArrayList<>();
        fight(helper, player, one, met, new HashSet<>(), 60);
        helper.succeedWhen(() -> {
            helper.assertFalse(one.isAlive(), "It is still alive after " + met);
            helper.assertTrue(met.size() >= 2 && Lands.RED_FOREST.beasts().containsAll(met), "It turned into " + met);
            List<ItemEntity> pieces = helper.getLevel().getEntitiesOfClass(ItemEntity.class, one.getBoundingBox().inflate(16), item -> item.getItem().is(Lands.PIECES));
            helper.assertTrue(pieces.size() == 1 && pieces.getFirst().getItem().is(Lands.RED_FOREST.piece()), "It left " + pieces);
            Bestiary known = Bestiary.of(player);
            helper.assertTrue(known.knows(WildFinds.piece(Lands.RED_FOREST)) && known.knows(WildFinds.SHAPESHIFTER), "The bestiary knows " + known.finds());
            helper.assertTrue(met.stream().allMatch(type -> known.knows(WildFinds.shape(Lands.RED_FOREST, type))), "The bestiary knows " + known.finds() + " of " + met);
            List<ItemEntity> pages = helper.getLevel().getEntitiesOfClass(ItemEntity.class, one.getBoundingBox().inflate(16), item -> item.getItem().is(LorePageItem.ITEM));
            helper.assertTrue(!pages.isEmpty() || known.knows(Bestiary.lorePage(WildFinds.ARENAS_PAGE)) || known.knows(Bestiary.lorePage(WildFinds.THOSE_IN_WHITE)), "It left no lore page");
            pages.forEach(ItemEntity::discard);
            pieces.forEach(ItemEntity::discard);
            Fixtures.leave(player);
        });
    }

    /** All six spell bosses, itself, and the last level for whoever beats it the first time. */
    @GameTest(structure = ARENA, maxTicks = 2500)
    public void founderTurnsIntoAllSpellBosses(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Founder founder = place(helper, ShapeshifterModule.FOUNDER);
        List<BeastType<?>> met = new ArrayList<>();
        fight(helper, player, founder, met, new HashSet<>(), 100);
        helper.succeedWhen(() -> {
            helper.assertFalse(founder.isAlive(), "It is still alive after " + met);
            helper.assertValueEqual(met.size(), Lands.values().length, "its shapes " + met);
            helper.assertValueEqual(Set.copyOf(met), java.util.Arrays.stream(Lands.values()).<BeastType<?>>map(Lands::spellBoss).collect(java.util.stream.Collectors.toSet()), "its shapes");
            helper.assertTrue(LastLevel.has(player), "The first win gives the last level");
            helper.assertTrue(Fixtures.has(player, "founder"), "and the advancement");
            Fixtures.leave(player);
        });
    }

    /**
     * It leaves a boss after a while, makes a move or two itself while blows hardly hurt it, and turns into another boss. The first one
     * comes back with the health that it had left.
     */
    @GameTest(structure = ARENA, maxTicks = 8000)
    public void founderGoesBackAndForth(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        // Two of them, because a boss has more health for each player.
        ServerPlayer friend = enter(helper);
        Founder founder = place(helper, ShapeshifterModule.FOUNDER);
        Map<BeastType<?>, Float> left = new HashMap<>();
        BeastEntity[] now = {null};
        int[] moves = {0};
        Attack[] move = {null};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            friend.setHealth(friend.getMaxHealth());
            BeastEntity shape = founder.shape();
            if (shape != null && shape == now[0]) {
                // The Quiet One mends itself in between, and keeps that.
                left.put(shape.beastType(), shape.getHealth() / shape.getMaxHealth());
            } else if (shape != null) {
                Float before = left.get(shape.beastType());
                if (before != null) {
                    float share = shape.getHealth() / shape.getMaxHealth();
                    helper.assertTrue(Math.abs(share - before) < 0.01F, "It came back with " + share + " of its health instead of " + before);
                    founder.discard();
                    Fixtures.leave(player);
                    Fixtures.leave(friend);
                    helper.succeed();
                    return;
                }
                helper.assertTrue(now[0] == null || moves[0] >= 1 && moves[0] <= 2, "It made " + moves[0] + " moves in between");
                shape.setHealth(shape.getMaxHealth() * 0.5F);
                left.put(shape.beastType(), shape.getHealth() / shape.getMaxHealth());
                now[0] = shape;
                moves[0] = 0;
            } else if (founder.isItself()) {
                if (founder.currentAttack() != null && founder.currentAttack() != move[0]) {
                    moves[0]++;
                }
                if (founder.tickCount % 20 == 0) {
                    float before = founder.getHealth();
                    founder.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 40);
                    helper.assertTrue(before - founder.getHealth() <= 4.01F, "A blow of 40 took " + (before - founder.getHealth()));
                }
                move[0] = founder.currentAttack();
            }
        });
    }

    /** Beaten, it kneels and fades instead of being gone at once. The explosion after that breaks nothing and hurts nobody. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void founderFadesAway(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        player.removeAllEffects();
        Founder founder = place(helper, ShapeshifterModule.FOUNDER);
        BlockPos floor = BlockPos.containing(MIDDLE).below();
        founder.kill(helper.getLevel());
        helper.startSequence()
                .thenExecuteAfter(Founder.BURSTS_AT - 5, () -> helper.assertFalse(founder.isRemoved(), "It is gone before the light bursts"))
                .thenExecuteAfter(Founder.GOES_OUT_FOR + 10, () -> {
                    helper.assertTrue(founder.isRemoved(), "It is still there");
                    helper.assertBlockPresent(Blocks.STONE, floor);
                    helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "the player's health");
                    Fixtures.leave(player);
                })
                .thenSucceed();
    }

    /** The last stones land when the attack is already over, and their marks have to stay until then. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void marksStayUntilTheStonesLand(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Founder founder = place(helper, ShapeshifterModule.FOUNDER);
        founder.setLands(Lands.RED_FOREST);
        founder.enter(Shapeshifter.State.ITSELF);
        founder.setTarget(player);
        Poses.attack(founder, Founder.RAIN);
        Set<GroundMark> marks = new HashSet<>();
        helper.onEachTick(() -> {
            marks.addAll(helper.getLevel().getEntitiesOfClass(GroundMark.class, helper.getBounds()));
            marks.forEach(mark -> helper.assertTrue(!mark.isRemoved() || mark.left(mark.tickCount) <= 1, "A mark went away " + mark.left(mark.tickCount) + " ticks early"));
        });
        helper.runAfterDelay(Founder.RAIN.length() + 30, () -> {
            helper.assertTrue(marks.size() >= 5, "Only " + marks.size() + " stones fell");
            founder.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /**
     * Every part of the Bookwild has lands of its own, and their beasts exist. The Nether has only three, so its Shifter
     * turns into the first of them twice.
     */
    @GameTest
    public void everyPlaceHasItsBeasts(GameTestHelper helper) {
        var bookwild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        Set<Lands> found = new HashSet<>();
        for (var biome : bookwild.getChunkSource().getGenerator().getBiomeSource().possibleBiomes()) {
            helper.assertTrue(Lands.of(biome) != null, "No lands for " + biome);
            found.add(Lands.of(biome));
        }
        helper.assertValueEqual(found.size(), Lands.values().length - 1, "places above the caves");
        for (Lands lands : Lands.values()) {
            helper.assertTrue(!lands.beasts().contains(null) && lands.beasts().size() >= 3 && lands.beasts().size() <= 6, lands + " has " + lands.beasts());
        }
        helper.succeed();
    }

    /** Whoever leaves or dies finds it waiting again, unhurt and with nothing left of the fight. */
    @GameTest(structure = ARENA, environment = "spellbeasts_test:alone", maxTicks = 400)
    public void waitsAgainWhenNobodyIsLeft(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        ServerPlayer other = Fixtures.player(helper, MIDDLE.add(3, 0, 6));
        Shapeshifter one = place(helper, ShapeshifterModule.SHAPESHIFTER);
        one.setLands(Lands.GOLDEN_PLAINS);
        float alone = one.getMaxHealth();
        BeastEntity[] shape = {null};
        helper.startSequence().thenWaitUntil(() -> {
            shape[0] = one.shape();
            helper.assertTrue(shape[0] != null, "It should have woken");
            helper.assertTrue(one.getMaxHealth() > alone, "Two players should make it stronger");
        }).thenExecute(() -> {
            Fixtures.leave(player);
            Fixtures.leave(other);
        }).thenWaitUntil(() -> {
            helper.assertTrue(one.isWaiting() && !one.isInvisible(), "It should wait again");
            helper.assertTrue(shape[0].isRemoved(), "The beast should be gone");
            helper.assertValueEqual(one.getMaxHealth(), alone, "health for the next player");
            helper.assertValueEqual(one.getHealth(), alone, "health");
        }).thenSucceed();
    }

    /** Saved in the middle of a fight, it stands where its shape was. It has to wait in the middle, or nobody could wake it. */
    @GameTest(structure = ARENA, environment = "spellbeasts_test:alone", maxTicks = 400)
    public void waitsInTheMiddleAfterARestart(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Shapeshifter one = place(helper, ShapeshifterModule.SHAPESHIFTER);
        one.setLands(Lands.GOLDEN_PLAINS);
        Shapeshifter[] again = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.shape() != null, "It should have woken")).thenExecute(() -> {
            one.setPos(one.position().add(7, 0, 0));
            TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            one.saveWithoutId(saved);
            one.discard();
            Fixtures.leave(player);
            again[0] = (Shapeshifter) EntityType.create(ShapeshifterModule.SHAPESHIFTER.entity(), TagValueInput.create(ProblemReporter.DISCARDING,
                    helper.getLevel().registryAccess(), saved.buildResult()), helper.getLevel(), EntitySpawnReason.LOAD).orElseThrow();
            helper.getLevel().addFreshEntity(again[0]);
        }).thenIdle(3).thenExecute(() -> {
            helper.assertTrue(again[0].isWaiting() && !again[0].isInvisible(), "It should wait again");
            helper.assertTrue(again[0].position().closerThan(helper.absoluteVec(MIDDLE), 0.1), "It waits at " + helper.relativeVec(again[0].position()));
        }).thenSucceed();
    }

    /** No shape just stands there: each of them attacks on dry, flat ground, without its pack and its lair. */
    /** Each Shifter has rare beasts of its own, three in ten of its list, and keeps them. */
    @GameTest
    public void eachShifterHasItsOwnRareBeasts(GameTestHelper helper) {
        for (Lands lands : Lands.values()) {
            Set<BeastType<?>> rareForAny = new HashSet<>();
            int wanted = lands.beasts().size() < 5 ? 1 : 2;
            for (int i = 0; i < 100; i++) {
                Shapeshifter one = ShapeshifterModule.SHAPESHIFTER.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
                one.setLands(lands);
                List<BeastType<?>> rare = List.copyOf(one.rareShapes());
                helper.assertValueEqual(rare.size(), wanted, "rare beasts of " + lands);
                helper.assertTrue(rare.equals(one.rareShapes()), "It should keep its rare beasts");
                rareForAny.addAll(rare);
            }
            helper.assertValueEqual(rareForAny.size(), lands.beasts().size(), "beasts of " + lands + " that can be rare");
        }
        helper.succeed();
    }

    /** A shape is a boss as well. The Goldwing also has to come down when it staggers. */
    @GameTest
    public void noTrickOpensAShapeButItStaggers(GameTestHelper helper) {
        Fixtures.floor(helper);
        Vec3 place = new Vec3(4, 3, 4);
        ServerPlayer player = Fixtures.player(helper, place.add(0, 0, 2));
        BeastEntity shape = Fixtures.beast(helper, GoldwingModule.TYPE, 3, place);
        helper.assertTrue(shape.open(20), "A trick opens an ordinary one");
        shape.discard();
        shape = helper.spawn(GoldwingModule.TYPE.entity(), place);
        ExtendedFixtures.borrow(shape);
        shape.setNoGravity(true);
        helper.assertFalse(shape.open(20), "A shape has no trick");
        shape.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), shape.getMaxHealth() / 4);
        helper.assertTrue(shape.isOpen() && !shape.isNoGravity(), "It should stagger and fall");
        shape.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(structure = ARENA, maxTicks = 6000)
    public void everyShapeAttacks(GameTestHelper helper) {
        ServerPlayer player = enter(helper);
        Shapeshifter stand = place(helper, ShapeshifterModule.SHAPESHIFTER);
        stand.setLands(Lands.CAVES);
        stand.discard();
        List<BeastType<?>> left = new ArrayList<>();
        for (Lands lands : Lands.values()) {
            lands.beasts().stream().filter(type -> !left.contains(type)).forEach(left::add);
        }
        BeastEntity[] now = {null};
        int[] since = {0};
        List<String> idle = new ArrayList<>();
        helper.onEachTick(() -> {
            if (now[0] != null && (now[0].currentAttack() != null || ++since[0] > 300)) {
                if (now[0].currentAttack() == null) {
                    idle.add(now[0].beastType().id().getPath());
                }
                now[0].discard();
                now[0] = null;
            }
            if (now[0] == null && !left.isEmpty()) {
                BeastEntity next = helper.spawn(left.removeFirst().entity(), MIDDLE.add(0, 0, -4));
                dev.spellbeasts.beast.ExtendedBeast.of(next).standFor(stand);
                next.setBeastLevel(4);
                next.setTarget(player);
                now[0] = next;
                since[0] = 0;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(left.isEmpty() && now[0] == null, left.size() + " to go");
            helper.assertTrue(idle.isEmpty(), "These never attacked: " + idle);
            Fixtures.leave(player);
        });
    }
}
