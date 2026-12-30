package dev.spellbeasts.test;

import dev.spellbeasts.beast.anvilback.Anvilback;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.ExtendedItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link AnvilbackTests}. */
public final class AnvilbackExtendedTests {
    // What it leaves, and how it helps

    @GameTest
    public void coldKillLeavesIronAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Anvilback beast = AnvilbackTests.anvilback(helper, MIDDLE);
        Fixtures.kill(player, beast);
        helper.assertTrue(Fixtures.count(helper, Items.IRON_INGOT) > 0, "iron is missing");
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "essence is missing");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void helperDrawsEveryoneAndTakesLittle(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, AnvilbackModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        Anvilback beast = helper.getEntities(AnvilbackModule.TYPE.entity()).getFirst();
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(3, 0, 3));
        Mob brute = helper.spawnWithNoFreeWill(EntityTypes.PIGLIN_BRUTE, MIDDLE.add(-3, 0, 3));
        Mob wild = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE.add(3, 0, -3));
        husk.setTarget(player);
        wild.setTarget(player);
        brute.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
        AnvilbackTests.assertLoses(helper, beast, 3, () -> beast.hurtServer(helper.getLevel(), husk.damageSources().mobAttack(husk), 10));
        // Some look for a target of their own once more, so it can take two pulls.
        helper.succeedWhen(() -> {
            for (Mob mob : new Mob[] {husk, brute, wild}) {
                helper.assertTrue(mob.getTarget() == beast, mob.getType() + " should go for the Anvilback");
            }
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 200)
    public void helperHoldsAPiglinBrute(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, AnvilbackModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        Anvilback beast = helper.getEntities(AnvilbackModule.TYPE.entity()).getFirst();
        // This one thinks for itself, and would rather have the player.
        Mob brute = helper.spawn(EntityTypes.PIGLIN_BRUTE, MIDDLE.add(-3, 0, 3));
        int[] held = {0};
        helper.onEachTick(() -> held[0] = brute.getTarget() == beast ? held[0] + 1 : 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(held[0] >= 40, "The brute should stay on the Anvilback for 40 ticks, not " + held[0]);
            Fixtures.leave(player);
        });
    }
}
