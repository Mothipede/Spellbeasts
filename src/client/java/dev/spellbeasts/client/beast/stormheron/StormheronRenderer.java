package dev.spellbeasts.client.beast.stormheron;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import dev.spellbeasts.client.boss.longthunder.LongThunderAnimations;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jspecify.annotations.Nullable;

/**
 * Puts the Stormheron's shape, animations and textures together. Its quills light up while it calls. A rare one has the shape and the
 * movements of Long Thunder, and its own for what it does in its fight.
 */
final class StormheronRenderer extends PlainBeastRenderer<Stormheron> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(StormheronAnimations.ALL, new Gait(StormheronAnimations.WALK, 12, 0.6F));

    private static final BeastAnimations RARE_ANIMATIONS = new BeastAnimations(
            LongThunderAnimations.IDLE,
            new Gait(LongThunderAnimations.WALK, 22 * StormheronClientModule.RARE_SCALE, 0.6F),
            null,
            LongThunderAnimations.OPEN,
            LongThunderAnimations.DEATH,
            StormheronRareAnimations.ALL,
            StormheronRareAnimations.EAT, StormheronRareAnimations.SLEEP);

    private final BeastModel<BeastRenderState> usual;
    private final BeastModel<BeastRenderState> rare;

    StormheronRenderer(EntityRendererProvider.Context context) {
        super(context, StormheronModule.TYPE,
                new BeastModel<>(context.bakeLayer(StormheronClientModule.LAYER), ANIMATIONS, "head"), 0.5F);
        usual = model;
        rare = new BeastModel<>(context.bakeLayer(StormheronClientModule.RARE), RARE_ANIMATIONS, "neck_1");
    }

    @Override
    public void submit(BeastRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        model = state.isRare ? rare : usual;
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected @Nullable String flare(BeastRenderState state) {
        // What it has called is still in it when it dives.
        return state.attack != null && (state.attack.startsWith("call") || state.attack.equals("dive")) ? "calling" : null;
    }
}
