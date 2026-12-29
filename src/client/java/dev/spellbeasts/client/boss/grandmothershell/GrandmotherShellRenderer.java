package dev.spellbeasts.client.boss.grandmothershell;

import dev.spellbeasts.boss.grandmothershell.GrandmotherShell;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Grandmother Shell's shape, animations and textures together. */
final class GrandmotherShellRenderer extends BeastRenderer<GrandmotherShell, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            GrandmotherShellAnimations.IDLE,
            new Gait(GrandmotherShellAnimations.WALK, 14, 0.7F),
            null,
            GrandmotherShellAnimations.OPEN,
            GrandmotherShellAnimations.DEATH,
            Map.of("phase", GrandmotherShellAnimations.PHASE, "stamp", GrandmotherShellAnimations.STAMP,
                    "head_sweep", GrandmotherShellAnimations.HEAD_SWEEP, "plough", GrandmotherShellAnimations.PLOUGH,
                    "stones", GrandmotherShellAnimations.STONES, "buck", GrandmotherShellAnimations.BUCK,
                    "kneel", GrandmotherShellAnimations.KNEEL));

    GrandmotherShellRenderer(EntityRendererProvider.Context context) {
        super(context, GrandmotherShellModule.TYPE.id(), GrandmotherShellModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(GrandmotherShellClientModule.LAYER), ANIMATIONS, "neck"), 1.6F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}
