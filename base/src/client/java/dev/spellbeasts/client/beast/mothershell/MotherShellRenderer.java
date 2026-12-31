package dev.spellbeasts.client.beast.mothershell;

import dev.spellbeasts.beast.mothershell.MotherShell;
import dev.spellbeasts.beast.mothershell.MotherShellModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Grandmother Shell's shape, animations and textures together. */
final class MotherShellRenderer extends PlainBeastRenderer<MotherShell> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(MotherShellAnimations.ALL, new Gait(MotherShellAnimations.WALK, 14, 0.7F));

    MotherShellRenderer(EntityRendererProvider.Context context) {
        super(context, MotherShellModule.TYPE, new BeastModel<>(context.bakeLayer(MotherShellClientModule.LAYER), ANIMATIONS, "neck"), 1.6F);
    }
}
