package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.map.LairMapItem;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.Trophy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Binders and their chests in the base mod by itself. Passes at once with an add-on. */
public final class BaseBinderTests {
    private static final int CHESTS = 60;

    /** An egg or a command makes the one with the ring of keys, because there are no fortresses. */
    @GameTest
    public void everyKeymasterKeepsAHold(GameTestHelper helper) {
        if (Fixtures.isAlone()) {
            Keymaster keymaster = BinderTests.binder(helper, BinderModule.KEYMASTER, MIDDLE);
            helper.assertValueEqual(keymaster.getMaxHealth(), 240F, "health");
            keymaster.discard();
        }
        helper.succeed();
    }

    /** The data of an advancement is read when a world starts, and a mistake in it leaves the advancement out. */
    @GameTest
    public void everyAdvancementIsThere(GameTestHelper helper) {
        for (String name : List.of("root", "camp", "lore_page", "all_lore_pages", "hold", "keymaster", "rune", "map", "beast", "rare_beast", "spell_boss", "rare_spell_boss", "all_beasts")) {
            AdvancementHolder advancement = helper.getLevel().getServer().getAdvancements().get(Spellbeasts.id(name));
            helper.assertTrue(advancement != null, name + " is missing");
            helper.assertTrue(Language.getInstance().has("advancements.spellbeasts." + name + ".title"), name + " has no title");
            if (name.equals("all_beasts")) {
                Set<String> beasts = BeastTypes.all().stream().filter(type -> type.group() != null)
                        .flatMap(type -> Stream.of(type.id().getPath(), type.id().getPath() + "_rare")).collect(Collectors.toSet());
                helper.assertValueEqual(advancement.value().criteria().keySet(), beasts, "beasts");
            }
        }
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.getInventory().add(Trophies.of(new Trophy(Spellbeasts.id("owl"), true)));
        player.inventoryMenu.broadcastChanges();
        helper.assertTrue(Fixtures.has(player, "beast") && Fixtures.has(player, "rare_beast") && !Fixtures.has(player, "all_beasts"), "A rare trophy counts");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void chestsHoldFragments(GameTestHelper helper) {
        if (Fixtures.isAlone()) {
            for (String place : List.of("binder_camp", "keymaster_hold")) {
                List<ItemStack> found = open(helper, Spellbeasts.id("chests/" + place));
                helper.assertTrue(count(found) > 0, place + " never has a fragment");
            }
            List<ItemStack> dungeons = open(helper, BuiltInLootTables.SIMPLE_DUNGEON.identifier());
            int inDungeons = count(dungeons);
            // One chest in five, one or two each.
            helper.assertTrue(inDungeons > 2 && inDungeons < 45, CHESTS + " dungeon chests had " + inDungeons + " fragments");
            // One chest in eight.
            long maps = dungeons.stream().filter(stack -> LairMapItem.groupOf(stack) != null).count();
            helper.assertTrue(maps > 0 && maps < CHESTS / 3, CHESTS + " dungeon chests had " + maps + " maps to lairs");
        }
        helper.succeed();
    }

    private static int count(List<ItemStack> stacks) {
        return stacks.stream().filter(stack -> stack.is(RuneItems.FRAGMENT)).mapToInt(ItemStack::getCount).sum();
    }

    private static List<ItemStack> open(GameTestHelper helper, Identifier id) {
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(MIDDLE))
                .create(LootContextParamSets.CHEST);
        List<ItemStack> found = new ArrayList<>();
        for (int i = 0; i < CHESTS; i++) {
            found.addAll(table.getRandomItems(params));
        }
        return found;
    }
}
