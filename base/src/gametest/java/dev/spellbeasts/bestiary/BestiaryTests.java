package dev.spellbeasts.bestiary;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.binder.Scribe;
import dev.spellbeasts.rune.Prize;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** What a player's bestiary knows, and what it doesn't. */
public final class BestiaryTests {
    private static final String MET = Bestiary.met(GravemareModule.TYPE);
    private static final String SMITE = Bestiary.gives(GravemareModule.TYPE, Enchantments.SMITE);

    @GameTest
    public void aBlowIsAMeeting(GameTestHelper helper) {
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
        mare.discard();
        Fixtures.leave(player);
        Fixtures.leave(watcher);
        helper.succeed();
    }

    /** So each of the three in one drawing gets his colours on his own. */
    @GameTest
    public void eachArchivistIsMetOnHisOwn(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Guard guard = helper.spawn(BinderModule.GUARD, MIDDLE.add(1, 0, 0));
        Scribe scribe = helper.spawn(BinderModule.SCRIBE, MIDDLE.add(-1, 0, 0));
        helper.assertTrue(Bestiary.of(player).finds().isEmpty(), "Seeing them is not enough");
        guard.hurtServer(helper.getLevel(), guard.damageSources().playerAttack(player), 2);
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(Bestiary.metArchivist(BinderModule.GUARD)), "met after a blow at the Guard");
        player.hurtServer(helper.getLevel(), scribe.damageSources().mobAttack(scribe), 1);
        helper.assertTrue(Bestiary.of(player).knows(Bestiary.metArchivist(BinderModule.SCRIBE)), "Struck by the Scribe and not met");
        List<Boolean> coloured = ArchivistDrawing.of("2").stream().map(part -> part.finds().stream().anyMatch(Bestiary.of(player)::knows)).toList();
        helper.assertValueEqual(coloured, List.of(false, true, true), "colours of the Catcher, the Guard and the Scribe");
        guard.discard();
        scribe.discard();
        Fixtures.leave(player);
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
    public void theNetherIsAHomeToo(GameTestHelper helper) {
        helper.assertValueEqual(Bestiary.landsOf(GravemareModule.TYPE), List.of(BeastGroup.SWAMP, BeastGroup.NETHER), "lands of the Gravemare");
        helper.assertValueEqual(Bestiary.landsOf(NineBladesModule.TYPE), List.of(BeastGroup.PLAINS, BeastGroup.SNOW), "lands of a spell boss");
        helper.succeed();
    }

    /** Each one that is found is another one, until there are none left. What is too much stays, for somebody else. */
    @GameTest
    public void aLorePageInThePocketGoesIntoTheBook(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int found = 1; found <= LorePageItem.PAGES.size(); found++) {
            String page = LorePageItem.PAGES.get(found - 1);
            ItemStack two = LorePageItem.of(page).copyWithCount(2);
            for (int tick = 0; tick < 3; tick++) {
                two.inventoryTick(helper.getLevel(), player, null);
            }
            helper.assertTrue(Bestiary.of(player).knows(Bestiary.lorePage(page)), "It is in the book");
            helper.assertValueEqual(two.getCount(), 1, "pages left for a friend");
            helper.assertTrue(Fixtures.has(player, "lore_page"), "the advancement for the first");
            helper.assertValueEqual(Fixtures.has(player, "all_lore_pages"), found == LorePageItem.PAGES.size(), "the advancement for all");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Chests give a page that is new to whoever opens them, as long as there is one. */
    @GameTest
    public void chestsGiveNewLorePagesFirst(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LootTable table = helper.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/keymaster_hold")));
        LootParams opened = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
        for (int found = 0; found <= LorePageItem.PAGES.size(); found++) {
            ItemStack page = table.getRandomItems(opened).stream().filter(stack -> stack.is(LorePageItem.ITEM)).findAny().orElseThrow();
            boolean isNew = !Bestiary.of(player).knows(Bestiary.lorePage(page.get(LorePageItem.PAGE)));
            helper.assertValueEqual(isNew, found < LorePageItem.PAGES.size(), "new, after " + found + " pages");
            page.inventoryTick(helper.getLevel(), player, null);
        }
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
        for (String page : LorePageItem.PAGES) {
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
