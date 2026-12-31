package dev.spellbeasts.lightning;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;

/** Bolts that only look like lightning, and the ring on the ground that warns of one. For everyone who calls lightning. */
public final class LightningModule {
    /** For when a ring stands still. */
    public static final SoundEvent RING_SOUND = ModSounds.register("lightning.ring");
    static final SoundEvent BOLT_SOUND = ModSounds.register("lightning.bolt");

    /** See {@link Lightning#damage}. In the tag for damage that shields don't stop, because it comes from above. */
    static final ResourceKey<DamageType> BOLT_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("bolt"));

    /** Also for those who mark the ground without lightning. Sent every tick, so that one that follows someone moves smoothly. */
    public static final EntityType<GroundMark> MARK = ModEntities.register(Spellbeasts.id("ground_mark"),
            ModEntities.<GroundMark>fleeting(GroundMark::new, 0.1F, 0.1F, 4, 1).fireImmune());
    // As far to see as the vanilla one.
    public static final EntityType<Lightning.Bolt> BOLT = ModEntities.register(Spellbeasts.id("bolt"),
            ModEntities.<Lightning.Bolt>fleeting(Lightning.Bolt::new, 0, 0, 16, Integer.MAX_VALUE).fireImmune());

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private LightningModule() {
    }
}
