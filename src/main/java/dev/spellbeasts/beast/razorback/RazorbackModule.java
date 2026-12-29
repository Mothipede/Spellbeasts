package dev.spellbeasts.beast.razorback;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Razorback: a boar that fights like a bull. */
public final class RazorbackModule {
    public static final BeastType<Razorback> TYPE = BeastType.builder("razorback", Razorback::new)
            .size(1.3F, 1.4F).health(60).speed(2.1F)
            .color(0xC9B79A)
            .gives(BeastGroup.PLAINS, Enchantments.SHARPNESS, Enchantments.LUNGE)
            .power(new RazorbackPower())
            .attacks(Razorback.CHARGE, Razorback.SWEEP, Razorback.KICK)
            .noticesWithin(10)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
            .bait(Items.APPLE).sleepsAtSunrise()
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
    }

    private RazorbackModule() {
    }
}
