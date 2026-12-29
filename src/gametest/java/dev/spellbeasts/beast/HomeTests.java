package dev.spellbeasts.beast;

import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** Which beasts belong in a cave. In this package because the hunts keep that to themselves. */
public final class HomeTests {

    @GameTest
    public void onlyTheIceCavesAreOpenToBeastsOfTheSurface(GameTestHelper helper) {
        Holder<Biome> iceCaves = biome(helper, Biomes.ICE_CAVES);
        Holder<Biome> plains = biome(helper, Biomes.PLAINS);
        helper.assertTrue(Hunts.isAtHome(EmberwolfModule.TYPE, true, iceCaves), "Its biomes decide whether it lives there");
        helper.assertFalse(Hunts.isAtHome(EmberwolfModule.TYPE, true, plains), "A wolf in an ordinary cave");
        helper.assertTrue(Hunts.isAtHome(EmberwolfModule.TYPE, false, plains), "A wolf on the surface");
        helper.assertTrue(Hunts.isAtHome(QuarrymoleModule.TYPE, true, plains), "A mole in a cave");
        helper.assertFalse(Hunts.isAtHome(QuarrymoleModule.TYPE, false, iceCaves), "A mole on the surface");
        helper.succeed();
    }

    private static Holder<Biome> biome(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
    }
}
