package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** What Extended adds to {@link GravemareTests}. */
public final class GravemareExtendedTests {
    /** The game would save it with its rider, and then there would be two. */
    @GameTest(structure = GravemareTests.ARENA, maxTicks = 600)
    public void nobodyRidesABorrowedOne(GameTestHelper helper) {
        ServerPlayer player = GravemareTests.arena(helper, GravemareTests.BESIDE);
        Gravemare mare = GravemareTests.mare(helper, player, GravemareTests.CENTRE, 3);
        ExtendedFixtures.borrow(mare);
        int[] rested = {0};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            GravemareTests.touch(player, mare);
            helper.assertFalse(player.isPassenger(), "Nobody should get on");
            boolean rears = mare.currentAttack() == Gravemare.REAR;
            rested[0] += rears ? 1 : 0;
            if (!rears && rested[0] > Gravemare.REAR.windUp() + Gravemare.REAR.active()) {
                // It has hung its head and got up again.
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(environment = "spellbeasts_test:night")
    public void comesToThePlainsAtNight(GameTestHelper helper) {
        assertComes(helper, true);
    }

    /** The test world stands still in the morning. */
    @GameTest
    public void staysAwayByDay(GameTestHelper helper) {
        assertComes(helper, false);
    }

    // Helpers

    private static void assertComes(GameTestHelper helper, boolean isNight) {
        for (ResourceKey<Biome> key : List.of(Biomes.PLAINS, Biomes.SAVANNA, Biomes.DARK_FOREST, Biomes.SWAMP)) {
            Holder<Biome> biome = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
            helper.assertTrue(biome.is(GravemareModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        helper.assertValueEqual(BeastTraits.of(GravemareModule.TYPE).spawns().fits(helper.getLevel(), player.blockPosition(), player), isNight, "comes now");
        Fixtures.leave(player);
        helper.succeed();
    }
}
