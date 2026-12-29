package dev.spellbeasts.client.binder;

import dev.spellbeasts.client.beast.BeastRenderState;
import net.minecraft.world.entity.AnimationState;

/** What the renderer needs to know about a Binder in one frame. */
final class BinderRenderState extends BeastRenderState {
    /** How long a Guard's shield has been hanging down. */
    final AnimationState jammed = new AnimationState();
}
