package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;

/** A hind. She is never open, and kneels instead of attacking. */
final class MendingHindModel extends BeastModel<MendingStagRenderState> {
    static final String KNEEL = "kneel";

    private final KeyframeAnimation graze;

    MendingHindModel(ModelPart root) {
        super(root, new BeastAnimations(
                MendingHindAnimations.IDLE,
                new BeastAnimations.Gait(MendingHindAnimations.WALK, 12, 0.62F),
                new BeastAnimations.Gait(MendingHindAnimations.RUN, 17, 0.3F),
                MendingHindAnimations.IDLE,
                MendingHindAnimations.DEATH,
                Map.of(KNEEL, MendingHindAnimations.KNEEL)), "neck");
        graze = MendingHindAnimations.GRAZE.bake(root);
    }

    @Override
    public void setupAnim(MendingStagRenderState state) {
        super.setupAnim(state);
        if (state.grazing > 0 && state.attack == null && state.deathTime == 0) {
            graze.apply((long) (state.ageInTicks * 50), state.grazing);
        }
    }
}
