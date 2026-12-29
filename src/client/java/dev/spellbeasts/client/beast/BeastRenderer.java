package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Draws any {@link Fighter}: {@code textures/entity/<id>/<id>.png}, and on top the parts that glow in the dark,
 * {@code <id>_glow.png}, or {@code <id>_glow_0.png} to {@code _3.png} if the glow moves. Only vanilla render types,
 * so shader packs treat it like a vanilla mob. While it sleeps it has {@code <id>_asleep.png} and {@code <id>_asleep_glow.png},
 * if there are such files. An old foe has {@code <id>_scar.png} over its skin.
 */
public abstract class BeastRenderer<T extends Fighter, S extends BeastRenderState> extends MobRenderer<T, S, BeastModel<S>> {
    private static final int GLOW_FRAMES = 4;
    private static final int TICKS_PER_FRAME = 3;

    /** The {@code <id>} of its textures. */
    private final Identifier id;
    /** Whether all its glows come in frames. The first one tells. */
    private final boolean glowMoves;
    private final boolean hasAsleepSkin;
    private final boolean glowsAsleep;
    private final boolean hasScar;

    protected BeastRenderer(EntityRendererProvider.Context context, BeastType<?> type, BeastModel<S> model, float shadow) {
        this(context, type.id(), type.attacks(), model, shadow);
        if (!type.bait().isEmpty() && !model.canEat() || type.sleeps() && !model.canSleep()) {
            throw new IllegalStateException(type.id() + " has no animation for eating or sleeping");
        }
    }

    /** For those that aren't beasts. */
    protected BeastRenderer(EntityRendererProvider.Context context, Identifier id, List<Attack> attacks, BeastModel<S> model,
                            float shadow) {
        super(context, model, shadow);
        this.id = id;
        glowMoves = has(context, "_glow_0");
        hasAsleepSkin = has(context, "_asleep");
        glowsAsleep = has(context, "_asleep_glow");
        hasScar = has(context, "_scar");
        for (Attack attack : attacks) {
            if (!model.hasAnimationFor(attack.name())) {
                throw new IllegalStateException(id + " has no animation for its attack " + attack.name());
            }
        }
        addLayer(new ScarLayer(this));
        addLayer(new GlowLayer(this));
    }

    /** Whether there is a texture with the name of the beast and this ending. */
    private boolean has(EntityRendererProvider.Context context, String ending) {
        return context.getResourceManager().getResource(texture(id.getPath() + ending)).isPresent();
    }

    /** File name of the skin, without folder and ending. Override it for a beast that changes its look. */
    protected String skin(S state) {
        return id.getPath();
    }

    /** File name of the glow, without the frame number; null if nothing glows right now. */
    protected String glow(S state) {
        return id.getPath() + "_glow";
    }

    @Override
    public Identifier getTextureLocation(S state) {
        return texture(state.isAsleep() && hasAsleepSkin ? id.getPath() + "_asleep" : skin(state));
    }

    private Identifier texture(String name) {
        return id.withPath(folder -> "textures/entity/" + folder + "/" + name + ".png");
    }

    @Override
    public void extractRenderState(T fighter, S state, float partialTicks) {
        super.extractRenderState(fighter, state, partialTicks);
        Attack attack = fighter.shownAttack();
        state.attack = attack == null ? null : attack.name();
        state.isOpen = fighter.isOpen();
        if (fighter instanceof BeastEntity beast) {
            state.isWeak = beast.isWeak();
            state.isScarred = hasScar && beast.givenName().isPresent();
            state.eating = beast.eating.getFactor(partialTicks);
            state.sleeping = beast.sleeping.getFactor(partialTicks);
        }
        state.action.copyFrom(fighter.actionAnimation);
    }

    @Override
    protected float getFlipDegrees() {
        // The death animation lies down by itself.
        return 0;
    }

    /** The scar of an old foe, drawn the way vanilla draws the collar of a wolf. */
    private final class ScarLayer extends RenderLayer<S, BeastModel<S>> {
        private ScarLayer(RenderLayerParent<S, BeastModel<S>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (state.isScarred) {
                coloredCutoutModelCopyLayerRender(getParentModel(), texture(id.getPath() + "_scar"), poseStack, collector, light, state, -1, 1);
            }
        }
    }

    /** The glowing parts, drawn the way vanilla draws spider eyes. */
    private final class GlowLayer extends RenderLayer<S, BeastModel<S>> {
        private GlowLayer(RenderLayerParent<S, BeastModel<S>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            String glow = !state.isAsleep() ? glow(state) : glowsAsleep ? id.getPath() + "_asleep_glow" : null;
            // Its light goes out when it dies.
            if (glow != null && !state.isInvisible && state.deathTime == 0) {
                String frame = glowMoves && !state.isAsleep() ? "_" + (int) (state.ageInTicks / TICKS_PER_FRAME) % GLOW_FRAMES : "";
                collector.order(1).submitModel(getParentModel(), state, poseStack, RenderTypes.eyes(texture(glow + frame)),
                        light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
        }
    }
}
