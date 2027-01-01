package dev.spellbeasts.beast.mothershell;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** Grandmother Shell: a spell boss, a tortoise as old as the hills. */
public final class MotherShellModule {
    public static final SoundEvent AMBIENT = ModSounds.register("beast.mother_shell.ambient");
    public static final SoundEvent HURT = ModSounds.register("beast.mother_shell.hurt");
    public static final SoundEvent DEATH = ModSounds.register("beast.mother_shell.death");
    public static final SoundEvent VOICE = ModSounds.register("beast.mother_shell.voice");
    public static final SoundEvent SWING = ModSounds.register("beast.mother_shell.swing");
    public static final SoundEvent STAMP_SOUND = ModSounds.register("beast.mother_shell.stamp");
    public static final SoundEvent PLOUGHS = ModSounds.register("beast.mother_shell.ploughs");
    public static final SoundEvent STUCK_SOUND = ModSounds.register("beast.mother_shell.stuck");
    public static final SoundEvent PULL = ModSounds.register("beast.mother_shell.pull");
    public static final SoundEvent CRACK = ModSounds.register("beast.mother_shell.crack");
    public static final SoundEvent CLANG = ModSounds.register("beast.mother_shell.clang");
    public static final SoundEvent SHAKE = ModSounds.register("beast.mother_shell.shake");
    public static final SoundEvent HEAVE = ModSounds.register("beast.mother_shell.heave");
    public static final SoundEvent CRASH = ModSounds.register("beast.mother_shell.crash");

    public static final BeastType<MotherShell> TYPE = BeastType.builder("mother_shell", MotherShell::new)
            .size(2.6F, 2.5F).health(380).strength(1.5F).speed(3.4F)
            .sounds(AMBIENT, HURT, DEATH)
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0x6E7F45)
            .bossOf(Set.of(BeastGroup.DESERT, BeastGroup.JUNGLE, BeastGroup.FOREST), List.of(Enchantments.PROTECTION, Enchantments.UNBREAKING, Enchantments.POWER))
            .attacks(MotherShell.PLOUGH, MotherShell.STAMP, MotherShell.SWEEP, MotherShell.TAIL, MotherShell.STONES, MotherShell.BUCK, MotherShell.STUCK)
            .rareScale(1.12F)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private MotherShellModule() {
    }
}
