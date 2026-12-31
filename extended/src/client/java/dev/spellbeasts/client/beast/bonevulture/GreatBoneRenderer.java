package dev.spellbeasts.client.beast.bonevulture;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.bonevulture.GreatBone;
import dev.spellbeasts.client.ThingRenderer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

/** Draws the bone that a Bone Vulture lets fall: it turns over in the air, and lies still on the ground. */
final class GreatBoneRenderer extends ThingRenderer<GreatBone, GreatBoneRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/great_bone/great_bone.png");

    GreatBoneRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(BoneVultureClientModule.BONE_LAYER), root -> {
            KeyframeAnimation fall = GreatBoneAnimations.FLY.bake(root);
            return state -> {
                if (state.isFalling) {
                    fall.apply(age(state), 1);
                }
            };
        }));
        shadowRadius = 0.4F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GreatBone bone, State state, float partialTicks) {
        super.extractRenderState(bone, state, partialTicks);
        state.yRot = bone.getYRot(partialTicks);
        state.isFalling = !bone.onGround();
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
    }

    @Override
    protected Identifier skin(State state) {
        return TEXTURE;
    }

    /** What the renderer needs to know about it in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isFalling;
    }
}
