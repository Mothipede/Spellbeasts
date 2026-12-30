package dev.spellbeasts.client.beast.rimehare;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rimehare.RimePlate;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import org.jspecify.annotations.Nullable;

/** Draws one plate of the track: it grows, shivers and shines while it is lit, and falls to pieces. */
final class RimePlateRenderer extends ThingRenderer<RimePlate, RimePlateRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/rime_plate/rime_plate.png");
    private static final Identifier LIT = Spellbeasts.id("textures/entity/rime_plate/rime_plate_lit_glow.png");

    private static final Identifier RARE = Spellbeasts.id("textures/entity/rime_plate/rime_plate_rare.png");
    private static final Identifier RARE_LIT = Spellbeasts.id("textures/entity/rime_plate/rime_plate_rare_lit_glow.png");
    private static final int GROWS_IN = (int) (RimePlateAnimations.GROW.lengthInSeconds() * 20);

    RimePlateRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(RimehareClientModule.PLATE_LAYER), RimePlateRenderer::movements));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RimePlate plate, State state, float partialTicks) {
        super.extractRenderState(plate, state, partialTicks);
        state.yRot = plate.getYRot();
        state.isLit = plate.isLit() && !plate.isShattered();
        state.isRare = plate.isRare();
        state.piercing.copyFrom(plate.piercing);
        state.shattering.copyFrom(plate.shattering);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
    }

    @Override
    protected Identifier skin(State state) {
        return state.isRare ? RARE : TEXTURE;
    }

    @Override
    protected @Nullable Identifier glow(State state) {
        return !state.isLit ? null : state.isRare ? RARE_LIT : LIT;
    }

    /** What the renderer needs to know about a plate in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isLit;
        private boolean isRare;
        private final AnimationState piercing = new AnimationState();
        private final AnimationState shattering = new AnimationState();
    }

    /** Its movements, one at a time. The thorns are hidden until they grow. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation grow = RimePlateAnimations.GROW.bake(root);
        KeyframeAnimation shiver = RimePlateAnimations.IDLE.bake(root);
        KeyframeAnimation pierce = RimePlateAnimations.PIERCE.bake(root);
        KeyframeAnimation shatter = RimePlateAnimations.SHATTER.bake(root);
        ModelPart thorn = root.getChild("whole").getChild("thorn");
        return state -> {
            thorn.visible = state.piercing.isStarted();
            if (state.shattering.isStarted()) {
                shatter.apply(state.shattering, state.ageInTicks);
            } else if (state.piercing.isStarted()) {
                pierce.apply(state.piercing, state.ageInTicks);
            } else if (state.ageInTicks < GROWS_IN) {
                grow.apply(age(state), 1);
            } else if (state.isLit) {
                shiver.apply(age(state), 1);
            }
        };
    }
}
