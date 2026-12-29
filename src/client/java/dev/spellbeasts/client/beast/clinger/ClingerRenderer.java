package dev.spellbeasts.client.beast.clinger;

import dev.spellbeasts.beast.clinger.Clinger;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Draws the Clinger, exactly on the back of the one it holds. */
final class ClingerRenderer extends BeastRenderer<Clinger, ClingerRenderer.State> {
    /** Of the squeeze: its animation starts again after so many ticks, and from this one on everything pulls tight. */
    private static final int SQUEEZE_ROUND = 30;
    private static final int TIGHT_FROM = 22;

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
                new Model(context.bakeLayer(ClingerClientModule.LAYER)), 0.45F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Clinger clinger, State state, float partialTicks) {
        super.extractRenderState(clinger, state, partialTicks);
        LivingEntity host = clinger.host();
        state.isTight = "cling".equals(state.attack)
                && state.action.getTimeInMillis(state.ageInTicks) / 50 % SQUEEZE_ROUND >= TIGHT_FROM;
        Minecraft client = Minecraft.getInstance();
        state.onlyArms = host != null && host == client.getCameraEntity() && client.options.getCameraType().isFirstPerson();
        if (host != null) {
            // Between two ticks the host is drawn somewhere else than the Clinger thinks.
            state.bodyRot = Mth.rotLerp(partialTicks, host.yBodyRotO, host.yBodyRot);
            Vec3 pos = Clinger.onBackOf(host, host.getPosition(partialTicks), state.bodyRot);
            state.x = pos.x;
            state.y = pos.y;
            state.z = pos.z;
        }
    }

    /** Its seams shine when it squeezes, a moment before the damage falls. */
    @Override
    protected String glow(State state) {
        return state.isTight ? (state.isSecond ? "clinger_b" : "clinger") + "_tight_glow" : super.glow(state);
    }

    /** Its arms reach into the picture of a host who can't see the rest of it. */
    @Override
    protected boolean affectedByCulling(Clinger clinger) {
        return clinger.host() == null && super.affectedByCulling(clinger);
    }

    static final class State extends BeastRenderState {
        /** For a host in first person, whose eyes are inside the coat and would see nothing but its lining. */
        private boolean onlyArms;
        private boolean isTight;
    }

    /** The usual model, but it can leave out everything except the arms. */
    private static final class Model extends BeastModel<State> {
        private final ModelPart coat;
        /** All that hangs on the coat apart from the arms. */
        private final List<ModelPart> panels;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "hood");
            coat = root.getChild("whole").getChild("coat");
            panels = Stream.of("back", "side_l", "side_r", "flap_l", "flap_r", "hood").map(coat::getChild).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            coat.skipDraw = state.onlyArms;
            panels.forEach(panel -> panel.visible = !state.onlyArms);
        }
    }
}
