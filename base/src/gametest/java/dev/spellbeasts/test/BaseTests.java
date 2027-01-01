package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.rune.Runes;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The base mod by itself. What only holds without an add-on passes at once with one. */
public final class BaseTests {
    @GameTest
    public void aWinGoesIntoTheRune(GameTestHelper helper) {
        if (!Fixtures.isAlone()) {
            helper.succeed();
            return;
        }
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.DIAMOND_SWORD);
        Runes.apply(sword);
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        mare.setRare(true);
        Fixtures.kill(player, mare);
        var smite = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SMITE);
        helper.assertValueEqual(sword.getEnchantments().getLevel(smite), 2, "Smite from a rare one");
        helper.assertValueEqual(Runes.uses(sword), 2, "uses");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void nothingElseOfOursCanBeCrafted(GameTestHelper helper) {
        if (Fixtures.isAlone()) {
            var ours = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .map(recipe -> recipe.id().identifier()).filter(id -> id.getNamespace().equals("spellbeasts")).map(Object::toString).sorted().toList();
            helper.assertValueEqual(ours, java.util.List.of("spellbeasts:bestiary", "spellbeasts:bone_meal_from_petrified_bone", "spellbeasts:petrified_bone", "spellbeasts:rune_stone"), "recipes");
        }
        helper.succeed();
    }

    /** Every beast has something to give and a home, though another mod may bring its beasts in its own way. */
    @GameTest
    public void everyBeastGivesSomething(GameTestHelper helper) {
        BeastTypes.all().stream().filter(type -> type.hasLairs() || Fixtures.isAlone())
                .forEach(type -> helper.assertTrue(type.hasLairs() && !type.gives().isEmpty(), type.id() + " gives nothing"));
        helper.succeed();
    }
}
