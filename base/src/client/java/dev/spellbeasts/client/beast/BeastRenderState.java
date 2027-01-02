package dev.spellbeasts.client.beast;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** What the renderer needs to know about a beast in one frame. Beasts with more to show extend it. */
public class BeastRenderState extends LivingEntityRenderState {
    /** Name of the attack to show, or null. */
    public String attack;
    public boolean isOpen;
    public boolean isWeak;
    /** One of the scarier few, see {@code BeastEntity.isRare}. */
    public boolean isRare;
    public boolean isSecond;
    /** How far it has settled down to eat or to sleep, 0 to 1. */
    public float eating;
    public float sleeping;
    /** How much of its flying animation to show, 0 on the ground to 1 in the air. */
    public float flight;
    /** Only spell bosses have one. */
    final Aura aura = new Aura();
    /** How long the attack or the open state has been going. */
    public final AnimationState action = new AnimationState();

    /** How much of its usual movement is left while it settles down, 1 to 0. */
    public final float upright() {
        return 1 - Math.min(eating + sleeping, 1);
    }

    /** Whether its eyes are shut by now. */
    public final boolean isAsleep() {
        return sleeping > 0.5F;
    }
}
