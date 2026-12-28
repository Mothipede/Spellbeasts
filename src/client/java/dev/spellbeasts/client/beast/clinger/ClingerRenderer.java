package dev.spellbeasts.client.beast.clinger;

import dev.spellbeasts.beast.clinger.Clinger;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Draws the Clinger, exactly on the back of the one it holds. */
final class ClingerRenderer extends BeastRenderer<Clinger, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            ClingerAnimations.IDLE,
            new Gait(ClingerAnimations.WALK, 16, 0.5F),
            null,
            ClingerAnimations.OPEN,
            ClingerAnimations.DEATH,
            Map.of("drop", ClingerAnimations.DROP, "leap", ClingerAnimations.LEAP,
                    "arm_lash", ClingerAnimations.ARM_LASH, "cling", ClingerAnimations.CLING));

    ClingerRenderer(EntityRendererProvider.Context context) {
        super(context, ClingerModule.TYPE,
                new BeastModel<>(context.bakeLayer(ClingerClientModule.LAYER), ANIMATIONS, "hood"), 0.45F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    @Override
    public void extractRenderState(Clinger clinger, BeastRenderState state, float partialTicks) {
        super.extractRenderState(clinger, state, partialTicks);
        LivingEntity host = clinger.host();
        if (host != null) {
            // Between two ticks the host is drawn somewhere else than the Clinger thinks.
            state.bodyRot = Mth.rotLerp(partialTicks, host.yBodyRotO, host.yBodyRot);
            Vec3 pos = Clinger.onBackOf(host, host.getPosition(partialTicks), state.bodyRot);
            state.x = pos.x;
            state.y = pos.y;
            state.z = pos.z;
        }
    }

    /** Its arms reach into the picture of a host who can't see the rest of it. */
    @Override
    protected boolean affectedByCulling(Clinger clinger) {
        return clinger.host() == null && super.affectedByCulling(clinger);
    }
}
