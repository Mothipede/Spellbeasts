package dev.spellbeasts.client.beast.goldwing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import org.jspecify.annotations.Nullable;

/** Draws the Goldwing on foot and in flight, with what it stole in its beak. */
final class GoldwingRenderer extends BeastRenderer<Goldwing, GoldwingRenderer.State> {
    /** It is drawn this much larger than its model, as big as an eagle. */
    private static final float SIZE = 1.35F;
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            GoldwingAnimations.IDLE,
            new Gait(GoldwingAnimations.WALK, 9 * SIZE, 0.5F),
            null,
            GoldwingAnimations.OPEN,
            GoldwingAnimations.DEATH,
            Map.of("swoop", GoldwingAnimations.SWOOP, "feathers", GoldwingAnimations.FEATHERS, "peck", GoldwingAnimations.PECK,
                    "reap", GoldwingAnimations.REAP, "storm", GoldwingAnimations.STORM, "whirl", GoldwingAnimations.WHIRL),
            GoldwingAnimations.EAT, GoldwingAnimations.SLEEP);

    private final ItemModelResolver items;

    GoldwingRenderer(EntityRendererProvider.Context context) {
        super(context, GoldwingModule.TYPE, new Model(context.bakeLayer(GoldwingClientModule.LAYER)), 0.55F);
        items = context.getItemModelResolver();
        addLayer(new LootLayer(this));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Goldwing bird, State state, float partialTicks) {
        super.extractRenderState(bird, state, partialTicks);
        state.flight = bird.flight(partialTicks);
        state.isAboutToThrow = bird.isAboutToThrow();
        // No steps in the air.
        state.walkAnimationSpeed *= 1 - state.flight;
        items.updateForLiving(state.loot, bird.getMainHandItem(), ItemDisplayContext.GROUND, bird);
    }

    @Override
    protected void scale(State state, PoseStack pose) {
        pose.scale(SIZE, SIZE, SIZE);
    }

    /** The gold on its feathers lights up while it gets ready to throw them, and goes out with the throw. */
    @Override
    protected @Nullable String shownGlow(State state) {
        return state.isAsleep() ? super.shownGlow(state)
                : "goldwing" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "") + (state.isAboutToThrow ? "_lit_glow" : "_glow");
    }

    /** With how much it is flying, the thing in its beak, and {@link Goldwing#isAboutToThrow}. */
    static final class State extends BeastRenderState {
        private float flight;
        private boolean isAboutToThrow;
        private final ItemStackRenderState loot = new ItemStackRenderState();
    }

    /** Beats its wings in the air when it does nothing else. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation fly;
        private final ModelPart[] toLoot;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            fly = GoldwingAnimations.FLY.bake(root);
            ModelPart whole = root.getChild("whole");
            ModelPart body = whole.getChild("body");
            ModelPart head = body.getChild("head");
            toLoot = new ModelPart[] {root, whole, body, head, head.getChild("loot")};
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.attack == null && !state.isOpen && state.deathTime == 0) {
                fly.apply((long) (state.ageInTicks * 50), state.flight);
            }
        }

        /** Moves to the tip of the beak. */
        private void toLoot(PoseStack pose) {
            for (ModelPart part : toLoot) {
                part.translateAndRotate(pose);
            }
        }
    }

    /** What it stole, crosswise in its beak. */
    private static final class LootLayer extends RenderLayer<State, BeastModel<State>> {
        private LootLayer(RenderLayerParent<State, BeastModel<State>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            if (state.loot.isEmpty()) {
                return;
            }
            pose.pushPose();
            ((Model) getParentModel()).toLoot(pose);
            // Models are upside down. The other turn lays the item flat.
            pose.rotateDegrees(Axis.XP, 90);
            pose.translate(0, -0.125F, 0);
            state.loot.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
    }
}
