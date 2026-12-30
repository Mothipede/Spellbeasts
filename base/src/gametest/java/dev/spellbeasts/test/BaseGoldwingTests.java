package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Goldwing as it guards a lair: it fights everybody, needs no nest, and doesn't run off with its loot. Only with {@code -Pbase}. */
public final class BaseGoldwingTests {
    /** What it does only to someone next to it. */
    private static final Set<String> CLOSE = Set.of("peck", "whirl");

    /** Against someone with empty pockets, who also comes near when it sits on the ground. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 3000)
    public void aRareOneUsesAllItKnowsAgainstAnyone(GameTestHelper helper) {
        fight(helper, true, new ItemStack(Items.STICK));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = 3000)
    public void goesOnFightingWithItsLoot(GameTestHelper helper) {
        fight(helper, false, new ItemStack(Items.DIAMOND, 5));
    }

    @GameTest(maxTicks = 140, structure = HitRates.GROUND)
    public void divesThreeTimesButStealsOnce(GameTestHelper helper) {
        if (SpellbeastsConfig.isExtended()) {
            helper.succeed();
            return;
        }
        Attack reap = GoldwingModule.TYPE.rareAttacks().getFirst();
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 22));
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 10));
        Goldwing bird = RareGoldwingTests.rare(helper, new Vec3(22, 5, 18));
        bird.setTarget(player);
        Poses.attack(bird, reap);
        int[] hits = RareGoldwingTests.countHits(helper, player);
        helper.runAfterDelay(reap.length() - 2, () -> {
            helper.assertValueEqual(hits[0], 3, "hits on someone who stands still");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 8, "diamonds left");
            bird.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Until it has used every attack it has, and, if there is something to steal, has it in its beak. */
    private static void fight(GameTestHelper helper, boolean isRare, ItemStack pocket) {
        if (SpellbeastsConfig.isExtended()) {
            helper.succeed();
            return;
        }
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 22));
        player.getInventory().setItem(20, pocket);
        Goldwing bird = helper.spawn(GoldwingModule.TYPE.entity(), new Vec3(28, 2, 22));
        bird.setBeastLevel(3);
        bird.setRare(isRare);
        boolean steals = pocket.is(Items.DIAMOND);
        Set<Attack> used = new HashSet<>();
        Vec3 stand = player.position();
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            // Once it has shown all that it does from afar, the player stays at it, or it might take turns with them for too long.
            Set<Attack> left = new HashSet<>(GoldwingModule.TYPE.attacks());
            left.removeAll(used);
            boolean onlyCloseOnesLeft = left.stream().allMatch(attack -> CLOSE.contains(attack.name()) || !isRare && GoldwingModule.TYPE.rareAttacks().contains(attack));
            boolean comesNear = bird.onGround() && (onlyCloseOnesLeft || helper.getTick() % 400 > 200);
            player.snapTo(comesNear ? bird.position().add(1.5, 0, 0) : stand);
            // What it did before it had its loot doesn't count.
            if (bird.currentAttack() != null && (!steals || !bird.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty())) {
                used.add(bird.currentAttack());
            }
            helper.assertTrue(isRare || GoldwingModule.TYPE.rareAttacks().stream().noneMatch(used::contains), "An ordinary one used a rare attack");
        });
        helper.succeedWhen(() -> {
            long wanted = GoldwingModule.TYPE.attacks().stream().filter(attack -> isRare || !GoldwingModule.TYPE.rareAttacks().contains(attack)).count();
            helper.assertTrue(used.size() == wanted, "It has only used " + used);
            if (steals) {
                Fixtures.kill(player, bird);
                helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND) + player.getInventory().countItem(Items.DIAMOND), 5, "diamonds after its death");
            }
            bird.discard();
            Fixtures.leave(player);
        });
    }
}
