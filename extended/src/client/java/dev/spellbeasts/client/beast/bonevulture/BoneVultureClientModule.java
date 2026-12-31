package dev.spellbeasts.client.beast.bonevulture;

import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Bone Vulture and the bone it lets fall. */
public final class BoneVultureClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("bone_vulture", BoneVultureShape::createLayer);
    static final ModelLayerLocation BONE_LAYER = Shown.layer("great_bone", GreatBoneShape::createLayer);

    public static void register() {
        Shown.entity(BoneVultureModule.TYPE.entity(), BoneVultureRenderer::new);
        Shown.entity(BoneVultureModule.BONE, GreatBoneRenderer::new);
    }

    private BoneVultureClientModule() {
    }
}
