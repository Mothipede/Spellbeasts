package dev.spellbeasts.beast.razorback;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Razorback: a boar that fights like a bull. A rare one is old and scarred, and three blades on its back have grown into razors. */
public final class RazorbackModule {
    public static final BeastType<Razorback> TYPE = BeastType.builder("razorback", Razorback::new)
            .size(1.3F, 1.4F).health(140).speed(3)
            .sounds(Razorback.AMBIENT, Razorback.HURT, Razorback.DEATH)
            .color(0xC9B79A)
            .gives(BeastGroup.PLAINS, Enchantments.SHARPNESS, Enchantments.LUNGE)
            .attacks(Razorback.CHARGE, Razorback.SWEEP, Razorback.WALLOW_LEFT, Razorback.WALLOW_RIGHT,
                    Razorback.RAMPAGE, Razorback.QUAKE, Razorback.RAZOR_SPIN)
            .rareAttacks(Razorback.RAMPAGE, Razorback.QUAKE, Razorback.RAZOR_SPIN).rareScale(1.15F)
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
    }

    private RazorbackModule() {
    }
}
