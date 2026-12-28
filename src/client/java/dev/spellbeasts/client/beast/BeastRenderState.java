package dev.spellbeasts.client.beast;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** What the renderer needs to know about a beast in one frame. Beasts with more to show extend it. */
public class BeastRenderState extends LivingEntityRenderState {
    /** Name of the attack to show, or null. */
    public String attack;
    public boolean isOpen;
    public boolean isWeak;
    /** How long the attack or the open state has been going. */
    public final AnimationState action = new AnimationState();
}
