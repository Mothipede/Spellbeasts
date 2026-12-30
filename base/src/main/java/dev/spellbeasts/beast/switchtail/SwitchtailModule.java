package dev.spellbeasts.beast.switchtail;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Switchtail: a lemur that lays rings of light and trades places with you. Make it land in its own ring. */
public final class SwitchtailModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    static final SoundEvent SCREECH = sound("attack");
    /** The tail hits the ground like a whip. */
    static final SoundEvent CRACK = sound("crack");
    /** Rises for as long as the wind-up of a trade, and breaks off when it happens. */
    static final SoundEvent TREMBLE = sound("tremble");
    static final SoundEvent TRADE = sound("trade");
    /** A ring has closed for good: from now on it catches. */
    static final SoundEvent RING_READY = sound("ring_ready");
    static final SoundEvent RING_SNAP = sound("ring_snap");

    public static final BeastType<Switchtail> TYPE = BeastType.builder("switchtail", Switchtail::new)
            .size(0.8F, 0.95F).health(120).speed(5.2F)
            .sounds(AMBIENT, HURT, DEATH)
            .color(0xA65FD6)
            .attacks(Switchtail.SNARE, Switchtail.SWAP, Switchtail.SCRATCH, Switchtail.CAGE, Switchtail.LASH, Switchtail.JUGGLE)
            .rareAttacks(Switchtail.CAGE, Switchtail.LASH, Switchtail.JUGGLE).rareScale(1.4F)
            .gives(BeastGroup.JUNGLE, Enchantments.QUICK_CHARGE, Enchantments.PROJECTILE_PROTECTION)
            .register();

    /** One of its rings. It is gone after a few seconds, so it is never saved. */
    // It never moves, so clients need no updates of its place.
    public static final EntityType<TailRing> RING = ModEntities.fleeting("tail_ring", TailRing::new, TailRing.RADIUS * 2, 0.1F, 8, Integer.MAX_VALUE);

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.switchtail." + name);
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private SwitchtailModule() {
    }
}
