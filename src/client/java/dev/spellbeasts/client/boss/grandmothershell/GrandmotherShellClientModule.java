package dev.spellbeasts.client.boss.grandmothershell;

import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Grandmother Shell. */
public final class GrandmotherShellClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("grandmother_shell", GrandmotherShellShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(GrandmotherShellAnimations.ALL, new Gait(GrandmotherShellAnimations.WALK, 14, 0.7F));

    public static void register() {
        Shown.entity(GrandmotherShellModule.TYPE.entity(),
                context -> new PlainBeastRenderer<>(context, GrandmotherShellModule.TYPE.id(), GrandmotherShellModule.TYPE.attacks(),
                        new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "neck"), 1.6F));
    }

    private GrandmotherShellClientModule() {
    }
}
