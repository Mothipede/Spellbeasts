package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;

/** The one model of the stag and its hinds. A hind has no antlers and no mane, and the stag's leaves fall as it is hurt. */
final class MendingStagModel extends BeastModel<MendingStagRenderState> {
    private final KeyframeAnimation graze;
    private final ModelPart antlers;
    private final ModelPart mane;
    /** Left and right, from the row that falls last to the one that falls first. */
    private final List<List<ModelPart>> leaves;

    /** @param actions the animations of its attacks, or for a hind the one of kneeling */
    MendingStagModel(ModelPart root, Map<String, AnimationDefinition> actions) {
        super(root, new BeastAnimations(
                MendingStagAnimations.IDLE,
                new BeastAnimations.Gait(MendingStagAnimations.WALK, 12, 0.62F),
                new BeastAnimations.Gait(MendingStagAnimations.RUN, 17, 0.3F),
                MendingStagAnimations.OPEN,
                MendingStagAnimations.DEATH,
                actions,
                MendingStagAnimations.GRAZE, MendingStagAnimations.SLEEP), "neck");
        graze = MendingStagAnimations.GRAZE.bake(root);
        Function<String, ModelPart> parts = root.createPartLookup();
        antlers = parts.apply("antlers");
        mane = parts.apply("mane");
        leaves = List.of(
                List.of(parts.apply("leaf_top_l"), parts.apply("leaf_top_r")),
                List.of(parts.apply("leaf_mid_l"), parts.apply("leaf_mid_r")),
                List.of(parts.apply("leaf_low_l"), parts.apply("leaf_low_r")));
    }

    @Override
    public void setupAnim(MendingStagRenderState state) {
        super.setupAnim(state);
        antlers.visible = !state.isHind;
        mane.visible = !state.isHind;
        for (int row = 0; row < leaves.size(); row++) {
            boolean isLeft = row < state.leaves;
            leaves.get(row).forEach(part -> part.visible = isLeft);
        }
        if (state.grazing > 0 && state.attack == null && !state.isOpen && state.deathTime == 0) {
            graze.apply((long) (state.ageInTicks * 50), state.grazing);
        }
    }
}