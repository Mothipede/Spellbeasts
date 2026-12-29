package dev.spellbeasts.client.beast.icebear;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelPart;

/** Leaves out all the ice while its coat is gone, also what only a rare one has. */
final class IceBearModel extends BeastModel<IceBearRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            IceBearAnimations.IDLE,
            new Gait(IceBearAnimations.WALK, 20, 0.6F),
            new Gait(IceBearAnimations.RUN, 22, 0.4F),
            IceBearAnimations.OPEN,
            IceBearAnimations.DEATH,
            Map.of("paw", IceBearAnimations.PAW, "other_paw", IceBearAnimations.OTHER_PAW, "slide", IceBearAnimations.SLIDE,
                    "breath", IceBearAnimations.BREATH, "rebound", IceBearAnimations.REBOUND, "slam", IceBearAnimations.SLAM,
                    "shake", IceBearAnimations.SHAKE));

    private final List<ModelPart> plates;
    private final List<ModelPart> rareIce;

    IceBearModel(ModelPart root) {
        super(root, ANIMATIONS, "neck");
        plates = find(root, "plate_back_1", "plate_back_2", "plate_back_3", "plate_side_l", "plate_side_r", "plate_hip_l", "plate_hip_r",
                "plate_brow", "spike_1", "spike_2", "spike_3", "spike_4");
        rareIce = find(root, "rare_1", "rare_2", "rare_3", "rare_4", "rare_5", "rare_6", "rare_7", "rare_8", "rare_9");
    }

    private static List<ModelPart> find(ModelPart root, String... names) {
        return Stream.of(names).map(root.createPartLookup()).toList();
    }

    @Override
    public void setupAnim(IceBearRenderState state) {
        super.setupAnim(state);
        plates.forEach(part -> part.visible = !state.isBare);
        rareIce.forEach(part -> part.visible = state.isRare && !state.isBare);
    }
}
