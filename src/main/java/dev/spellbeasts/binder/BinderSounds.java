package dev.spellbeasts.binder;

import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The sounds of the Binders, described in {@code src/main/sounds/binder.json}. */
public final class BinderSounds {
    static final SoundEvent AMBIENT = ModSounds.register("binder.ambient");
    static final SoundEvent HURT = ModSounds.register("binder.hurt");
    static final SoundEvent DEATH = ModSounds.register("binder.death");
    /** The chain belt, with every step. */
    static final SoundEvent STEP = ModSounds.register("binder.step");
    /** Something bounces off the Guard's shield. */
    static final SoundEvent SHIELD = ModSounds.register("binder.shield");
    /** An axe has jammed the Guard's shield. */
    static final SoundEvent SHIELD_JAMMED = ModSounds.register("binder.shield_jammed");
    /** The Guard's shield shove lands. */
    static final SoundEvent SHOVE = ModSounds.register("binder.shove");
    /** The Guard jumps. */
    static final SoundEvent LEAP = ModSounds.register("binder.leap");
    /** The Guard's mace comes down. */
    static final SoundEvent SMASH = ModSounds.register("binder.smash");
    /** The Catcher swings his book. */
    static final SoundEvent SLAP = ModSounds.register("binder.slap");
    /** The Catcher whirls his chain, a few times before each throw. */
    static final SoundEvent WHIRL = ModSounds.register("binder.whirl");
    static final SoundEvent THROW = ModSounds.register("binder.throw");
    /** A chain closes round a player, or comes off. */
    static final SoundEvent CHAIN_ON = ModSounds.register("binder.chain_on");
    static final SoundEvent CHAIN_OFF = ModSounds.register("binder.chain_off");
    /** The Catcher takes a beast. */
    static final SoundEvent ROB = ModSounds.register("binder.rob");
    /** The Scribe flicks his quill. */
    static final SoundEvent INK_SHOT = ModSounds.register("binder.ink_shot");
    static final SoundEvent INK_SPLASH = ModSounds.register("binder.ink_splash");
    /** The Scribe's stain starts to spread. */
    static final SoundEvent BLOT = ModSounds.register("binder.blot");
    /** The Scribe lights a roll of paper at his candle, and swings it. */
    static final SoundEvent LIGHT = ModSounds.register("binder.light");
    static final SoundEvent BURN = ModSounds.register("binder.burn");

    /** The same mask as the others, on a bigger throat. */
    static final SoundEvent KEYMASTER_AMBIENT = ModSounds.register("keymaster.ambient");
    static final SoundEvent KEYMASTER_HURT = ModSounds.register("keymaster.hurt");
    static final SoundEvent KEYMASTER_DEATH = ModSounds.register("keymaster.death");
    /** Five keys fly. */
    static final SoundEvent KEYS = ModSounds.register("keymaster.keys");
    static final SoundEvent KEY_LANDS = ModSounds.register("keymaster.key_lands");
    /** The Keymaster's chain goes round once. */
    static final SoundEvent SWEEP = ModSounds.register("keymaster.sweep");
    /** The great key goes into the floor, and a second later the ring of keys snaps shut. */
    static final SoundEvent STAB = ModSounds.register("keymaster.stab");
    static final SoundEvent SHUT = ModSounds.register("keymaster.shut");
    /** The great key turns, three times before each Turnkey. */
    static final SoundEvent CLICK = ModSounds.register("keymaster.click");
    /** The Keymaster pulls a beast out of an item, and it jumps back in. */
    static final SoundEvent PULL = ModSounds.register("keymaster.pull");
    static final SoundEvent RETURN = ModSounds.register("keymaster.return");

    /** Loads this class, which registers the sounds. */
    static void register() {
    }

    private BinderSounds() {
    }
}
