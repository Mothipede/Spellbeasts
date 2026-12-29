package dev.spellbeasts.client.beast;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** What the renderer needs to know about a beast in one frame. Beasts with more to show extend it. */
public class BeastRenderState extends LivingEntityRenderState {
    /** Name of the attack to show, or null. */
    public String attack;
    public boolean isOpen;
    public boolean isWeak;
    /** Whether it wears the scar of an old foe. */
    public boolean isScarred;
    /** How far it has settled down to eat or to sleep, 0 to 1. */
    public float eating;
    public float sleeping;
    /** How long the attack or the open state has been going. */
    public final AnimationState action = new AnimationState();

    /** Whether its eyes are shut by now. */
    public final boolean isAsleep() {
        return sleeping > 0.5F;
    }
}
