package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.client.beast.BeastRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What the stag and its hinds show on top of what every beast shows. */
final class MendingStagRenderState extends BeastRenderState {
    boolean isHind;
    /** How many rows of leaves are left on the antlers, 0 to 3. */
    int leaves;
    /** How far the head is down in the grass, 0 to 1. */
    float grazing;
    /** From the hind's feet to the middle of the stag she is healing, or null. */
    @Nullable Vec3 toHealed;
}