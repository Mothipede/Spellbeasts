package dev.spellbeasts.client.bookwild;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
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

/** The runesilver trident in the hand and in the air. art/runesilver/weapons.py paints it. */
public final class RunesilverTridentModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("runesilver_trident"), "main");
    public static final Identifier TEXTURE = Spellbeasts.id("textures/entity/runesilver_trident.png");
    /** How far the outer prongs lean out. */
    private static final float LEAN = 0.3F;

    private RunesilverTridentModel() {
    }

    static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RunesilverTridentModel::createLayer);
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, Spellbeasts.id("runesilver_trident"), Unbaked.CODEC);
    }

    /** As long as the trident of the game, and the tips point up, which is towards negative y. */
    private static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition pole = mesh.getRoot().addOrReplaceChild("pole", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, 2, -0.5F, 1, 25, 1), PartPose.ZERO);
        pole.addOrReplaceChild("base", CubeListBuilder.create().texOffs(4, 0).addBox(-2.5F, 0, -0.5F, 5, 2, 1), PartPose.ZERO);
        pole.addOrReplaceChild("stone", CubeListBuilder.create().texOffs(14, 8).addBox(-1, 0, -1, 2, 2, 2), PartPose.ZERO);
        pole.addOrReplaceChild("middle", CubeListBuilder.create().texOffs(9, 4).addBox(-0.5F, -6, -0.5F, 1, 6, 1)
                .texOffs(14, 4).addBox(-1.5F, -4, -0.5F, 3, 1, 1), PartPose.ZERO);
        CubeListBuilder prong = CubeListBuilder.create().texOffs(4, 4).addBox(-0.5F, -5, -0.5F, 1, 5, 1);
        pole.addOrReplaceChild("left", prong, PartPose.offsetAndRotation(-2, 1, 0, 0, 0, -LEAN));
        pole.addOrReplaceChild("right", prong, PartPose.offsetAndRotation(2, 1, 0, 0, 0, LEAN));
        return LayerDefinition.create(mesh, 32, 32);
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
