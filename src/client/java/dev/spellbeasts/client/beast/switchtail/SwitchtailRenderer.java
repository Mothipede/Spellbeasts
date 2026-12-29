package dev.spellbeasts.client.beast.switchtail;

import dev.spellbeasts.beast.switchtail.Switchtail;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** Draws the Switchtail. The rings of its tail light up as it comes closer to a trade, and the barbs of a rare one stand out when it uses them. */
final class SwitchtailRenderer extends BeastRenderer<Switchtail, SwitchtailRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            SwitchtailAnimations.IDLE,
            new Gait(SwitchtailAnimations.WALK, 9, 0.56F),
            // With these numbers it takes its 12 ticks at full speed.
            new Gait(SwitchtailAnimations.RUN, 25, 0.5F),
            SwitchtailAnimations.OPEN,
            SwitchtailAnimations.DEATH,
            Map.of("snare", SwitchtailAnimations.SNARE, "swap", SwitchtailAnimations.SWAP, "scratch", SwitchtailAnimations.SCRATCH,
                    "cage", SwitchtailAnimations.CAGE, "lash", SwitchtailAnimations.LASH, "juggle", SwitchtailAnimations.JUGGLE));

    SwitchtailRenderer(EntityRendererProvider.Context context) {
        super(context, SwitchtailModule.TYPE,
                new Model(context.bakeLayer(SwitchtailClientModule.LAYER)), 0.4F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Switchtail beast, State state, float partialTicks) {
        super.extractRenderState(beast, state, partialTicks);
        state.charge = beast.charge();
        state.ticks = state.attack == null ? 0 : beast.actionAnimation.getTimeInMillis(state.ageInTicks) / 50F;
    }

    /** Not named {@code _rare_glow}, because then the shared renderer would always use that one, whatever its charge is. */
    @Override
    protected String glow(State state) {
        return "switchtail" + (state.isRare ? "_wild" : "") + (state.isSecond ? "_b" : "") + (state.charge > 0 ? "_lit" + state.charge : "") + "_glow";
    }

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        private int charge;
        /** Since its attack began. */
        private float ticks;
    }

    /** The usual movements. The crest of a rare one rises before each attack, and its barbs before those with the tail. */
    private static final class Model extends BeastModel<State> {
        private static final Set<String> WITH_BARBS = Set.of("lash", "cage");
        /** How much of a crest or barb is seen while it lies flat, and in how many ticks it stands up. */
        private static final float FLAT = 0.4F;
        private static final float RISES_IN = 7;

        private final ModelPart crest;
        private final List<ModelPart> barbs;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            crest = root.createPartLookup().apply("rare_1");
            barbs = Stream.of("rare_2", "rare_3", "rare_4").map(root.createPartLookup()).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            float raised = state.attack == null ? 0 : Math.min(1, state.ticks / RISES_IN);
            crest.yScale = Mth.lerp(raised, FLAT, 1);
            float out = state.attack != null && WITH_BARBS.contains(state.attack) ? raised : 0;
            barbs.forEach(barb -> barb.yScale = Mth.lerp(out, FLAT, 1.3F));
        }
    }
}
