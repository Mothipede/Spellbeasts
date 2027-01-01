package dev.spellbeasts.client.runesilver;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The red edges and shoulder plates of worn runesilver stand out half a pixel, so it has a shape of its own. Works like the second layer
 * of a player's skin: boxes a little larger than the armor of the game, with only the raised parts painted on them.
 */
public final class RaisedEdges extends RenderLayer<HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
    private static final Identifier ARMOR = Spellbeasts.id("runesilver");
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/equipment/humanoid/runesilver_raised.png");

    private final ModelPart head = box(0, 0, false, -4, -8, -4, 8, 8, 8, 1.45F);
    private final ModelPart body = box(16, 16, false, -4, 0, -2, 8, 12, 4, 1.35F);
    private final ModelPart rightArm = box(40, 16, false, -3, -2, -2, 4, 12, 4, 1.45F);
    private final ModelPart leftArm = box(40, 16, true, -1, -2, -2, 4, 12, 4, 1.45F);

    private RaisedEdges(RenderLayerParent<HumanoidRenderState, HumanoidModel<HumanoidRenderState>> wearer) {
        super(wearer);
    }

    /** For everyone who can wear armor: players, mobs and armor stands. */
    public static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer.getModel() instanceof HumanoidModel<?>) {
                helper.register(new RaisedEdges(humanoid(renderer)));
            }
        });
    }

    /** The model is a humanoid, so the rest of its renderer fits too. */
    @SuppressWarnings("unchecked")
    private static RenderLayerParent<HumanoidRenderState, HumanoidModel<HumanoidRenderState>> humanoid(LivingEntityRenderer<?, ?, ?> renderer) {
        return (RenderLayerParent<HumanoidRenderState, HumanoidModel<HumanoidRenderState>>) (RenderLayerParent<?, ?>) renderer;
    }

    private static ModelPart box(int u, int v, boolean mirrored, float x, float y, float z, float width, float height, float depth, float grow) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("box", CubeListBuilder.create().texOffs(u, v).mirror(mirrored)
                .addBox(x, y, z, width, height, depth, new CubeDeformation(grow)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, HumanoidRenderState state, float yRot, float xRot) {
        // The armor of babies has other proportions.
        if (state.isBaby) {
            return;
        }
        HumanoidModel<HumanoidRenderState> wearer = getParentModel();
        if (isWorn(state.headEquipment, EquipmentSlot.HEAD)) {
            draw(head, wearer.head, state.headEquipment, pose, nodes, light, state.outlineColor);
        }
        if (isWorn(state.chestEquipment, EquipmentSlot.CHEST)) {
            draw(body, wearer.body, state.chestEquipment, pose, nodes, light, state.outlineColor);
            draw(rightArm, wearer.rightArm, state.chestEquipment, pose, nodes, light, state.outlineColor);
            draw(leftArm, wearer.leftArm, state.chestEquipment, pose, nodes, light, state.outlineColor);
        }
    }

    private static boolean isWorn(ItemStack stack, EquipmentSlot slot) {
        return HumanoidArmorLayer.shouldRender(stack, slot)
                && stack.get(DataComponents.EQUIPPABLE).assetId().orElseThrow().identifier().equals(ARMOR);
    }

    private static void draw(ModelPart raised, ModelPart limb, ItemStack worn, PoseStack pose, SubmitNodeCollector nodes, int light, int outline) {
        pose.pushPose();
        limb.translateAndRotate(pose);
        nodes.submitModelPart(raised, pose, worn.hasFoil() ? RenderTypes.armorCutoutNoCullGlint(TEXTURE) : RenderTypes.armorCutoutNoCull(TEXTURE),
                light, OverlayTexture.NO_OVERLAY, null, -1, outline);
        pose.popPose();
    }
}
