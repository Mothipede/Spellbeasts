package dev.spellbeasts.item;

import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** Hot items in the rain. In this package to choose the moment, so that the other tests keep their weather. */
public final class RainTests {
    @GameTest
    public void rainCoolsAHotSwordSlowly(GameTestHelper helper) {
        // Tests are in a desert, where it never rains.
        helper.setBiome(Biomes.PLAINS);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // Nor do they get wet, because each test has a roof of barriers.
        BlockPos sky = helper.getLevel().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
        helper.getLevel().removeBlock(sky.below(), false);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        long hot = BeastItems.heatLeft(sword, helper.getLevel());
        // The weather is put back within the same tick. It may be raining on all tests already.
        float before = helper.getLevel().getRainLevel(1);
        helper.getLevel().setRainLevel(0);
        Heating.cool(player, true);
        long dry = BeastItems.heatLeft(sword, helper.getLevel());
        helper.getLevel().setRainLevel(1);
        Heating.cool(player, false);
        long betweenTimes = BeastItems.heatLeft(sword, helper.getLevel());
        Heating.cool(player, true);
        helper.getLevel().setRainLevel(before);
        helper.assertValueEqual(dry, hot, "ticks left when dry");
        helper.assertValueEqual(betweenTimes, hot, "ticks left in a second in which rain doesn't count");
        helper.assertValueEqual(BeastItems.heatLeft(sword, helper.getLevel()), hot - 600, "ticks left after it rained on the sword");
        Fixtures.leave(player);
        helper.succeed();
    }
}
