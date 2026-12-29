package dev.spellbeasts.client.binder;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;

/** One body for all three Binders, which hides the gear of the other two. */
final class BinderModel extends BeastModel<BinderRenderState> {
    /** Every piece of gear. The part before the first underscore says whose it is. */
    private static final List<String> GEAR = List.of(
            "catcher_hood", "catcher_chain", "catcher_book", "catcher_books",
            "guard_hat", "guard_plate_l", "guard_plate_r", "guard_shield", "guard_mace", "guard_cuirass",
            "scribe_cap", "scribe_ink", "scribe_quill", "scribe_desk", "scribe_scrolls");

    private final KeyframeAnimation shieldDown;
    /** The roll of paper that the Scribe burns. */
    private final ModelPart torch;

    /** @param kind {@code catcher}, {@code guard} or {@code scribe} */
    BinderModel(ModelPart root, String kind, BeastAnimations animations) {
        super(root, animations, "head");
        Function<String, ModelPart> parts = root.createPartLookup();
        for (String gear : GEAR) {
            parts.apply(gear).visible = gear.startsWith(kind);
        }
        torch = parts.apply("scribe_torch");
        shieldDown = BinderAnimations.SHIELD_DOWN.bake(root);
    }

    @Override
    public void setupAnim(BinderRenderState state) {
        super.setupAnim(state);
        torch.visible = "burn".equals(state.attack) && state.deathTime == 0;
        if (state.attack == null && !state.isOpen && state.deathTime == 0) {
            shieldDown.apply(state.jammed, state.ageInTicks);
        }
    }
}
