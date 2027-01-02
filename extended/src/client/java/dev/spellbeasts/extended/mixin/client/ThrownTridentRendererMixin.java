package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.client.bookwild.RunesilverTridentModel;
import dev.spellbeasts.runesilver.RunesilverTridentItem;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownTridentRenderer;
import net.minecraft.client.renderer.entity.state.ThrownTridentRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A thrown runesilver trident looks like the one in the hand. */
@Mixin(ThrownTridentRenderer.class)
abstract class ThrownTridentRendererMixin {
    @Unique
    private static final RenderStateDataKey<Boolean> RUNESILVER = RenderStateDataKey.create(() -> "runesilver trident");
    @Unique
    private TridentModel spellbeasts$runesilver;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void spellbeasts$bake(EntityRendererProvider.Context context, CallbackInfo info) {
        spellbeasts$runesilver = new TridentModel(context.bakeLayer(RunesilverTridentModel.LAYER));
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/projectile/arrow/ThrownTrident;Lnet/minecraft/client/renderer/entity/state/ThrownTridentRenderState;F)V", at = @At("TAIL"))
    private void spellbeasts$lookAtItem(ThrownTrident trident, ThrownTridentRenderState state, float partialTicks, CallbackInfo info) {
        state.setData(RUNESILVER, RunesilverTridentItem.isRunesilver(trident));
    }

    @ModifyExpressionValue(method = SUBMIT, at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lnet/minecraft/client/renderer/entity/ThrownTridentRenderer;model:Lnet/minecraft/client/model/object/projectile/TridentModel;"))
    private TridentModel spellbeasts$model(TridentModel model, @Local(argsOnly = true) ThrownTridentRenderState state) {
        return state.getDataOrDefault(RUNESILVER, false) ? spellbeasts$runesilver : model;
    }

    @ModifyExpressionValue(method = SUBMIT, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Lnet/minecraft/client/renderer/entity/ThrownTridentRenderer;TRIDENT_LOCATION:Lnet/minecraft/resources/Identifier;"))
    private Identifier spellbeasts$texture(Identifier texture, @Local(argsOnly = true) ThrownTridentRenderState state) {
        return state.getDataOrDefault(RUNESILVER, false) ? RunesilverTridentModel.TEXTURE : texture;
    }

    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/ThrownTridentRenderState;"
        + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";
}
