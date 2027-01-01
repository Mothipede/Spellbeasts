package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import net.minecraft.world.entity.EntitySpawnReason;

/** What the tests of Extended need besides {@link Fixtures}. */
public final class ExtendedFixtures {
    /** Makes this one of the shapes of a shapeshifter, so it is only here for that fight. */
    public static void borrow(BeastEntity beast) {
        Shapeshifter shapeshifter = ShapeshifterModule.SHAPESHIFTER.entity().create(beast.level(), EntitySpawnReason.COMMAND);
        shapeshifter.setLands(Lands.BLACK_LAKES);
        ExtendedBeast.of(beast).standFor(shapeshifter);
    }

    private ExtendedFixtures() {
    }
}
