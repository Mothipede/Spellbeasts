package dev.spellbeasts.beast.spit;

import dev.spellbeasts.util.ModEntities;
import net.minecraft.world.entity.EntityType;

/** The drops that curse beasts spit. */
public final class SpitModule {
    public static final EntityType<Spit> SPIT = ModEntities.fleeting("spit", Spit::new, Spit.SIZE, Spit.SIZE, 4, 20);

    /** Loads this class, which registers the drop. */
    public static void register() {
    }

    private SpitModule() {
    }
}
