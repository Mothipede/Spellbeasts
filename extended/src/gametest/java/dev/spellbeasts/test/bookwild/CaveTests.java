package dev.spellbeasts.test.bookwild;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.bookwild.CaveSpores;
import dev.spellbeasts.bookwild.SpikeBlock;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The caves of the Bookwild: spores, candles and the ore. */
public class CaveTests {
    /** A player in a small room deep in the rock of the Bookwild, or on the land above it. */
    private static ServerPlayer playerAt(GameTestHelper helper, int x, boolean deep) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        BlockPos room = new BlockPos(x, 14, 4008);
        int land = wild.getChunk(room).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, room.getX(), room.getZ());
        BlockPos.betweenClosed(room.offset(-7, 0, -7), room.offset(7, 3, 7)).forEach(pos -> wild.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        ServerPlayer player = Fixtures.player(wild, Vec3.atBottomCenterOf(deep ? room : room.atY(land + 1)), new GameProfile(UUID.randomUUID(), "caver"));
        player.getFoodData().setFoodLevel(10);
        return player;
    }

    private static void breathe(ServerPlayer player, int seconds) {
        for (int i = 0; i < seconds; i++) {
            CaveSpores.second(player.level(), player);
        }
    }

    /** A whole heart on Hard, and never nothing, or Peaceful would be a way to stay in the caves. */
    @GameTest
    public void toxicAirHurtsLessOnEasierDifficulties(GameTestHelper helper) {
        for (var harm : Map.of(Difficulty.HARD, 2F, Difficulty.NORMAL, 1.6F, Difficulty.EASY, 1.2F, Difficulty.PEACEFUL, 1.2F).entrySet()) {
            ServerPlayer player = playerAt(helper, 4208, true);
            CaveSpores.setBreathed(player, CaveSpores.HARMLESS);
            Fixtures.on(harm.getKey(), player.level(), () -> breathe(player, 1));
            helper.assertTrue(Math.abs(player.getMaxHealth() - player.getHealth() - harm.getValue()) < 0.01,
                    "On " + harm.getKey() + " it should cost " + harm.getValue() + ", has " + player.getHealth());
            Fixtures.leave(player);
        }
        helper.succeed();
    }

    @GameTest
    public void sporesChokeAfterAWhileWhateverIsWorn(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, 4008, true);
        var registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (var armor : Map.of(EquipmentSlot.HEAD, Items.NETHERITE_HELMET, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE,
                EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, EquipmentSlot.FEET, Items.NETHERITE_BOOTS).entrySet()) {
            ItemStack piece = new ItemStack(armor.getValue());
            piece.enchant(registry.getOrThrow(Enchantments.PROTECTION), 5);
            player.setItemSlot(armor.getKey(), piece);
        }
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 3));
        breathe(player, CaveSpores.HARMLESS);
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "harmless for the first " + CaveSpores.HARMLESS + " seconds");
        breathe(player, 1);
        helper.assertTrue(player.getHealth() == player.getMaxHealth() - 2, "should lose a heart through armor and Resistance, has " + player.getHealth());
        int seconds = 1;
        while (player.isAlive() && seconds < 200) {
            // The best food there is, all the time.
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(20);
            for (int tick = 0; tick < 20; tick++) {
                player.getFoodData().tick(player);
            }
            breathe(player, 1);
            seconds++;
        }
        helper.assertTrue(seconds == 10, "killed after " + seconds + " seconds of choking");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void freshAirFillsTheMeterSlowly(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, 4108, true);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        breathe(player, 45);
        double half = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        breathe(player, 45);
        double empty = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(speed > half && half > empty && empty > speed / 2, "should get slower and slower: " + speed + ", " + half + ", " + empty);
        Vec3 deep = player.position();
        player.setPos(deep.x, 120, deep.z);
        breathe(player, 1);
        helper.assertTrue(CaveSpores.air(player) == CaveSpores.Air.CLEAN, "no fog outside the caves");
        helper.assertTrue(CaveSpores.toxicity(player) > 0.9, "one breath filled the meter to " + CaveSpores.toxicity(player));
        breathe(player, 29);
        helper.assertTrue(CaveSpores.breathed(player) == 0 && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "should be well again after half a minute");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void flamesCleanTheAir(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, 4208, true);
        BlockPos spot = player.blockPosition().east(2);
        BlockState candle = Blocks.CANDLE.defaultBlockState();
        for (BlockState flame : List.of(candle.setValue(AbstractCandleBlock.LIT, true), Blocks.TORCH.defaultBlockState(), Blocks.FIRE.defaultBlockState(), Blocks.CAMPFIRE.defaultBlockState())) {
            CaveSpores.setBreathed(player, 60);
            player.level().setBlock(spot, flame, Block.UPDATE_CLIENTS);
            breathe(player, 10);
            helper.assertTrue(CaveSpores.air(player) == CaveSpores.Air.BESIDE_FLAME, "the fog should clear beside " + flame);
            helper.assertTrue(CaveSpores.breathed(player) == 30, flame + " left " + CaveSpores.breathed(player) + " after 10 seconds");
        }
        for (BlockState dark : List.of(candle, Blocks.REDSTONE_TORCH.defaultBlockState(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false))) {
            CaveSpores.setBreathed(player, 60);
            player.level().setBlock(spot, dark, Block.UPDATE_CLIENTS);
            breathe(player, 10);
            helper.assertTrue(CaveSpores.air(player) == CaveSpores.Air.TOXIC, "the fog should stay beside " + dark);
            helper.assertTrue(CaveSpores.breathed(player) == 70, dark + " shouldn't clean the air");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Under a strong light, where the game's own ice is gone at its first random tick. */
    @GameTest
    public void whiteIceNeverMelts(GameTestHelper helper) {
        BlockState ice = BookwildBlocks.WHITE_ICE.defaultBlockState();
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, ice);
        helper.setBlock(pos.above(), Blocks.GLOWSTONE);
        helper.assertFalse(ice.isRandomlyTicking(), "it has nothing to melt with");
        helper.assertTrue(ice.getBlock().getFriction() == Blocks.BLUE_ICE.getFriction(), "should be as slippery as blue ice");
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(BookwildBlocks.WHITE_ICE, pos);
            helper.succeed();
        });
    }

    @GameTest
    public void spikesGetThickerAndFallWithTheirRoot(GameTestHelper helper) {
        BlockPos root = new BlockPos(1, 1, 1);
        helper.setBlock(root.below(), Blocks.STONE);
        for (int i = 0; i < 3; i++) {
            helper.setBlock(root.above(i), CaveBlocks.RED_SPIKE.defaultBlockState().setValue(SpikeBlock.HANGING, false));
        }
        helper.assertBlockProperty(root, SpikeBlock.THICK, 2);
        helper.assertBlockProperty(root.above(), SpikeBlock.THICK, 1);
        helper.assertBlockProperty(root.above(2), SpikeBlock.THICK, 0);
        helper.setBlock(root.below(), Blocks.AIR);
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.AIR, root.above(2)));
    }

    @GameTest
    public void oreIsAsHardAsObsidian(GameTestHelper helper) {
        BlockState ore = BookwildBlocks.RUNESILVER_ORE.defaultBlockState();
        helper.assertTrue(ore.getDestroySpeed(helper.getLevel(), BlockPos.ZERO) == Blocks.OBSIDIAN.defaultBlockState().getDestroySpeed(helper.getLevel(), BlockPos.ZERO), "hardness");
        helper.assertFalse(new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore), "diamond should not be enough");
        helper.assertTrue(new ItemStack(Items.NETHERITE_PICKAXE).isCorrectToolForDrops(ore), "netherite should do");
        helper.assertTrue(new ItemStack(BookwildItems.RUNESILVER_PICKAXE).isCorrectToolForDrops(ore), "runesilver should mine its own ore");
        helper.succeed();
    }
}
