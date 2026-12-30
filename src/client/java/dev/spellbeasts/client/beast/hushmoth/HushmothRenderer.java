package dev.spellbeasts.client.beast.hushmoth;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.beast.FlareLayer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Puts the Hushmoth's shape, animations and textures together, and shows how it falls to dust. */
final class HushmothRenderer extends BeastRenderer<Hushmoth, HushmothRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            HushmothAnimations.IDLE,
            // One beat of the wings carries it 2 blocks, so it beats faster the faster it flies.
            new Gait(HushmothAnimations.FLY, 32, 1),
            null,
            HushmothAnimations.OPEN,
            HushmothAnimations.DEATH,
            Map.of("dust_kiss", HushmothAnimations.DUST_KISS, "scale_cloud", HushmothAnimations.SCALE_CLOUD, "needle", HushmothAnimations.NEEDLE,
                    "gale", HushmothAnimations.GALE, "brood", HushmothAnimations.BROOD, "mirage", HushmothAnimations.MIRAGE,
                    "circle", HushmothAnimations.CIRCLE),
            HushmothAnimations.EAT, null);

    HushmothRenderer(EntityRendererProvider.Context context) {
        super(context, HushmothModule.TYPE, new Model(context.bakeLayer(HushmothClientModule.LAYER)), 0.4F);
        addLayer(new FlareLayer<>(this, state -> texture(FlareLayer.name("hushmoth", state)), state -> state.flare));
    }

    private static Identifier texture(String name) {
        return Spellbeasts.id("textures/entity/hushmoth/" + name + ".png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Hushmoth moth, State state, float partialTicks) {
        super.extractRenderState(moth, state, partialTicks);
        // An image of the real one is as bright as that. Only its outline swims.
        state.isFalseMoth = moth.isFalseMoth() && !moth.isImage();
        state.isImage = moth.isImage();
        state.imagePhase = moth.getId() * 2;
        state.isRare |= moth.isCopyOfRare();
        state.flare = state.isFalseMoth || moth.isDust() ? 0 : FlareLayer.strength(moth, partialTicks);
        state.dustAge = moth.isDust() ? moth.dustTicks() + partialTicks : -1;
    }

    @Override
    protected String skin(State state) {
        return state.isFalseMoth ? "hushmoth" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "") + "_false" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        // Its eye spots are shut. That is how you tell.
        return state.isFalseMoth ? null : super.glow(state);
    }

    /** Wings are flat: with both of their sides drawn, one would hide the glow of the other here and there. */
    @Override
    protected @Nullable RenderType getRenderType(State state, boolean visible, boolean translucent, boolean outlined) {
        Identifier texture = getTextureLocation(state);
        return !visible || translucent ? super.getRenderType(state, visible, translucent, outlined)
                : state.isImage ? RenderTypes.entityTranslucentCull(texture) : RenderTypes.entityCutoutCull(texture);
    }

    /** The dust of a mirage thins out and thickens again, each image in its own time. */
    @Override
    protected int getModelTint(State state) {
        return state.isImage ? ARGB.white(0.8F + 0.2F * Mth.sin(state.swim())) : super.getModelTint(state);
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        super.scale(state, poseStack);
        if (state.isImage) {
            float swim = 0.05F * Mth.sin(state.swim() * 1.7F);
            poseStack.scale(1 + swim, 1 - swim, 1 + swim);
        }
    }

    /** Light falls through dust. */
    @Override
    protected float getShadowRadius(State state) {
        return state.isImage ? 0 : super.getShadowRadius(state);
    }

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        private boolean isFalseMoth;
        /** Whether it is one of the moths of a mirage that aren't there. */
        private boolean isImage;
        private int imagePhase;
        /** How bright its eye spots or its embers are, 0 to 1. */
        private float flare;
        /** How long it has been falling to dust, in ticks; negative if it isn't. */
        private float dustAge;

        /** Where it is in the swimming of its outline. */
        private float swim() {
            return ageInTicks * 0.25F + imagePhase;
        }
    }

    /** The usual movements, and the collapse into dust, which is neither an attack nor a death. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation burst;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            burst = HushmothAnimations.BURST.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            if (state.dustAge < 0) {
                super.setupAnim(state);
            } else {
                resetPose();
                burst.apply((long) (state.dustAge * 50), 1);
            }
        }
    }
}
