package dev.spellbeasts.client.beast;

import dev.spellbeasts.beast.BackRider;
import dev.spellbeasts.beast.BeastType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Draws one that can hang on somebody's back, exactly there. */
public abstract class BackRiderRenderer<T extends BackRider, S extends BeastRenderState> extends BeastRenderer<T, S> {
    protected BackRiderRenderer(EntityRendererProvider.Context context, BeastType<?> type, BeastModel<S> model, float shadow) {
        super(context, type, model, shadow);
    }

    @Override
    public void extractRenderState(T rider, S state, float partialTicks) {
        super.extractRenderState(rider, state, partialTicks);
        LivingEntity host = rider.host();
        if (host != null) {
            // Between two ticks the host is drawn somewhere else than the rider thinks.
            state.bodyRot = Mth.rotLerp(partialTicks, host.yBodyRotO, host.yBodyRot);
            Vec3 pos = rider.placeOn(host, host.getPosition(partialTicks), state.bodyRot);
            state.x = pos.x;
            state.y = pos.y;
            state.z = pos.z;
        }
    }

    /** What hangs on a host who can't see all of it still reaches into their picture. */
    @Override
    protected boolean affectedByCulling(T rider) {
        return rider.host() == null && super.affectedByCulling(rider);
    }
}
