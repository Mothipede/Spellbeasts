package dev.spellbeasts.client.bookwild;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import org.joml.Vector3fc;

/** The runesilver trident in the hand and in the air. art/runesilver/trident.py paints it. */
public final class RunesilverTridentModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("runesilver_trident"), "main");
    public static final Identifier TEXTURE = Spellbeasts.id("textures/entity/runesilver_trident.png");

    /** Of the sizes below. The handle is a little thinner than that of the game's own trident, which is one pixel wide. */
    private static final float SIZE = 0.85F;
    /** How far down the hand is. It stays at the same place of the handle, whatever the size is. */
    private static final float HAND = 20;

    private RunesilverTridentModel() {
    }

    static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RunesilverTridentModel::createLayer);
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, Spellbeasts.id("runesilver_trident"), Unbaked.CODEC);
    }

    /**
     * The tips point up, which is towards negative y. Every bar stands on a point and leans to one side. The numbers are: place in the
     * picture, the point, the degrees it leans, its size in pixels, and how much thicker it is than that in each direction.
     * art/runesilver/trident.py reads this list and paints each bar by its name.
     */
    private static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition trident = mesh.getRoot().addOrReplaceChild("trident", CubeListBuilder.create(),
            PartPose.offset(0, HAND * (1 - SIZE), 0).withScale(SIZE));
        bar(trident, "wood", 0, 0, 0, 25, 0, 1, 23, 1, 0, 0, 0);
        bar(trident, "grip", 4, 0, 0, 17, 0, 1, 6, 1, 0.15, 0, 0.15);
        bar(trident, "pommel", 8, 0, 0, 27, 0, 1, 2, 1, 0.25, 0, 0.25);
        bar(trident, "pommel_ring", 8, 3, 0, 25, 0, 1, 1, 1, 0.4, -0.15, 0.4);
        bar(trident, "collar", 8, 5, 0, 6, 0, 1, 4, 1, 0.25, 0, 0.25);
        bar(trident, "collar_ring", 8, 10, 0, 6.2, 0, 1, 1, 1, 0.4, -0.15, 0.4);
        bar(trident, "heart", 12, 0, 0, 2.5, 0, 3, 3, 2, -0.15, 0, -0.2);
        bar(trident, "stone", 22, 0, -0.35, 1.4, 45, 1, 1, 3, 0.15, 0.15, -0.3);
        bar(trident, "neck", 12, 5, 0, 0, 0, 1, 4, 1, 0.1, 0.1, 0.1);
        bar(trident, "ridge", 16, 5, 0, -3.5, 0, 1, 6, 1, -0.1, 0, 0.05);
        pair(trident, "blade", 20, 5, 1.15, -3.5, -9.5, 2, 7, 1, -0.25, 0, -0.2);
        bar(trident, "blade_point", 24, 21, -0.35, -9.75, 45, 1, 1, 1, 0.05, 0.05, -0.21);
        pair(trident, "barb", 26, 5, 2.6, -2.6, -38, 1, 3, 1, 0, 0, -0.25);
        pair(trident, "arm", 12, 13, 0.9, 1.4, 62, 1, 3, 1, 0.2, 0, 0.1);
        pair(trident, "elbow", 16, 13, 3.2, 0.3, 26, 1, 3, 1, 0.1, 0, 0.02);
        pair(trident, "prong", 20, 13, 4.3, -2, 7, 1, 5, 1, 0, 0, -0.06);
        pair(trident, "tip", 24, 13, 4.85, -6.8, -2, 1, 2, 1, -0.16, 0.1, -0.16);
        pair(trident, "point", 28, 21, 4.43, -8.55, 43, 1, 1, 1, -0.26, -0.26, -0.18);
        return LayerDefinition.create(mesh, 32, 32);
    }

    /** One on each side. */
    private static void pair(PartDefinition trident, String name, int u, int v, double x, double y, double lean, int width, int height, int depth,
                             double wider, double higher, double deeper) {
        bar(trident, "right_" + name, u, v, x, y, lean, width, height, depth, wider, higher, deeper);
        bar(trident, "left_" + name, u, v, -x, y, -lean, width, height, depth, wider, higher, deeper);
    }

    private static void bar(PartDefinition trident, String name, int u, int v, double x, double y, double lean, int width, int height, int depth,
                            double wider, double higher, double deeper) {
        trident.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).mirror(name.startsWith("left"))
                .addBox(-width / 2F, -height, -depth / 2F, width, height, depth, new CubeDeformation((float) wider, (float) higher, (float) deeper)),
            PartPose.offsetAndRotation((float) x, (float) y, 0, 0, 0, (float) Math.toRadians(lean)));
    }

    /** In the hand. */
    private record InHand(TridentModel model) implements NoDataSpecialModelRenderer {
        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
            if (glint) {
                collector.submitModel(model, Unit.INSTANCE, pose, RenderTypes.entitySolidGlint(TEXTURE), light, overlay, outline);
            } else {
                collector.submitModel(model, Unit.INSTANCE, pose, TEXTURE, light, overlay, outline);
            }
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            model.root().getExtentsForGui(new PoseStack(), output);
        }
    }

    private record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {
        private static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public NoDataSpecialModelRenderer bake(SpecialModelRenderer.BakingContext context) {
            return new InHand(new TridentModel(context.entityModelSet().bakeLayer(LAYER)));
        }
    }
}
