package dev.spellbeasts.client.boss.hundredhide;

import dev.spellbeasts.boss.hundredhide.HundredhideModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.anvilback.AnvilbackShape;
import dev.spellbeasts.client.boss.longthunder.LongThunderShape;
import dev.spellbeasts.client.boss.oldcinder.OldCinderShape;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.MeshTransformer;

/** Shows Hundredhide in its three shapes, its quills and its ink. The shapes are those of the beasts it is sewn from. */
public final class HundredhideClientModule {
    static final ModelLayerLocation WOLF = Shown.layer("hundredhide", "wolf", OldCinderShape::createLayer);
    // An Anvilback is much smaller than the two bosses.
    static final ModelLayerLocation TORTOISE = Shown.layer("hundredhide", "tortoise",
            () -> AnvilbackShape.createLayer().apply(MeshTransformer.scaling(1.5F)));
    static final ModelLayerLocation HERON = Shown.layer("hundredhide", "heron", LongThunderShape::createLayer);
    static final ModelLayerLocation QUILL = Shown.layer("hundredhide", "quill", QuillShape::createLayer);

    public static void register() {
        Shown.entity(HundredhideModule.TYPE.entity(), HundredhideRenderer::new);
        Shown.entity(HundredhideModule.QUILL, QuillRenderer::new);
        Shown.entity(HundredhideModule.MARK, InkMarkRenderer::new);
    }

    private HundredhideClientModule() {
    }
}
