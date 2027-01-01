package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** What Extended adds to {@link RimehareTests}. */
public final class RimehareExtendedTests {
    /** The test world stands still in the morning, so by day is what it can ask here. */
    @GameTest
    public void livesOnSnowAndByDayOnlyInIceCaves(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.SNOWY_PLAINS, Biomes.FROZEN_RIVER, Biomes.DEEP_FROZEN_OCEAN, Biomes.ICE_CAVES)) {
            helper.assertTrue(biome(helper, key).is(RimehareModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        helper.assertFalse(biome(helper, Biomes.PLAINS).is(RimehareModule.TYPE.biomes()), "In the plains");
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BlockPos pos = player.blockPosition();
        helper.setBiome(Biomes.SNOWY_PLAINS);
        helper.assertFalse(BeastTraits.of(RimehareModule.TYPE).spawns().fits(helper.getLevel(), pos, player), "By day on the surface");
        helper.setBiome(Biomes.ICE_CAVES);
        helper.assertTrue(BeastTraits.of(RimehareModule.TYPE).spawns().fits(helper.getLevel(), pos, player), "By day in an ice cave");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static Holder<Biome> biome(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
    }
}
