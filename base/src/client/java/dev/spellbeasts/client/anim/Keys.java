package dev.spellbeasts.client.anim;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import org.joml.Vector3f;

/**
 * Short words for the generated {@code *Animations} classes, which would be ten times as long in the game's own notation.
 * Times are ticks, turns degrees, moves pixels with up as plus, scales factors.
 */
public final class Keys {
    private Keys() { }

    /** One key before it is known what it moves. */
    public record Key(float tick, float x, float y, float z, AnimationChannel.Interpolation way) { }

    /** A key reached on a smooth curve. */
    public static Key key(double tick, double x, double y, double z) {
        return new Key((float) tick, (float) x, (float) y, (float) z, AnimationChannel.Interpolations.CATMULLROM);
    }

    /** A key reached in a straight line, for sudden moves and for feet that must not slide. */
    public static Key line(double tick, double x, double y, double z) {
        return new Key((float) tick, (float) x, (float) y, (float) z, AnimationChannel.Interpolations.LINEAR);
    }

    /** Turns a part. */
    public static AnimationChannel rot(Key... keys) {
        return channel(AnimationChannel.Targets.ROTATION, k -> KeyframeAnimations.degreeVec(k.x, k.y, k.z), keys);
    }

    /** Moves a part. */
    public static AnimationChannel pos(Key... keys) {
        return channel(AnimationChannel.Targets.POSITION, k -> KeyframeAnimations.posVec(k.x, k.y, k.z), keys);
    }

    /** Stretches a part. */
    public static AnimationChannel scale(Key... keys) {
        return channel(AnimationChannel.Targets.SCALE, k -> KeyframeAnimations.scaleVec(k.x, k.y, k.z), keys);
    }

    /** How a key's three numbers become the game's vector. */
    private interface ToVector { Vector3f of(Key key); }

    private static AnimationChannel channel(AnimationChannel.Target target, ToVector vector, Key... keys) {
        Keyframe[] frames = new Keyframe[keys.length];
        for (int i = 0; i < keys.length; i++) frames[i] = new Keyframe(keys[i].tick / 20, vector.of(keys[i]), keys[i].way);
        return new AnimationChannel(target, frames);
    }
}
