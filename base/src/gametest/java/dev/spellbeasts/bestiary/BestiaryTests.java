package dev.spellbeasts.bestiary;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.rune.Prize;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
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
        Bestiary.note(player, Set.of(Bestiary.livesIn(GravemareModule.TYPE, BeastGroup.SWAMP)));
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
        String own = Bestiary.lorePage(2);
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

    /** Each one that is found is another one, until there are none left. What is too much stays, for somebody else. */
    @GameTest
    public void aLorePageInThePocketGoesIntoTheBook(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pages = new ItemStack(LorePageItem.ITEM, LorePageItem.PAGES + 2);
        for (int found = 1; found <= LorePageItem.PAGES + 1; found++) {
            pages.inventoryTick(helper.getLevel(), player, null);
            long inBook = IntStream.rangeClosed(1, LorePageItem.PAGES).filter(page -> Bestiary.of(player).knows(Bestiary.lorePage(page))).count();
            helper.assertValueEqual((int) inBook, Math.min(found, LorePageItem.PAGES), "pages in the book");
            helper.assertTrue(Fixtures.has(player, "lore_page"), "the advancement for the first");
            helper.assertValueEqual(Fixtures.has(player, "all_lore_pages"), found >= LorePageItem.PAGES, "the advancement for all");
        }
        helper.assertValueEqual(pages.getCount(), 2, "pages left for somebody else");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The server keeps what the client has read, and nothing that the player can't have seen. */
    @GameTest
    public void whatWasReadIsKept(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Bestiary.note(player, Set.of(MET));
        ReadPages.note(player, Set.of(ReadPages.page("owl"), MET, SMITE));
        ReadPages.note(player, Set.of(ReadPages.page("owl/met")));
        helper.assertValueEqual(ReadPages.of(player), Set.of(ReadPages.page("owl"), ReadPages.page("owl/met"), MET), "read");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aRareOneIsNotedToo(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        mare.setRare(true);
        Bestiary.meet(player, mare);
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(MET, Bestiary.metRare(GravemareModule.TYPE)), "what one learns from a rare one");
        mare.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The game shows a raw key for a text that is missing. */
    @GameTest
    public void everyPageHasItsText(GameTestHelper helper) {
        List<String> keys = new ArrayList<>();
        for (int page = 1; page <= LorePageItem.PAGES; page++) {
            keys.add("spellbeasts.lore." + page);
            keys.add("spellbeasts.lore." + page + ".title");
        }
        for (String words : List.of("heard", "looks", "rumour", "fights")) {
            BeastTypes.all().stream().filter(BeastType::hasLairs).forEach(type -> keys.add("spellbeasts.bestiary." + type.id().getPath() + "." + words));
        }
        keys.forEach(key -> helper.assertTrue(Language.getInstance().has(key), key + " is missing"));
        helper.succeed();
    }
}
