package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Quarrymole: a mole that bursts out of the walls around miners. */
public final class QuarrymoleModule {
    static final SoundEvent SCRATCH = ModSounds.register("beast.quarrymole.scratch");
    static final SoundEvent RUMBLE = ModSounds.register("beast.quarrymole.rumble");
    static final SoundEvent BURST_OUT = ModSounds.register("beast.quarrymole.burst");
    static final SoundEvent RAKE = ModSounds.register("beast.quarrymole.rake");
    static final SoundEvent SNIFF = ModSounds.register("beast.quarrymole.sniff");
    static final SoundEvent HURT = ModSounds.register("beast.quarrymole.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.quarrymole.death");
    /** Its power holds a creature, or fells a tree. */
    static final SoundEvent POWER = ModSounds.register("power.quarrymole");

    /** It lives below this height. */
    private static final int HIGHEST = 45;

    public static final BeastType<Quarrymole> TYPE = BeastType.builder("quarrymole", Quarrymole::new)
            .sounds(SNIFF, HURT, DEATH)
            // A little narrower than it looks, so that every level fits through a tunnel one block wide.
            .size(0.86F, 0.9F).health(115).speed(3)
            .color(0xB98A6A)
            .gives(BeastGroup.CAVES, Enchantments.SWIFT_SNEAK)
            .power(new QuarrymolePower())
            .attacks(Quarrymole.BURST, Quarrymole.RAKE, Quarrymole.RAKE_LEFT, Quarrymole.MOUND_RUN, Quarrymole.DIG_IN, Quarrymole.DIG_OUT,
                    Quarrymole.FISSURE, Quarrymole.UPHEAVAL)
            .rareAttacks(Quarrymole.FISSURE, Quarrymole.UPHEAVAL).rareScale(1.25F)
            .underground()
            .spawns((level, pos, hunter) -> pos.getY() < HIGHEST && (hunter == null || MinedStone.hasMinedEnough(hunter)))
            .bait(Items.POTATO)
            .register();

    /** Loading this class registers the beast and its sounds. */
    public static void register() {
        MinedStone.register();
    }

    private QuarrymoleModule() {
    }
}
