package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Draws a beast: {@code textures/entity/<id>/<id>.png}, and on top the parts that glow in the dark,
 * {@code <id>_glow.png}, or {@code <id>_glow_0.png} to {@code _3.png} if the glow moves. Only vanilla render types,
 * so shader packs treat it like a vanilla mob.
 */
public abstract class BeastRenderer<T extends BeastEntity, S extends BeastRenderState> extends MobRenderer<T, S, BeastModel<S>> {
    private static final int GLOW_FRAMES = 4;
    private static final int TICKS_PER_FRAME = 3;

    private final BeastType<T> type;
    /** Whether all glows of this beast come in frames. The first one tells. */
    private final boolean glowMoves;

    protected BeastRenderer(EntityRendererProvider.Context context, BeastType<T> type, BeastModel<S> model, float shadow) {
        super(context, model, shadow);
        this.type = type;
        glowMoves = context.getResourceManager().getResource(texture(type.id().getPath() + "_glow_0")).isPresent();
        for (Attack attack : type.attacks()) {
            if (!model.hasAnimationFor(attack.name())) {
                throw new IllegalStateException(type.id() + " has no animation for its attack " + attack.name());
            }
        }
        addLayer(new GlowLayer(this));
    }

    /** File name of the skin, without folder and ending. Override it for a beast that changes its look. */
    protected String skin(S state) {
        return type.id().getPath();
    }

    /** File name of the glow, without the frame number; null if nothing glows right now. */
    protected String glow(S state) {
        return type.id().getPath() + "_glow";
    }

    @Override
    public Identifier getTextureLocation(S state) {
        return texture(skin(state));
    }

    private Identifier texture(String name) {
        return type.id().withPath(id -> "textures/entity/" + id + "/" + name + ".png");
    }

    @Override
    public void extractRenderState(T beast, S state, float partialTicks) {
        super.extractRenderState(beast, state, partialTicks);
        Attack attack = beast.shownAttack();
        state.attack = attack == null ? null : attack.name();
        state.isOpen = beast.isOpen();
        state.isWeak = beast.isWeak();
        state.action.copyFrom(beast.actionAnimation);
    }

    @Override
    protected float getFlipDegrees() {
        // The death animation lies down by itself.
        return 0;
    }

    /** The glowing parts, drawn the way vanilla draws spider eyes. */
    private final class GlowLayer extends RenderLayer<S, BeastModel<S>> {
        private GlowLayer(RenderLayerParent<S, BeastModel<S>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            String glow = glow(state);
            // Its light goes out when it dies.
            if (glow != null && !state.isInvisible && state.deathTime == 0) {
                String frame = glowMoves ? "_" + (int) (state.ageInTicks / TICKS_PER_FRAME) % GLOW_FRAMES : "";
                collector.order(1).submitModel(getParentModel(), state, poseStack, RenderTypes.eyes(texture(glow + frame)),
                        light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
        }
    }
}
