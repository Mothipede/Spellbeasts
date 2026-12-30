package dev.spellbeasts.places;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;

/** The two small places of Extended, tested like those in {@link PlaceTests}. */
public final class PlaceExtendedTests {
    @GameTest(maxTicks = 2000)
    public void beastDen(GameTestHelper helper) {
        PlaceTests.everyLook(helper, "beast_den", 41000, (level, name, piece) -> {
            List<BeastEntity> beasts = PlaceTests.entities(level, piece.getBoundingBox().inflatedBy(4), BeastEntity.class);
            helper.assertTrue(beasts.size() == 1 && beasts.getFirst().isPersistenceRequired() && beasts.getFirst().hasHome(), name + "at home are " + beasts);
            for (int z = 2; z <= 8; z++) {
                for (int y = 0; y < 3; y++) {
                    helper.assertTrue(level.isEmptyBlock(piece.world(6, y, z)), name + "something bars the den at " + piece.world(6, y, z));
                }
            }
        });
    }

    @GameTest(maxTicks = 2000)
    public void drownedReadingRoom(GameTestHelper helper) {
        PlaceTests.everyLook(helper, "drowned_reading_room", 43000, (level, name, piece) ->
                PlaceTests.hasOneBook(helper, level, name + "books on a lectern", piece));
    }

    @GameTest
    public void everyDenHasABeastToLiveInIt(GameTestHelper helper) {
        helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("beast_den")).biomes()
                .forEach(biome -> helper.assertFalse(BeastTypes.onLandIn(biome).isEmpty(), "No beast lives in " + biome));
        helper.succeed();
    }
}
