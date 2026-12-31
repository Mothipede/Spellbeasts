package dev.spellbeasts.test.bookwild;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.bookwild.CaveSpores;
import dev.spellbeasts.bookwild.SpikeBlock;
import dev.spellbeasts.test.Fixtures;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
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

    @GameTest
    public void sporesChokeAfterAWhileWhateverIsWorn(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, 4008, true);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        breathe(player, CaveSpores.HARMLESS);
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "harmless for the first " + CaveSpores.HARMLESS + " seconds");
        breathe(player, 3);
        helper.assertTrue(player.getHealth() == player.getMaxHealth() - 1, "should lose half a heart through armor, has " + player.getHealth());
        int seconds = 3;
        while (player.isAlive() && seconds < 200) {
            breathe(player, 1);
            seconds++;
        }
        helper.assertTrue(seconds > 25 && seconds < 60, "killed after " + seconds + " seconds of choking");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void freshAirClearsTheLungs(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, 4108, true);
        breathe(player, 60);
        helper.assertTrue(CaveSpores.breathed(player) == 60, "breathed " + CaveSpores.breathed(player));
        Vec3 deep = player.position();
        player.setPos(deep.x, 120, deep.z);
        breathe(player, 15);
        helper.assertTrue(CaveSpores.breathed(player) == 0, "still " + CaveSpores.breathed(player) + " after 15 seconds outside");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void candlesHelpUntilTheyGoOut(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, 4208, true);
        BlockPos candle = player.blockPosition().east(2);
        BlockState lit = Blocks.CANDLE.defaultBlockState().setValue(AbstractCandleBlock.LIT, true);
        breathe(player, 40);
        player.level().setBlockAndUpdate(candle, lit);
        breathe(player, 1);
        helper.assertTrue(CaveSpores.breathed(player) < 40, "a candle should clear the air");
        int seconds = 0;
        while (AbstractCandleBlock.isLit(player.level().getBlockState(candle)) && seconds < 1000) {
            breathe(player, 1);
            seconds++;
        }
        helper.assertTrue(seconds < 1000, "the candle never went out");
        breathe(player, 5);
        helper.assertTrue(CaveSpores.breathed(player) > 0, "the spores should be back");
        Fixtures.leave(player);
        helper.succeed();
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
