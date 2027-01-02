package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.icebear.IceBear;
import dev.spellbeasts.beast.icebear.IceBearModule;
import dev.spellbeasts.boss.Show;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Icemaul's coat of ice, what melts it, and each of its attacks. */
public final class IceBearTests {
    /** Where its slides start. It looks to the south. */
    private static final Vec3 START = new Vec3(4, 2, 1.5);

    // The trick

    @GameTest(maxTicks = 300)
    public void aTorchMeltsTheCoatForAWhile(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(2, 0, 0));
        IceBear bear = (IceBear) Fixtures.beast(helper, IceBearModule.TYPE, 3, MIDDLE);
        Fixtures.hold(player, Items.DIAMOND_SWORD);
        loses(helper, player, bear, 6, "of 10 through the ice");
        helper.assertFalse(bear.isBare() || bear.isOpen(), "A cold sword does nothing to the ice");
        Fixtures.hold(player, Items.TORCH);
        loses(helper, player, bear, 6, "of the blow that melts the ice");
        helper.assertTrue(bear.isBare() && bear.isOpen(), "A torch melts it");
        Fixtures.hold(player, Items.DIAMOND_SWORD);
        loses(helper, player, bear, 20, "of 10 while it is open");
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(bear.isBare() && !bear.isOpen(), "It stands again, but without its ice");
            loses(helper, player, bear, 10, "of 10 without the ice");
        });
        helper.runAtTickTime(200, () -> helper.assertTrue(bear.isBare(), "Not yet"));
        helper.runAtTickTime(240, () -> {
            helper.assertFalse(bear.isBare(), "The ice has grown again");
            loses(helper, player, bear, 6, "of 10 through the new ice");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Hits it for 10 and checks what it loses. */
    private static void loses(GameTestHelper helper, ServerPlayer player, IceBear bear, float expected, String what) {
        float before = bear.getHealth();
        bear.damageCooldownTime = 0;
        bear.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10);
        helper.assertValueEqual(Math.round((before - bear.getHealth()) * 10), Math.round(expected * 10), "tenths lost, " + what);
    }

    @GameTest(maxTicks = 60)
    public void fireUnderItsFeetMeltsTheCoat(GameTestHelper helper) {
        Fixtures.floor(helper);
        IceBear bear = (IceBear) Fixtures.beast(helper, IceBearModule.TYPE, 3, new Vec3(4.5, 2, 4.5));
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.NETHERRACK);
        helper.setBlock(new BlockPos(4, 2, 4), Blocks.FIRE);
        helper.succeedWhen(() -> helper.assertTrue(bear.isBare() && bear.isOpen(), "The fire should melt it"));
    }

    @GameTest(maxTicks = 400)
    public void theIceWaitsUntilTheFireIsOut(GameTestHelper helper) {
        Fixtures.floor(helper);
        IceBear bear = (IceBear) Fixtures.beast(helper, IceBearModule.TYPE, 3, MIDDLE);
        bear.igniteForTicks(260);
        helper.runAtTickTime(250, () -> helper.assertTrue(bear.isBare(), "It can't freeze over while it burns"));
        helper.runAtTickTime(275, () -> {
            helper.assertFalse(bear.isBare(), "Now it can");
            helper.succeed();
        });
    }

    // Attacks

    @GameTest(maxTicks = 60)
    public void theSecondPawFollowsAndThrows(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE.add(0, 0, 2.5));
        IceBear bear = attack(helper, IceBearModule.TYPE.attacks().get(0).name(), MIDDLE.add(0, 0, -1.5), false);
        helper.runAtTickTime(15, () -> helper.assertValueEqual(golem.getHealth(), 100F, "health during the wind-up"));
        helper.runAtTickTime(22, () -> helper.assertValueEqual(golem.getHealth(), 90F, "health after the first paw"));
        helper.runAtTickTime(45, () -> {
            helper.assertValueEqual(golem.getHealth(), 78F, "health after the second paw");
            helper.assertValueEqual(bear.currentAttack().name(), "other_paw", "attack");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theSlideHitsOnlyWhatIsInItsWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity inTheWay = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4, 2, 5));
        inTheWay.setHealth(10);
        LivingEntity aside = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(6.6, 2, 5));
        attack(helper, "slide", START, false);
        helper.runAtTickTime(20, () -> helper.assertTrue(inTheWay.isAlive(), "Not during the wind-up"));
        helper.runAtTickTime(44, () -> {
            helper.assertFalse(inTheWay.isAlive(), "15 damage are too much for a pig");
            helper.assertValueEqual(aside.getHealth(), aside.getMaxHealth(), "health of the one beside the lane");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void theSlideStopsAtACliff(GameTestHelper helper) {
        for (int z = 0; z < 5; z++) {
            row(helper, z, 5, Blocks.STONE);
        }
        IceBear bear = attack(helper, "slide", START.add(0, 4, 0), false);
        helper.runAtTickTime(70, () -> {
            helper.assertValueEqual(helper.relativeVec(bear.position()).y, 6.0, "height");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 110)
    public void theBreathFreezesUnlessOneWearsLeather(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer bare = Fixtures.player(helper, MIDDLE.add(-0.7, 0, 2));
        ServerPlayer warm = Fixtures.player(helper, MIDDLE.add(0.7, 0, 2));
        warm.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        attack(helper, "breath", MIDDLE.add(0, 0, -2), false).setTarget(bare);
        helper.runAtTickTime(23, () -> helper.assertValueEqual(bare.getHealth(), 20F, "health during the wind-up"));
        helper.runAtTickTime(66, () -> {
            helper.assertTrue(bare.getHealth() < 14, "Several breaths should have hurt, but the health is " + bare.getHealth());
            helper.assertTrue(bare.isFullyFrozen(), "Frozen");
            helper.assertValueEqual(warm.getTicksFrozen(), 0, "frost on the one in leather boots");
            Fixtures.leave(bare);
            Fixtures.leave(warm);
            helper.succeed();
        });
    }

    /** Beside its shoulder the head looks at you and the frost follows it. Right behind it, it gives up. */
    @GameTest(maxTicks = 110)
    public void itsHeadLeadsTheBreath(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(3, 0, 1));
        IceBear bear = attack(helper, "breath", MIDDLE.add(0, 0, -2), false);
        bear.setTarget(player);
        helper.runAtTickTime(30, () -> {
            float turned = Mth.degreesDifferenceAbs(bear.getYHeadRot(), bear.getYRot());
            helper.assertTrue(turned <= 51, "Its head is turned by " + turned);
            Vec3 to = player.position().subtract(bear.position()).multiply(1, 0, 1).normalize();
            helper.assertTrue(Vec3.directionFromRotation(0, bear.getYHeadRot()).dot(to) > 0.95, "It should look at the player");
            helper.assertTrue(player.getHealth() < 20, "The frost should have come along with its head");
            Vec3 behind = Vec3.directionFromRotation(0, bear.getYRot()).scale(-3);
            player.snapTo(bear.position().add(behind));
            player.setHealth(20);
        });
        helper.runAtTickTime(75, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind it");
            helper.assertTrue(bear.currentAttack() == null || !bear.currentAttack().name().equals("breath"), "It should have stopped");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The rare one

    @GameTest(maxTicks = 90)
    public void rareOneComesBackFromTheWall(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int y = 2; y < 5; y++) {
            row(helper, 7, y, Blocks.STONE);
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 0.5));
        Set<String> seen = new HashSet<>();
        IceBear bear = attack(helper, "slide", START.add(0, 0, 1), true);
        helper.onEachTick(() -> {
            // Only once its slide goes the other way, so that it has someone to come back for.
            if (helper.getTick() == 24) {
                bear.setTarget(player);
            }
            player.setHealth(20);
            if (bear.currentAttack() != null) {
                seen.add(bear.currentAttack().name());
            }
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(seen.contains("rebound"), "Expected a rebound, saw " + seen);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theSlamIsJumped(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer stands = Fixtures.player(helper, MIDDLE.add(-2, 0, 2));
        ServerPlayer jumps = Fixtures.player(helper, MIDDLE.add(2, 0, 2));
        stands.setOnGround(true);
        attack(helper, "slam", MIDDLE.add(0, 0, -2), false);
        helper.onEachTick(() -> jumps.setOnGround(false));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(stands.getHealth() < 20, "The one who stands should be hurt");
            helper.assertValueEqual(jumps.getHealth(), 20F, "health of the one in the air");
            Fixtures.leave(stands);
            Fixtures.leave(jumps);
            helper.succeed();
        });
    }

    /** The wall stands between the two, costs the bear its coat, stops players, and breaks at one blow. */
    @GameTest(maxTicks = 90)
    public void itsCoatStandsUpAsAWall(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.DIAMOND_SWORD);
        IceBear bear = attack(helper, "wall", MIDDLE.add(0, 0, -3), false);
        bear.setTarget(player);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(plates(helper).isEmpty(), "Not before the end of the wind-up");
            loses(helper, player, bear, 6, "of 10 while it still has its coat");
        });
        helper.runAtTickTime(32, () -> {
            List<Show> wall = plates(helper);
            helper.assertValueEqual(wall.size(), 5, "plates");
            helper.assertTrue(wall.stream().allMatch(plate -> plate.getZ() < player.getZ() - 1 && plate.getZ() > bear.getZ()), "They stand between the two");
            helper.assertValueEqual(player.getHealth(), 20F, "health of somebody who stands behind it");
            loses(helper, player, bear, 10, "of 10 without its coat");
            Show plate = wall.getFirst();
            helper.assertTrue(plate.canBeCollidedWith(player) && !plate.canBeCollidedWith(bear), "Only players have to go round it");
            plate.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertTrue(plate.isRemoved(), "One blow breaks a plate");
            bear.discard();
        });
        helper.runAtTickTime(36, () -> {
            helper.assertTrue(plates(helper).isEmpty(), "The wall falls with the bear");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** What comes next can't be seen, hits whoever stays behind the wall, and is not always the same. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 9000, skyAccess = true)
    public void itsNextAttackComesThroughTheWall(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 3, 0, 43, 3, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Vec3 place = new Vec3(22, 4, 22);
        ServerPlayer player = Fixtures.player(helper, place);
        IceBear[] bear = {null};
        int[] tries = {0};
        int[] hits = {0};
        boolean[] isHit = {false};
        Set<String> next = new HashSet<>();
        String[] now = {""};
        helper.onEachTick(() -> {
            if (bear[0] == null) {
                bear[0] = helper.spawn(IceBearModule.TYPE.entity(), place.add(0, 0, tries[0] % 2 == 0 ? -6.5 : -2.5));
                bear[0].setBeastLevel(3);
                bear[0].setTarget(player);
                Poses.attack(bear[0], IceBearModule.TYPE.attacks().stream().filter(attack -> attack.name().equals("wall")).findFirst().orElseThrow());
                now[0] = "wall";
                isHit[0] = false;
            }
            isHit[0] |= player.getHealth() < 20;
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(place));
            String doing = bear[0].currentAttack() == null ? now[0] : bear[0].currentAttack().name();
            boolean isOver = !now[0].equals("wall") && (bear[0].currentAttack() == null || !doing.equals(now[0]));
            now[0] = doing;
            if (isOver) {
                tries[0]++;
                hits[0] += isHit[0] ? 1 : 0;
                bear[0].discard();
                bear[0] = null;
            } else if (!doing.equals("wall")) {
                next.add(doing);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tries[0] >= 12 && next.size() >= 2, "After " + tries[0] + " walls came " + next);
            helper.assertTrue(hits[0] >= 11, "Only " + hits[0] + " of " + tries[0] + " of " + next + " came through the wall");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 160)
    public void theRareOneBreaksThroughItsWall(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4.5));
        IceBear bear = attack(helper, "wall", new Vec3(4, 2, 1), true);
        bear.setTarget(player);
        helper.runAtTickTime(45, () -> {
            helper.assertFalse(plates(helper).isEmpty(), "The wall should stand");
            // Beside its way. Only the pieces can hurt here.
            player.snapTo(helper.absoluteVec(new Vec3(0.8, 2, 6)));
            Poses.attack(bear, IceBearModule.TYPE.attacks().stream().filter(attack -> attack.name().equals("breach")).findFirst().orElseThrow());
        });
        helper.runAtTickTime(68, () -> helper.assertFalse(plates(helper).isEmpty(), "It still stands during the wind-up"));
        helper.runAtTickTime(110, () -> {
            helper.assertTrue(plates(helper).size() < 5, "It should have broken some of it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static List<Show> plates(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Show.class, helper.getBounds().inflate(2), Entity::isAlive);
    }

    @GameTest(maxTicks = 1300)
    public void anOrdinaryOneNeverUsesTheRareAttacks(GameTestHelper helper) {
        uses(helper, false);
    }

    @GameTest(maxTicks = 1300)
    public void aRareOneUsesThem(GameTestHelper helper) {
        uses(helper, true);
    }

    /** Lets it fight a player with some room behind them, and looks at which attacks it chooses. */
    private static void uses(GameTestHelper helper, boolean rare) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        IceBear bear = helper.spawn(IceBearModule.TYPE.entity(), new Vec3(1, 2, 1));
        bear.setBeastLevel(3);
        bear.setRare(rare);
        Set<Attack> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.setDeltaMovement(Vec3.ZERO);
            bear.setTarget(player);
            if (bear.currentAttack() != null) {
                seen.add(bear.currentAttack());
            }
        });
        helper.runAtTickTime(1200, () -> {
            helper.assertFalse(seen.isEmpty(), "It never attacked");
            helper.assertValueEqual(seen.stream().anyMatch(IceBearModule.TYPE.rareAttacks()::contains), rare, "rare attacks among " + seen);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Fair to someone who moves: it hits the careless now and then, and those who heed its warnings hardly ever. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void itHitsRunnersButNotThoseWhoWatch(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, IceBearModule.TYPE);
        rates.measure(() -> rates.assertFair("slide", "breath"));
    }

    @GameTest
    public void aKillLeavesFishAndIce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, IceBearModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        for (Item item : new Item[] {Items.COD, Items.PACKED_ICE}) {
            int count = Fixtures.count(helper, item);
            helper.assertTrue(count >= 2 && count <= 5, "Expected 2 to 5 of " + item + ", got " + count);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** One that looks to the south and begins this attack at once. */
    private static IceBear attack(GameTestHelper helper, String name, Vec3 at, boolean rare) {
        IceBear bear = helper.spawn(IceBearModule.TYPE.entity(), at);
        bear.setBeastLevel(3);
        bear.setRare(rare);
        bear.setYRot(0);
        bear.setYHeadRot(0);
        bear.setYBodyRot(0);
        // It would turn to whoever is near, as it aims.
        bear.setTarget(null);
        Poses.attack(bear, bear.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow());
        return bear;
    }

    private static void row(GameTestHelper helper, int z, int y, Block block) {
        for (int x = 0; x < 8; x++) {
            helper.setBlock(x, y, z, block);
        }
    }
}
