package dev.spellbeasts.beast.emberwolf;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;

/** The Emberwolf: a burning wolf that circles and lunges. */
public final class EmberwolfModule {
    public static final BeastType<Emberwolf> TYPE = BeastType.builder("emberwolf", Emberwolf::new)
            .size(0.9F, 1.1F).health(30).speed(5).fireImmune()
            .color(0xFF7A1F)
            .attacks(Emberwolf.LUNGE, Emberwolf.SNAP)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level) && !level.isRaining())
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
    }

    private EmberwolfModule() {
    }
}
