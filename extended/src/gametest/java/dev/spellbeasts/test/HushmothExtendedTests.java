package dev.spellbeasts.test;

import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** What Extended adds to {@link HushmothTests}. */
public final class HushmothExtendedTests {
    // Low health and death

    @GameTest(maxTicks = 100)
    public void weakMothLeavesTwoFalseOnes(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        HushmothTests.turn(player, HushmothTests.NORTH);
        Hushmoth moth = HushmothTests.awake(helper, 1, new Vec3(4, 2.7, 2.5), player);
        moth.setHealth(moth.getMaxHealth() / 8);
        helper.runAfterDelay(8, () -> HushmothTests.turn(player, HushmothTests.SOUTH));
        helper.runAfterDelay(20, () -> {
            List<Hushmoth> copies = HushmothTests.falseMoths(helper);
            helper.assertValueEqual(copies.size(), 2, "false moths");
            Hushmoth copy = copies.getFirst();
            helper.assertTrue(!copy.shouldBeSaved() && !copy.holdsPower(), "A copy is neither saved nor counted");
            helper.assertTrue(copy.distanceTo(copies.getLast()) > 1.5, "They should fly apart");
            copy.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
            helper.assertTrue(copy.isRemoved(), "One hit is enough");
            helper.assertValueEqual(Fixtures.count(helper, Items.STRING), 0, "drops of a copy");
            // The other one, at the player's back, takes the light but no health.
            Hushmoth other = copies.getLast();
            Vec3 behind = helper.absoluteVec(HushmothTests.BEHIND);
            other.snapTo(behind.x, behind.y, behind.z);
            Poses.attack(other, other.beastType().attacks().getFirst());
        });
        helper.runAfterDelay(48, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after a false kiss");
            helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), "A false kiss still takes the light");
            moth.kill(helper.getLevel());
        });
        helper.runAfterDelay(52, () -> {
            helper.assertValueEqual(HushmothTests.falseMoths(helper).size(), 0, "false moths without the real one");
            HushmothTests.finish(helper, player);
        });
    }

    @GameTest
    public void dropsStringAndBerries(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        Fixtures.kill(player, Fixtures.beast(helper, HushmothModule.TYPE, 3, HushmothTests.BEHIND));
        // 1 to 3 string and 0 to 2 berries each, and with Looting III up to 3 more of both.
        killMany(helper, player);
        int string = Fixtures.count(helper, Items.STRING);
        int berries = Fixtures.count(helper, Items.GLOW_BERRIES);
        helper.assertTrue(string > 165 && string < 240, "Expected about 200 string from 101 moths, got " + string);
        helper.assertTrue(berries > 65 && berries < 140, "Expected about 100 berries, got " + berries);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        killMany(helper, player);
        int moreString = Fixtures.count(helper, Items.STRING) - string;
        int moreBerries = Fixtures.count(helper, Items.GLOW_BERRIES) - berries;
        helper.assertTrue(moreString > 290 && moreString < 410, "Expected about 350 string with Looting III, got " + moreString);
        helper.assertTrue(moreBerries > 190 && moreBerries < 310, "Expected about 250 berries with Looting III, got " + moreBerries);
        HushmothTests.finish(helper, player);
    }

    private static void killMany(GameTestHelper helper, ServerPlayer player) {
        for (int i = 0; i < 100; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, HushmothModule.TYPE, 3, HushmothTests.BEHIND));
        }
    }
}
