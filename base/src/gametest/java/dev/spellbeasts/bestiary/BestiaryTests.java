package dev.spellbeasts.bestiary;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.rune.Prize;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** What a player's bestiary knows, and what it doesn't. */
public final class BestiaryTests {
    private static final String MET = Bestiary.met(GravemareModule.TYPE);
    private static final String SMITE = Bestiary.gives(GravemareModule.TYPE, Enchantments.SMITE);

    @GameTest
    public void aBlowIsAMeetingAndBringsTheBookOnce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ServerPlayer watcher = Fixtures.player(helper, MIDDLE.add(2, 0, 0));
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        helper.assertFalse(Bestiary.of(player).knows(MET), "Seeing it is not enough");
        mare.hurtServer(helper.getLevel(), mare.damageSources().playerAttack(player), 2);
        helper.assertTrue(Bestiary.of(player).knows(MET), "Struck and not met");
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(MET), "what one blow outside of a lair tells");
        helper.assertTrue(Bestiary.of(watcher).finds().isEmpty(), "Each player has their own");
        player.hurtServer(helper.getLevel(), mare.damageSources().mobAttack(mare), 1);
        Bestiary.note(player, Set.of(Bestiary.mapItem(BeastGroup.SWAMP)));
        helper.assertValueEqual(player.getInventory().countItem(BestiaryItem.ITEM), 1, "books");
        mare.discard();
        Fixtures.leave(player);
        Fixtures.leave(watcher);
        helper.succeed();
    }

    @GameTest
    public void aWinTellsOnlyWhatItGave(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Rewards.win(player, RazorbackModule.TYPE, Prize.ORDINARY);
        helper.assertTrue(Bestiary.of(player).finds().isEmpty(), "Without a rune nothing is given, and nothing learned");
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Runes.apply(sword);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        // Lunge doesn't go on a sword.
        Rewards.win(player, RazorbackModule.TYPE, Prize.ORDINARY);
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(Bestiary.gives(RazorbackModule.TYPE, Enchantments.SHARPNESS)), "learned");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void sharingOnlyAdds(GameTestHelper helper) {
        ServerPlayer from = Fixtures.player(helper, MIDDLE);
        ServerPlayer to = Fixtures.player(helper, MIDDLE.add(1, 0, 0));
        String own = Bestiary.mapItem(BeastGroup.SNOW);
        Bestiary.note(from, Set.of(MET, SMITE));
        Bestiary.note(to, Set.of(MET, own));
        ItemStack book = new ItemStack(BestiaryItem.ITEM);
        from.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.interactLivingEntity(from, to, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(Bestiary.of(to).finds(), Set.of(MET, SMITE, own), "with the other");
        helper.assertValueEqual(Bestiary.of(from).finds(), Set.of(MET, SMITE), "with the one who shared");
        helper.assertValueEqual(Bestiary.note(to, Bestiary.of(from).finds()), 0, "new the second time");
        Fixtures.leave(from);
        Fixtures.leave(to);
        helper.succeed();
    }

    @GameTest
    public void theNetherIsAHomeToo(GameTestHelper helper) {
        helper.assertValueEqual(Bestiary.landsOf(GravemareModule.TYPE), List.of(BeastGroup.SWAMP, BeastGroup.NETHER), "lands of the Gravemare");
        helper.assertValueEqual(Bestiary.landsOf(NineBladesModule.TYPE), List.of(BeastGroup.PLAINS, BeastGroup.SNOW), "lands of a spell boss");
        helper.succeed();
    }
}
