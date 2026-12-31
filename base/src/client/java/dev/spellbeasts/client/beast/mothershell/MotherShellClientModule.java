package dev.spellbeasts.client.beast.mothershell;

import dev.spellbeasts.beast.mothershell.MotherShellModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Grandmother Shell. */
public final class MotherShellClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("mother_shell", MotherShellShape::createLayer);

    public static void register() {
        Shown.entity(MotherShellModule.TYPE.entity(), MotherShellRenderer::new);
    }

    private MotherShellClientModule() {
    }
}
