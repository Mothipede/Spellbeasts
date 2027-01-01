package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.shapeshifter.Lands;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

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

    @GameTest
    public void theClingerComesAtNight(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity clinger = Fixtures.beast(helper, ClingerModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        clinger.hurtServer(helper.getLevel(), clinger.damageSources().playerAttack(player), 2);
        helper.assertTrue(Bestiary.of(player).knows(WildFinds.comesAtNight(ClingerModule.TYPE)), "It comes outside of the Rune Wilds");
        clinger.discard();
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
            helper.assertTrue(type == ClingerModule.TYPE ? homes == 0 : homes > 0 && homes <= 3, type.id() + " has " + homes + " lands");
        }
        helper.succeed();
    }

    @GameTest
    public void everyPageIsWritten(GameTestHelper helper) {
        List<String> needed = new ArrayList<>(List.of("chapter.wilds", "chapter.curses", "wilds.about", "curses.about", "wilds.temple.pieces"));
        for (Lands lands : Lands.values()) {
            needed.add("wilds." + lands.getSerializedName() + ".heard");
            needed.add("wilds." + lands.getSerializedName() + ".looks");
        }
        for (String site : List.of("ruins", "arena", "shapeshifter", "temple")) {
            for (String part : List.of("", ".heard", ".looks", ".more", ".rumour", ".known")) {
                needed.add("wilds." + site + part);
            }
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

    /** The page from the ruins comes out of its own item first, and only out of that one. */
    @GameTest
    public void theRuinsHaveALorePageOfTheirOwn(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        String own = Bestiary.lorePage(LorePageItem.all());
        ItemStack usual = new ItemStack(LorePageItem.ITEM, LorePageItem.PAGES + 1);
        for (int i = 0; i <= LorePageItem.PAGES; i++) {
            usual.inventoryTick(helper.getLevel(), player, null);
        }
        helper.assertTrue(usual.getCount() == 1 && !Bestiary.of(player).knows(own), "The usual ones don't bring it");
        ItemStack found = new ItemStack(ExtendedItems.RUIN_LORE_PAGE);
        found.inventoryTick(helper.getLevel(), player, null);
        helper.assertTrue(found.isEmpty() && Bestiary.of(player).knows(own), "It goes into the book");
        Fixtures.leave(player);

        ServerPlayer other = Fixtures.player(helper, MIDDLE);
        ItemStack two = new ItemStack(ExtendedItems.RUIN_LORE_PAGE, 2);
        two.inventoryTick(helper.getLevel(), other, null);
        helper.assertValueEqual(Bestiary.of(other).finds(), Set.of(own), "the first one from a ruin");
        two.inventoryTick(helper.getLevel(), other, null);
        helper.assertTrue(two.isEmpty() && Bestiary.of(other).finds().size() == 2, "The second one is one of the others");
        Fixtures.leave(other);
        for (String key : List.of("", ".title")) {
            helper.assertTrue(Language.getInstance().has("spellbeasts.lore." + LorePageItem.all() + key), "No text for the page");
        }
        helper.succeed();
    }
}
