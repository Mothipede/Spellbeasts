package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.ModEntities;
import net.minecraft.world.entity.EntityType;

/** The marks on the floor that show where a wide attack is about to hit, and what then comes out of it. */
public final class FloorMarks {
    public static final EntityType<FloorLine> LINE = ArenaThing.register("floor_line", FloorLine::new, 0.1F);
    public static final EntityType<FloorRing> RING = ArenaThing.register("floor_ring", FloorRing::new, 0.1F);

    public static final EntityType<Burst> BURST = ModEntities.register(Spellbeasts.id("burst"),
            ModEntities.<Burst>fleeting(Burst::new, 0.1F, 0.1F, 4, 20).fireImmune());

    public static final EntityType<Show> SHOW = ModEntities.register(Spellbeasts.id("show"),
            ModEntities.<Show>fleeting(Show::new, 0.1F, 0.1F, 5, 20).fireImmune());

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private FloorMarks() {
    }
}
