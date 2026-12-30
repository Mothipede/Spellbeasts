package dev.spellbeasts.places;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.places.PlaceStructure.Kind;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Which small places there are with and without the parts for the add-on. {@link PlacePictures} checks it in a normal world. */
public final class BasePlaceTests {
    @GameTest
    public void densAreForTheAddOn(GameTestHelper helper) {
        for (Kind kind : Kind.values()) {
            helper.assertValueEqual(kind.isInPlay(), kind != Kind.BEAST_DEN || SpellbeastsConfig.isExtended(), kind.getSerializedName() + " in play");
        }
        helper.succeed();
    }
}
