package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Worlds from before catching beasts was taken out. */
public final class OldGearTests {
    /** A sword that is hot and holds a beast stays a sword. */
    @GameTest
    public void gearWithABeastInItIsStillThere(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.getInventory().setItem(3, new ItemStack(Items.NETHERITE_SWORD));
        player.getInventory().setItem(4, new ItemStack(Items.DIAMOND, 5));
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        CompoundTag sword = saved.getListOrEmpty("Inventory").stream().map(CompoundTag.class::cast)
                .filter(item -> item.getStringOr("id", "").equals("minecraft:netherite_sword")).findFirst().orElseThrow();
        CompoundTag components = new CompoundTag();
        components.store("minecraft:damage", Codec.INT, NbtOps.INSTANCE, 7);
        components.putLong("spellbeasts:heat", 5000);
        CompoundTag beast = new CompoundTag();
        beast.putString("type", "spellbeasts:emberwolf");
        beast.putInt("level", 4);
        ListTag beasts = new ListTag();
        beasts.add(beast);
        components.put("spellbeasts:beasts", beasts);
        sword.put("components", components);
        ServerPlayer loaded = Fixtures.player(helper, MIDDLE);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), saved));
        ItemStack left = loaded.getInventory().getItem(3);
        helper.assertTrue(left.is(Items.NETHERITE_SWORD), "The sword is gone: " + left);
        helper.assertValueEqual(left.getDamageValue(), 7, "its wear");
        helper.assertValueEqual(loaded.getInventory().countItem(Items.DIAMOND), 5, "diamonds beside it");
        Fixtures.leave(player);
        Fixtures.leave(loaded);
        helper.succeed();
    }
}
