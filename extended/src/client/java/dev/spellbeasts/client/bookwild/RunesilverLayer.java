package dev.spellbeasts.client.bookwild;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.client.Shown;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The horns, mask, shoulders and spikes of runesilver armor, on everybody who wears it. The game itself still draws the flat shell
 * below, so trims and the glint of enchantments work as on any armor. Babies only wear the shell.
 */
final class RunesilverLayer<S extends HumanoidRenderState> extends RenderLayer<S, HumanoidModel<S>> {
    private static final ModelLayerLocation SHAPE = Shown.layer("runesilver_armor", RunesilverArmorShape::createLayer);
    /** Not the armor's own way of drawing: that pulls everything a little towards the camera, and would hide the glow. */
    private static final RenderType METAL = RenderTypes.entityCutout(Spellbeasts.id("textures/entity/runesilver_armor/runesilver_armor.png"));
    private static final RenderType RUNES = RenderTypes.eyes(Spellbeasts.id("textures/entity/runesilver_armor/runesilver_armor_glow.png"));

    private final ModelPart shape;

    private RunesilverLayer(RenderLayerParent<S, HumanoidModel<S>> wearer, ModelPart shape) {
        super(wearer);
        this.shape = shape;
        // Where each part belongs is up to the wearer's own body.
        for (String name : new String[] {"head", "body", "arm_l", "arm_r", "thigh_l", "thigh_r", "foot_l", "foot_r"}) {
            shape.getChild(name).setPos(0, 0, 0);
        }
    }

    static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer.getModel() instanceof HumanoidModel<?>) {
                helper.register(of(renderer, context.bakeLayer(SHAPE)));
            }
        });
    }

    /** Only called for renderers with the model of a person, whose state is always that of a person too. */
    @SuppressWarnings("unchecked")
    private static RunesilverLayer<HumanoidRenderState> of(LivingEntityRenderer<?, ?, ?> renderer, ModelPart shape) {
        return new RunesilverLayer<>((RenderLayerParent<HumanoidRenderState, HumanoidModel<HumanoidRenderState>>) (RenderLayerParent<?, ?>) renderer, shape);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, S state, float yRot, float xRot) {
        if (state.isBaby) {
            return;
        }
        HumanoidModel<S> wearer = getParentModel();
        piece(pose, nodes, light, state, state.headEquipment, BookwildItems.RUNESILVER_HELMET, wearer.head, "head");
        piece(pose, nodes, light, state, state.chestEquipment, BookwildItems.RUNESILVER_CHESTPLATE, wearer.body, "body");
        piece(pose, nodes, light, state, state.chestEquipment, BookwildItems.RUNESILVER_CHESTPLATE, wearer.leftArm, "arm_l");
        piece(pose, nodes, light, state, state.chestEquipment, BookwildItems.RUNESILVER_CHESTPLATE, wearer.rightArm, "arm_r");
        piece(pose, nodes, light, state, state.legsEquipment, BookwildItems.RUNESILVER_LEGGINGS, wearer.leftLeg, "thigh_l");
        piece(pose, nodes, light, state, state.legsEquipment, BookwildItems.RUNESILVER_LEGGINGS, wearer.rightLeg, "thigh_r");
        piece(pose, nodes, light, state, state.feetEquipment, BookwildItems.RUNESILVER_BOOTS, wearer.leftLeg, "foot_l");
        piece(pose, nodes, light, state, state.feetEquipment, BookwildItems.RUNESILVER_BOOTS, wearer.rightLeg, "foot_r");
    }

    private void piece(PoseStack pose, SubmitNodeCollector nodes, int light, S state, ItemStack worn, Item item, ModelPart limb, String name) {
        if (!worn.is(item)) {
            return;
        }
        ModelPart part = shape.getChild(name);
        pose.pushPose();
        limb.translateAndRotate(pose);
        nodes.submitModelPart(part, pose, METAL, light, OverlayTexture.NO_OVERLAY, null, -1, state.outlineColor);
        nodes.order(1).submitModelPart(part, pose, RUNES, light, OverlayTexture.NO_OVERLAY, null, -1, 0);
        pose.popPose();
    }
}
