package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.power.Wet;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Riptail's fight, on a bank beside water that is two blocks deep. */
public final class RiptailTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    /** The first row of the bank. */
    private static final int BANK = 12;
    private static final Vec3 ON_THE_BANK = new Vec3(12, 3, 15);
    private static final Vec3 IN_THE_WATER = new Vec3(12, 2.5, 6);

    // The stone

    /** Nobody stands still in a real fight, so this one runs up and down the bank all the time. */
    @GameTest(structure = ARENA, maxTicks = 4000)
    public void theStoneHitsSomeoneWhoRuns(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        Walker walker = new Walker(player);
        int[] count = {0, 0};
        boolean[] hadStone = {true};
        helper.onEachTick(() -> {
            // Up and down the bank, 18 blocks each way.
            boolean isGoingBack = helper.getTick() / 64 % 2 == 1;
            walker.walkTo(helper.absoluteVec(new Vec3(isGoingBack ? 3 : 21, 3, 17)));
            if (hadStone[0] && !riptail.hasStone()) {
                count[0]++;
            }
            hadStone[0] = riptail.hasStone();
            if (player.getHealth() < 20) {
                count[1] += riptail.currentAttack() == Riptail.SKIP ? 1 : 0;
                player.setHealth(20);
            }
            // Not every one: whoever turns round at the right time gets away.
            helper.assertTrue(count[1] > 0 || count[0] < 6 || riptail.currentAttack() == Riptail.SKIP, "None of six stones hit a runner");
            if (count[1] > 0) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** It aims at the last tap, so whoever turns round then is not where it thinks. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void turningRoundAfterTheLastTapDodgesTheStone(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        Walker walker = new Walker(player);
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick == 10) {
                Poses.attack(riptail, Riptail.SKIP);
            }
            walker.walkTo(helper.absoluteVec(new Vec3(tick < 26 ? 22 : 2, 3, 16)));
            if (tick == 60) {
                helper.assertValueEqual(player.getHealth(), 20F, "health after turning round");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** The trick, done as a player has to: on foot, and faster than the otter. */
    @GameTest(structure = ARENA, maxTicks = 600)
    public void whoeverTakesTheStoneIsFollowedAndBegged(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        Walker walker = new Walker(player);
        boolean[] isLying = {false};
        boolean[] taken = {false};
        int[] open = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            RiptailStone stone = stone(helper);
            // It counts how long it lies there, and that ends when someone takes it.
            taken[0] |= isLying[0] && stone != null && stone.restingFor() == 0;
            isLying[0] = stone != null && stone.restingFor() > 0;
            if (taken[0] && open[0] == 0) {
                // Away from the water. It has to come along.
                walker.walkTo(helper.absoluteVec(new Vec3(12, 3, 21)));
                helper.assertTrue(riptail.currentAttack() == null, "It should have eyes for its stone only");
            } else if (stone != null && !stone.isFlying()) {
                walker.walkTo(stone.position());
            } else {
                walker.walkTo(helper.absoluteVec(ON_THE_BANK));
            }
            if (riptail.isOpen()) {
                open[0]++;
                helper.assertTrue(helper.relativeVec(riptail.position()).z > BANK, "It should beg on land");
                helper.assertTrue(riptail.distanceTo(player) < 4, "It should beg at the player's feet");
            } else if (open[0] > 0) {
                helper.assertTrue(Math.abs(open[0] - Riptail.BEGS) <= 1, "It begged for " + open[0] + " ticks");
                helper.assertTrue(riptail.hasStone(), "It should have its stone back");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 500)
    public void ifNobodyTakesTheStoneItFetchesIt(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        // In a corner, away from every line the stone can fly along.
        helper.onEachTick(() -> player.snapTo(helper.absoluteVec(new Vec3(22, 3, 14))));
        Poses.attack(riptail, Riptail.SKIP);
        int[] rested = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            RiptailStone stone = stone(helper);
            rested[0] = stone == null ? rested[0] : Math.max(rested[0], stone.restingFor());
            if (rested[0] > 0 && riptail.hasStone()) {
                helper.assertTrue(rested[0] >= Riptail.FETCHES_AFTER, "Only " + rested[0] + " ticks to win the race");
                helper.assertFalse(riptail.isOpen(), "Nobody took the stone");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void aShieldStopsTheStoneAtYourFeet(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        // A shield needs a moment before it covers its owner.
        helper.runAfterDelay(8, () -> Poses.attack(riptail, Riptail.SKIP));
        helper.succeedWhen(() -> {
            RiptailStone stone = stone(helper);
            helper.assertTrue(stone != null && stone.restingFor() > 0, "It should lie there");
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertTrue(stone.distanceTo(player) < 5, "It should lie near the shield, not " + stone.distanceTo(player) + " away");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void atLowHealthTheStoneComesBack(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.setHealth(8);
        Poses.attack(riptail, Riptail.SKIP);
        double[] farthest = {0};
        helper.onEachTick(() -> {
            RiptailStone stone = stone(helper);
            if (stone != null && stone.isFlying()) {
                farthest[0] = Math.max(farthest[0], stone.distanceTo(riptail));
            } else if (stone != null) {
                helper.assertTrue(farthest[0] > 10, "It should fly past the player first, not only " + farthest[0]);
                helper.assertTrue(stone.distanceTo(riptail) < farthest[0] - 4, "It should have come back");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** As on many rivers. From the bank there must be a race to win too. */
    @GameTest(structure = ARENA, maxTicks = 120)
    public void theStoneSkipsUpABankTwoBlocksHigh(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        BlockPos.betweenClosed(0, 3, BANK, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        player.snapTo(helper.absoluteVec(ON_THE_BANK.add(0, 1, 0)));
        Riptail riptail = riptail(helper, player, 3);
        Poses.attack(riptail, Riptail.SKIP);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), 15F, "health after the stone");
            RiptailStone stone = stone(helper);
            helper.assertTrue(stone != null && helper.relativeVec(stone.position()).z > BANK, "It should be on the bank");
            Fixtures.leave(player);
        });
    }

    /** Whoever swims for the stone must not have to dive for the reward. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void openInTheWaterItStaysAfloat(GameTestHelper helper) {
        shoreline(helper);
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), IN_THE_WATER);
        helper.runAfterDelay(20, () -> riptail.open(Riptail.BEGS));
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(riptail.isOpen(), "It should still beg");
            double height = helper.relativeVec(riptail.position()).y;
            helper.assertTrue(height > 1.9, "It sank to " + height);
            helper.succeed();
        });
    }

    // Its body

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theSpinLeapsUpTheBankAndSoaks(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        player.snapTo(helper.absoluteVec(new Vec3(12, 3, 13.5)));
        Riptail riptail = riptail(helper, player, 3);
        Poses.attack(riptail, Riptail.SPIN);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(player.getHealth(), 13.5F, "health after the spin");
            helper.assertTrue(Wet.isWet(player), "It should be wet");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void theWaveRollsFromLevelThree(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 21)));
        Poses.attack(riptail, Riptail.SLAP);
        Walker walker = new Walker(player);
        helper.onEachTick(() -> walker.jumpAt(false));
        helper.runAfterDelay(Riptail.SLAP.windUp() + 2, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the wave"));
        helper.runAfterDelay(Riptail.SLAP.length() - 4, () -> {
            helper.assertValueEqual(player.getHealth(), 16F, "health after the wave");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aJumpClearsTheWave(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 3);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 21)));
        Poses.attack(riptail, Riptail.SLAP);
        Walker walker = new Walker(player);
        // The wave needs 9 ticks for these 6 blocks, and a jump takes 12.
        helper.onEachTick(() -> walker.jumpAt(helper.getTick() == Riptail.SLAP.windUp() + 7));
        helper.runAfterDelay(Riptail.SLAP.length() - 2, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after the jump");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void noWaveBelowLevelThree(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 2);
        riptail.snapTo(helper.absoluteVec(new Vec3(12, 3, 21)));
        Poses.attack(riptail, Riptail.SLAP);
        helper.runAfterDelay(Riptail.SLAP.windUp() + 12, () -> {
            helper.assertTrue(riptail.currentAttack() != Riptail.SLAP, "The slap should be over");
            helper.assertValueEqual(player.getHealth(), 20F, "health");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** It never lures anyone in: it fights just as well someone who stays dry. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void itStaysInTheWaterAndKeepsMoving(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Riptail riptail = riptail(helper, player, 2);
        int[] ticks = {0, 0};
        Attack[] seen = {null};
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(new Vec3(12, 3, 18)));
            ticks[0]++;
            ticks[1] += riptail.isInWater() ? 1 : 0;
            seen[0] = riptail.currentAttack() == null ? seen[0] : riptail.currentAttack();
            if (ticks[0] == 250) {
                // It comes ashore for some attacks, so a third of the time is enough.
                helper.assertTrue(ticks[1] > 80, "It was only in the water for " + ticks[1] + " of 250 ticks");
                helper.assertTrue(seen[0] != null, "It never attacked");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // Everything else

    @GameTest(structure = ARENA, maxTicks = 200)
    public void leftAloneItSleepsOnItsBack(GameTestHelper helper) {
        shoreline(helper);
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), IN_THE_WATER);
        riptail.setPersistenceRequired();
        helper.succeedWhen(() -> helper.assertTrue(riptail.isAsleep() && riptail.isInWater(), "Still awake"));
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void asAHelperItSoaksYourTarget(GameTestHelper helper) {
        ServerPlayer player = shore(helper);
        Zombie husk = helper.spawn(EntityTypes.HUSK, new Vec3(12, 3, 21));
        husk.setTarget(player);
        Riptail riptail = RiptailModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        riptail.snapTo(player.position().add(1, 0, 0));
        riptail.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(riptail);
        player.setLastHurtByMob(husk);
        helper.succeedWhen(() -> {
            player.setHealth(20);
            helper.assertTrue(Wet.isWet(husk) && husk.getHealth() < husk.getMaxHealth(), "The stone hasn't hit it yet");
            riptail.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void leavesSalmonAndPrismarine(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, Fixtures.beast(helper, RiptailModule.TYPE, 3, Fixtures.MIDDLE));
        int salmon = Fixtures.count(helper, Items.SALMON);
        int shards = Fixtures.count(helper, Items.PRISMARINE_SHARD);
        helper.assertTrue(salmon >= 1 && salmon <= 3, salmon + " salmon");
        helper.assertTrue(shards >= 1 && shards <= 4, shards + " shards");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void livesWhereTheWaterIsOpen(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.OCEAN, Biomes.WARM_OCEAN, Biomes.RIVER, Biomes.BEACH)) {
            helper.assertTrue(biome(helper, key).is(RiptailModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        for (ResourceKey<Biome> key : List.of(Biomes.FROZEN_OCEAN, Biomes.FROZEN_RIVER, Biomes.PLAINS)) {
            helper.assertFalse(biome(helper, key).is(RiptailModule.TYPE.biomes()), "It shouldn't live in " + key.identifier());
        }
        helper.succeed();
    }

    // Helpers

    /** Stone, and in the northern half of it water. The ground and the bank are at height 3. */
    private static void shoreline(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, 2, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 1, 1, SIZE - 2, 2, BANK - 1).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
    }

    /** The same with a player on the bank. */
    private static ServerPlayer shore(GameTestHelper helper) {
        shoreline(helper);
        return Fixtures.player(helper, ON_THE_BANK);
    }

    /** One in the water that begins its fight with this player at once. */
    private static Riptail riptail(GameTestHelper helper, ServerPlayer player, int level) {
        Riptail riptail = helper.spawn(RiptailModule.TYPE.entity(), IN_THE_WATER);
        riptail.setBeastLevel(level);
        riptail.setTarget(player);
        return riptail;
    }

    private static RiptailStone stone(GameTestHelper helper) {
        return helper.getEntities(RiptailModule.STONE).stream().findFirst().orElse(null);
    }

    private static Holder<Biome> biome(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
    }

    /** A player on foot who tells the server how fast they go, as a client does. */
    private static final class Walker {
        private final ServerPlayer player;
        private final Legs legs;

        private Walker(ServerPlayer player) {
            this.player = player;
            legs = new Legs(player);
        }

        private void walkTo(Vec3 goal) {
            move(goal, false);
        }

        /** Stays in place, and jumps when told. */
        private void jumpAt(boolean now) {
            move(player.position(), now);
        }

        private void move(Vec3 goal, boolean jumps) {
            Vec3 before = player.position();
            legs.walkTo(goal, 0.1, jumps);
            player.setKnownMovement(player.position().subtract(before));
            // Without a client nothing counts this down.
            player.damageCooldownTime = 0;
        }
    }
}
