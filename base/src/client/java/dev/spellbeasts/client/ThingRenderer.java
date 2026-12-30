package dev.spellbeasts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Draws a thing that is no creature but has a model from the art kit, such as a dart or a plate of ice: its skin, and over
 * that what glows, like the glow of the beasts.
 */
public abstract class ThingRenderer<T extends Entity, S extends EntityRenderState> extends EntityRenderer<T, S> {
    private final EntityModel<S> model;

    protected ThingRenderer(EntityRendererProvider.Context context, EntityModel<S> model) {
        super(context);
        this.model = model;
    }

    /** Its texture right now. */
    protected abstract Identifier skin(S state);

    /** What glows right now, or null for nothing. */
    protected @Nullable Identifier glow(S state) {
        return null;
    }

    /** Turns and moves it to where it is seen. The model stands on the ground then and looks north. */
    protected void place(S state, PoseStack pose) {
    }

    @Override
    public final void submit(S state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        place(state, pose);
        // The same steps that turn the model of any mob the right way up.
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, skin(state), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        Identifier glow = glow(state);
        if (glow != null) {
            collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(glow), state.lightCoords, OverlayTexture.NO_OVERLAY,
                    state.outlineColor);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** The model of a thing, which only has to know what moves it in each frame. */
    public static final class Model<S extends EntityRenderState> extends EntityModel<S> {
        private final Consumer<S> movements;

        /** @param movements gets the parts once, and gives back what is done in each frame */
        public Model(ModelPart root, Function<ModelPart, Consumer<S>> movements) {
            super(root);
            this.movements = movements.apply(root);
        }

        @Override
        public void setupAnim(S state) {
            super.setupAnim(state);
            movements.accept(state);
        }
    }

    /** How long it has been there, in milliseconds, for movements that go on all the time. */
    public static long age(EntityRenderState state) {
        return (long) (state.ageInTicks * 50);
    }
}
