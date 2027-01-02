package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.shapeshifter.Lands;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** What the bestiary learns about the Rune Wilds and the curses, and that all its pages about them are written. */
public final class WildFindsTests {
    private static List<BeastType<?>> cursing() {
        return BeastTypes.all().stream().<BeastType<?>>map(type -> type).filter(WildFinds::isCurseBeast).toList();
    }

    /** One learns its name by striking it, and its curse only by being struck. */
    @GameTest
    public void aCurseIsLearnedByFeelingIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity goat = Fixtures.beast(helper, GrudgeGoatModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        goat.hurtServer(helper.getLevel(), goat.damageSources().playerAttack(player), 2);
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(Bestiary.met(GrudgeGoatModule.TYPE)), "what a strike tells");
        player.hurtServer(helper.getLevel(), goat.damageSources().mobAttack(goat), 1);
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(Bestiary.met(GrudgeGoatModule.TYPE), WildFinds.cursedBy(GrudgeGoatModule.TYPE)), "what its blow tells");
        goat.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Each of them has somewhere to be found, and no land is without one. */
    @GameTest
    public void everyLandHasItsCurseBeasts(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        helper.assertValueEqual(cursing().size(), 10, "curse beasts");
        for (Lands lands : Lands.values()) {
            helper.assertTrue(cursing().stream().anyMatch(type -> lands.isHomeOf(type, registries)), "Nobody roams in " + lands);
        }
        for (BeastType<?> type : cursing()) {
            long homes = List.of(Lands.values()).stream().filter(lands -> lands.isHomeOf(type, registries)).count();
            helper.assertTrue(type == ClingerModule.TYPE ? homes == Lands.values().length : homes > 0 && homes <= 3, type.id() + " has " + homes + " lands");
        }
        helper.succeed();
    }

    /** Each of them opens its own page, and only that. */
    @GameTest
    public void whatIsInThePocketOpensItsPage(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Set<String> expected = new HashSet<>();
        WildFinds.lookIntoPockets(player);
        helper.assertValueEqual(Bestiary.of(player).finds(), expected, "what empty pockets tell");
        // An ingot can come out of a chest, and says nothing about where the ore is.
        for (var thing : Map.of(BookwildItems.RUNESILVER_INGOT, "", BookwildItems.RAW_RUNESILVER, WildFinds.RUNESILVER, CaveBlocks.RUNEROOT.asItem(), WildFinds.RUNEROOT,
                BookwildItems.RUNESILVER_UPGRADE, WildFinds.UPGRADE, BookwildItems.RUNESILVER_AXE, WildFinds.gear(BookwildItems.RUNESILVER_AXE)).entrySet()) {
            player.getInventory().setItem(0, new ItemStack(thing.getKey()));
            WildFinds.lookIntoPockets(player);
            if (!thing.getValue().isEmpty()) {
                expected.add(thing.getValue());
            }
            helper.assertValueEqual(Bestiary.of(player).finds(), expected, "what one knows after having " + thing.getKey());
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void everyPageIsWritten(GameTestHelper helper) {
        List<String> needed = new ArrayList<>(List.of("chapter.wilds", "chapter.curses", "wilds.about", "curses.about", "wilds.prayer.places", "wilds.shapeshifter", "wilds.shapeshifter.rumour", "wilds.shapeshifter.known"));
        needed.addAll(List.of("chapter.metal", "metal.where", "metal.use", "metal.holds", "metal.gear", "metal.gear.rumour", "metal.gear.known", "metal.gear.about",
                "metal.runesilver.where", "metal.runesilver.use", "metal.runeroot.where", "metal.runeroot.use", "metal.upgrade.table", "metal.upgrade.1", "metal.upgrade.2", "metal.upgrade.3"));
        for (String metal : List.of("runesilver", "runeroot", "upgrade")) {
            for (String part : List.of("", ".heard", ".looks", ".rumour")) {
                needed.add("metal." + metal + part);
            }
        }
        for (Lands lands : Lands.values()) {
            needed.add("wilds." + lands.getSerializedName() + ".heard");
            needed.add("wilds." + lands.getSerializedName() + ".looks");
        }
        for (String site : List.of("ruins", "arena", "temple", "prayer", "shapeshifter")) {
            needed.add("wilds." + site + ".heard");
            needed.add("wilds." + site + ".looks");
        }
        for (BeastType<?> type : cursing()) {
            for (String part : List.of("heard", "looks", "rumour", "fights", "curse")) {
                needed.add("curses." + type.id().getPath() + "." + part);
            }
        }
        needed.removeIf(key -> Language.getInstance().has("spellbeasts.bestiary." + key));
        helper.assertTrue(needed.isEmpty(), "No text for " + needed);
        helper.succeed();
    }

    /** The pages that Extended adds are in the chests where one finds what they are about. */
    @GameTest
    public void chestsHoldTheLorePages(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LootParams opened = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
        for (String chest : List.of("archivist_ruin", "archivist_ruin", "altar_temple")) {
            helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/" + chest)))
                    .getRandomItems(opened).forEach(stack -> stack.inventoryTick(helper.getLevel(), player, null));
        }
        helper.assertValueEqual(Bestiary.of(player).finds(), Set.of(Bestiary.lorePage(WildFinds.RUINS_PAGE), Bestiary.lorePage(WildFinds.PRAYER_PAGE),
                Bestiary.lorePage(WildFinds.TEMPLE_PAGE)), "pages from two chests in ruins and one at a temple");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** In camps the page about the old portal is the most common one, and the four others are equally rare. */
    @GameTest
    public void campsMostlyHaveThePageAboutTheOldPortal(GameTestHelper helper) {
        LootParams opened = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        LootTable camp = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/binder_camp")));
        Map<String, Integer> found = new HashMap<>();
        for (int i = 0; i < 1000; i++) {
            camp.getRandomItems(opened).stream().filter(stack -> stack.is(LorePageItem.ITEM)).forEach(stack -> found.merge(stack.get(LorePageItem.PAGE), 1, Integer::sum));
        }
        helper.assertTrue(Math.abs(found.get(WildFinds.PORTAL_PAGE) - 750) < 80, "pages about the portal: " + found);
        for (String page : LorePageItem.PAGES) {
            helper.assertTrue(Math.abs(found.get(page) - 125) < 60, "pages " + page + ": " + found);
        }
        helper.succeed();
    }

    @GameTest
    public void everyLorePageHasItsText(GameTestHelper helper) {
        for (String page : LorePageItem.all()) {
            for (String key : List.of("", ".title")) {
                helper.assertTrue(Language.getInstance().has("spellbeasts.lore." + page + key), "No text for the page " + page);
            }
            String look = "/assets/spellbeasts/items/lore_page/" + page + ".json";
            helper.assertTrue(LorePageItem.class.getResource(look) != null || WildFinds.class.getResource(look) != null, "No drawing for the item of the page " + page);
        }
        helper.succeed();
    }
}
