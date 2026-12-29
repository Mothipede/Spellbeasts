package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;

/** The stag. The velvet hangs from its antlers in rags, which fall as it is hurt. */
final class MendingStagModel extends BeastModel<MendingStagRenderState> {
    private final KeyframeAnimation graze;
    /** Left and right, from the row that falls last to the one that falls first. */
    private final List<List<ModelPart>> velvet;

    MendingStagModel(ModelPart root) {
        super(root, new BeastAnimations(
                MendingStagAnimations.IDLE,
                new BeastAnimations.Gait(MendingStagAnimations.WALK, 12, 0.62F),
                new BeastAnimations.Gait(MendingStagAnimations.RUN, 17, 0.3F),
                MendingStagAnimations.OPEN,
                MendingStagAnimations.DEATH,
                Map.of("antler_toss", MendingStagAnimations.ANTLER_TOSS,
                        "vault_kick", MendingStagAnimations.VAULT_KICK,
                        "tilt", MendingStagAnimations.TILT,
                        "roar", MendingStagAnimations.ROAR,
                        "whirl", MendingStagAnimations.WHIRL),
                MendingStagAnimations.GRAZE, MendingStagAnimations.SLEEP), "neck");
        graze = MendingStagAnimations.GRAZE.bake(root);
        Function<String, ModelPart> parts = root.createPartLookup();
        velvet = List.of(
                List.of(parts.apply("velvet_top_l"), parts.apply("velvet_top_r")),
                List.of(parts.apply("velvet_mid_l"), parts.apply("velvet_mid_r")),
                List.of(parts.apply("velvet_low_l"), parts.apply("velvet_low_r")));
    }

    @Override
    public void setupAnim(MendingStagRenderState state) {
        super.setupAnim(state);
        for (int row = 0; row < velvet.size(); row++) {
            boolean isLeft = row < state.velvet;
            velvet.get(row).forEach(part -> part.visible = isLeft);
        }
        if (state.grazing > 0 && state.attack == null && !state.isOpen && state.deathTime == 0) {
            graze.apply((long) (state.ageInTicks * 50), state.grazing);
        }
    }
}
