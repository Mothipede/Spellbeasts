package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.SpellBoss;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Draws any {@link Fighter}: {@code textures/entity/<id>/<id>.png}, and on top the parts that glow in the dark,
 * {@code <id>_glow.png}, or {@code <id>_glow_0.png} to {@code _3.png} if the glow moves. Only vanilla render types,
 * so shader packs treat it like a vanilla mob. While it sleeps it has {@code <id>_asleep.png} and {@code <id>_asleep_glow.png},
 * if there are such files, and a rare one {@code <id>_rare.png} and {@code <id>_rare_glow.png} in the same way.
 */
public abstract class BeastRenderer<T extends Fighter, S extends BeastRenderState> extends MobRenderer<T, S, BeastModel<S>> {
    private static final int GLOW_FRAMES = 4;
    private static final int TICKS_PER_FRAME = 3;
    /**
     * Wings, noses and tails stand out of the box in which it can be hit, those of the largest by about 2 blocks. The game only
     * looks at the box, so without this all of it would vanish while a wing is still on the screen.
     */
    public static final float BEYOND_ITS_BOX = 2;

    /** The {@code <id>} of its textures. */
    private final Identifier id;
    /** Whether all its glows come in frames. The first one tells. */
    private final boolean glowMoves;
    private final boolean hasAsleepSkin;
    private final boolean glowsAsleep;
    private final boolean hasRareSkin;
    private final boolean hasRareGlow;
    /** The second skin: {@code <id>_b.png} and {@code <id>_rare_b.png}, each with a glow of its own if it has one. */
    private final boolean hasSecondSkin;
    private final boolean hasSecondGlow;
    private final boolean hasSecondRareSkin;
    private final boolean hasSecondRareGlow;
    private final boolean hasAura;
    private final EntityRendererProvider.Context context;
    /** Which glows of {@link #flare} there are, by file name. */
    private final Map<String, Boolean> flares = new HashMap<>();

    protected BeastRenderer(EntityRendererProvider.Context context, BeastType<?> type, BeastModel<S> model, float shadow) {
        this(context, type.id(), type.attacks(), model, shadow);
    }

    /** For those that aren't beasts. */
    protected BeastRenderer(EntityRendererProvider.Context context, Identifier id, List<Attack> attacks, BeastModel<S> model,
                            float shadow) {
        super(context, model, shadow);
        this.id = id;
        this.context = context;
        glowMoves = has(context, "_glow_0");
        hasAsleepSkin = has(context, "_asleep");
        glowsAsleep = has(context, "_asleep_glow");
        hasRareSkin = has(context, "_rare");
        hasRareGlow = has(context, glowMoves ? "_rare_glow_0" : "_rare_glow");
        hasAura = context.getResourceManager().getResource(id.withPath(name -> "textures/entity/aura/" + name + ".png")).isPresent();
        hasSecondSkin = has(context, "_b");
        hasSecondGlow = has(context, glowMoves ? "_b_glow_0" : "_b_glow");
        hasSecondRareSkin = has(context, "_rare_b");
        hasSecondRareGlow = has(context, glowMoves ? "_rare_b_glow_0" : "_rare_b_glow");
        for (Attack attack : attacks) {
            if (!model.hasAnimationFor(attack.name())) {
                throw new IllegalStateException(id + " has no animation for its attack " + attack.name());
            }
        }
        addLayer(new GlowLayer(this));
    }

    /** How much this one is flying now, 0 to 1. For those that walk and fly. */
    protected float flight(T fighter, float partialTicks) {
        return 0;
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

    /**
     * What to add to the file name of the glow while part of it flares up, for example {@code _hot}, or nothing. It is added for
     * every skin, so each glow of this beast needs such a file as well: {@code <id>_rare_b_glow_hot.png}.
     */
    protected String glowEnding(S state) {
        return "";
    }

    /**
     * What lights up right now because it is being used, or null. {@code "calling"} stands for {@code <id>_calling_glow.png}
     * instead of {@code <id>_glow.png}, and in the same way for {@code <id>_b}, {@code <id>_rare} and {@code <id>_rare_b}.
     * A look without such a file keeps its usual glow.
     */
    protected @Nullable String flare(S state) {
        return null;
    }

    /**
     * The glow of the look that it shows, flared up if there is a picture of that. Override it for a beast whose light changes in
     * all of its skins in a way of its own.
     */
    protected @Nullable String shownGlow(S state) {
        if (state.isAsleep()) {
            return glowsAsleep ? look(state) + "_asleep_glow" : null;
        }
        String glow = glow(state);
        if (glow == null) {
            return null;
        }
        String look = null;
        if (state.isRare && hasRareGlow) {
            look = id.getPath() + (state.isSecond && hasSecondRareGlow ? "_rare_b" : "_rare");
        } else if (glow.equals(id.getPath() + "_glow")) {
            look = id.getPath() + (state.isSecond && hasSecondGlow ? "_b" : "");
        }
        if (look == null) {
            return glow;
        }
        String flare = flare(state);
        String flared = look + "_" + flare + "_glow";
        boolean isThere = flare != null && flares.computeIfAbsent(flared, name -> context.getResourceManager()
                .getResource(texture(name + (glowMoves ? "_0" : ""))).isPresent());
        return isThere ? flared : look + "_glow";
    }

    @Override
    public Identifier getTextureLocation(S state) {
        if (state.isAsleep() && hasAsleepSkin) {
            return texture(look(state) + "_asleep");
        }
        String skin = skin(state);
        // What it shows for a while, such as being wet, matters more than being rare.
        return texture(skin.equals(id.getPath()) ? look(state) : skin);
    }

    /** File name of the skin it was born with. If it sleeps, each of these has a picture with shut eyes: {@code <id>_rare_b_asleep.png}. */
    private String look(S state) {
        boolean isRare = state.isRare && hasRareSkin;
        return id.getPath() + (isRare ? "_rare" : "") + (state.isSecond && (isRare ? hasSecondRareSkin : hasSecondSkin) ? "_b" : "");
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
        state.isSecond = fighter.showsSecondSkin();
        if (fighter instanceof BeastEntity beast) {
            state.isWeak = beast.isWeak();
            state.isRare = beast.isRare();
            state.eating = beast.eating.getFactor(partialTicks);
            state.sleeping = beast.sleeping.getFactor(partialTicks);
        }
        state.action.copyFrom(fighter.actionAnimation);
        if (hasAura && fighter instanceof SpellBoss boss) {
            state.aura.extract(boss, partialTicks);
            if (boss.isRare()) {
                // It stands in its own light.
                state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
            }
        } else {
            state.aura.hide();
        }
        state.flight = flight(fighter, partialTicks);
        // No steps in the air.
        state.walkAnimationSpeed *= 1 - state.flight;
    }

    @Override
    public void submit(S state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        state.aura.submit(id, state, pose, collector, camera);
    }

    @Override
    protected AABB getBoundingBoxForCulling(T fighter, float partialTicks) {
        return super.getBoundingBoxForCulling(fighter, partialTicks).inflate(BEYOND_ITS_BOX);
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
            String glow = shownGlow(state);
            // Its light goes out when it dies.
            if (glow != null && !state.isInvisible && state.deathTime == 0) {
                String ending = state.isAsleep() ? "" : glowEnding(state);
                String frame = glowMoves && !state.isAsleep() ? "_" + (int) (state.ageInTicks / TICKS_PER_FRAME) % GLOW_FRAMES : "";
                collector.order(1).submitModel(getParentModel(), state, poseStack, RenderTypes.eyes(texture(glow + ending + frame)),
                        light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
        }
    }
}
