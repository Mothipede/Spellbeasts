package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.rune.RuneItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** The Binders in the game as players get it: {@code gradlew runGameTest -Pbase}. */
public final class BaseBinderTests {
    private static final int CHESTS = 60;

    /** An egg or a command makes the one with the ring of keys, because there are no fortresses. */
    @GameTest
    public void everyKeymasterKeepsAHold(GameTestHelper helper) {
        if (!SpellbeastsConfig.isExtended()) {
            Keymaster keymaster = BinderTests.binder(helper, BinderModule.KEYMASTER, MIDDLE);
            helper.assertTrue(keymaster.fortress() == null, "He should have no fortress");
            helper.assertValueEqual(keymaster.getMaxHealth(), 240F, "health");
            keymaster.discard();
        }
        helper.succeed();
    }

    @GameTest
    public void chestsHoldFragmentsAndNothingOfTheAddOn(GameTestHelper helper) {
        if (!SpellbeastsConfig.isExtended()) {
            for (String place : List.of("binder_camp", "keymaster_hold", "broken_wagon", "hunters_hide", "sunken_reading_room")) {
                List<ItemStack> found = open(helper, Spellbeasts.id("chests/" + place));
                helper.assertTrue(count(found) > 0, place + " never has a fragment");
                helper.assertTrue(found.stream().noneMatch(stack -> stack.is(ModItems.CHAINED_BOOK)), place + " has a chained book");
            }
            int inDungeons = count(open(helper, BuiltInLootTables.SIMPLE_DUNGEON.identifier()));
            // One chest in five, one or two each.
            helper.assertTrue(inDungeons > 2 && inDungeons < 45, CHESTS + " dungeon chests had " + inDungeons + " fragments");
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
