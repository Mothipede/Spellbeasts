package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;

/** Father Fathom, the Elder of the water, with his arena. */
public final class FatherFathomModule {
    /** Not the call: that one is a warning. */
    static final SoundEvent AMBIENT = ModSounds.register("boss.father_fathom.ambient");
    static final SoundEvent VOICE = ModSounds.register("boss.father_fathom.voice");
    static final SoundEvent HURT = ModSounds.register("boss.father_fathom.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.father_fathom.death");
    static final SoundEvent SWELL = ModSounds.register("boss.father_fathom.swell");
    static final SoundEvent JET = ModSounds.register("boss.father_fathom.jet");
    static final SoundEvent SPLAT = ModSounds.register("boss.father_fathom.splat");
    static final SoundEvent SWING = ModSounds.register("boss.father_fathom.swing");
    static final SoundEvent SLAM = ModSounds.register("boss.father_fathom.slam");
    static final SoundEvent DRINK = ModSounds.register("boss.father_fathom.drink");
    static final SoundEvent CHOKE = ModSounds.register("boss.father_fathom.choke");
    static final SoundEvent FLOOD = ModSounds.register("boss.father_fathom.flood");
    static final SoundEvent FOULED = ModSounds.register("boss.father_fathom.fouled");
    static final SoundEvent CLEARED = ModSounds.register("boss.father_fathom.cleared");

    public static final BossType<FatherFathom> TYPE = BossType.register("father_fathom", FatherFathom::new, 2.4F, 2.6F, Boss.attributes(700, 4.6),
            List.of(Boss.PHASE_CHANGE, FatherFathom.INK_JET, FatherFathom.SWEEP_LEFT, FatherFathom.SWEEP_RIGHT, FatherFathom.SHOT,
                    FatherFathom.GRASP, FatherFathom.CRUSH, FatherFathom.INK_RAIN, FatherFathom.DRINK_UP, FatherFathom.FLOOD),
            RiptailModule.TYPE, new FatherFathomArena(), SoundEvents.MUSIC_DISC_RELIC,
            new FighterSounds(AMBIENT, HURT, DEATH), BossEvent.BossBarColor.PURPLE);

    /** Loading this class has already registered the boss. */
    public static void register() {
        DeepBreath.register();
    }

    private FatherFathomModule() {
    }
}
