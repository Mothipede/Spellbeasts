package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.rune.Runes;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The game as players get it, without the parts for the add-on: {@code gradlew runGameTest -Pbase}. Passes at once otherwise. */
public final class BaseTests {
    @GameTest
    public void aWinGoesIntoTheRune(GameTestHelper helper) {
        if (SpellbeastsConfig.isExtended()) {
            helper.succeed();
            return;
        }
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.DIAMOND_SWORD, false);
        Runes.apply(sword);
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        mare.setRare(true);
        Fixtures.kill(player, mare);
        var smite = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SMITE);
        helper.assertValueEqual(sword.getEnchantments().getLevel(smite), 2, "Smite from a rare one");
        helper.assertValueEqual(Runes.uses(sword), 2, "uses");
        helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 0, "essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void onlyTheRuneCanBeCrafted(GameTestHelper helper) {
        if (!SpellbeastsConfig.isExtended()) {
            var ours = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .map(recipe -> recipe.id().identifier()).filter(id -> id.getNamespace().equals("spellbeasts")).map(Object::toString).toList();
            helper.assertValueEqual(ours, java.util.List.of("spellbeasts:rune"), "recipes");
        }
        helper.succeed();
    }

    /** The night hunters are kept for the add-on: no nights, no spawn eggs, no commands. */
    @GameTest(environment = "spellbeasts_test:cursed_night")
    public void noNightHunters(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.awardStat(Stats.ENTITY_KILLED.get(EmberwolfModule.TYPE.entity()), 10);
        boolean isExtended = SpellbeastsConfig.isExtended();
        helper.assertValueEqual(Poses.mayBeHunted(player), isExtended, "nights with a hunter");
        helper.assertValueEqual(BeastTypes.inPlay().contains(ClingerModule.TYPE), isExtended, "Clinger in play");
        var commands = helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("spellbeasts");
        helper.assertValueEqual(commands.getChild("summon").getChild("clinger") != null, isExtended, "a command for the Clinger");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Every beast that isn't a curse has a home and something to give. */
    @GameTest
    public void everyBeastGivesSomething(GameTestHelper helper) {
        BeastTypes.all().stream().filter(type -> !type.curse() && !type.id().getPath().equals("test_beast"))
                .forEach(type -> helper.assertTrue(type.group() != null && !type.gives().isEmpty(), type.id() + " gives nothing"));
        helper.succeed();
    }
}
