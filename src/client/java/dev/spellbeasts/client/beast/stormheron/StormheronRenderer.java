package dev.spellbeasts.client.beast.stormheron;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.boss.longthunder.LongThunderAnimations;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jspecify.annotations.Nullable;

/**
 * Puts the Stormheron's shape, animations and textures together. Its quills light up while it calls. A rare one has the shape and the
 * movements of Long Thunder, and its own for what it does in its fight.
 */
final class StormheronRenderer extends BeastRenderer<Stormheron, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            StormheronAnimations.IDLE,
            new Gait(StormheronAnimations.WALK, 12, 0.6F),
            null,
            StormheronAnimations.OPEN,
            StormheronAnimations.DEATH,
            Map.of("call", StormheronAnimations.CALL, "call_triple", StormheronAnimations.CALL_TRIPLE, "spear", StormheronAnimations.SPEAR,
                    "call_cage", StormheronAnimations.CALL_CAGE, "call_march", StormheronAnimations.CALL_MARCH, "dive", StormheronAnimations.DIVE),
            StormheronAnimations.EAT, StormheronAnimations.SLEEP);

    private static final BeastAnimations RARE_ANIMATIONS = new BeastAnimations(
            LongThunderAnimations.IDLE,
            new Gait(LongThunderAnimations.WALK, 22 * StormheronClientModule.RARE_SCALE, 0.6F),
            null,
            LongThunderAnimations.OPEN,
            LongThunderAnimations.DEATH,
            Map.of("call", StormheronRareAnimations.CALL, "call_triple", StormheronRareAnimations.CALL_TRIPLE,
                    "spear", StormheronRareAnimations.SPEAR, "call_cage", StormheronRareAnimations.CALL_CAGE,
                    "call_march", StormheronRareAnimations.CALL_MARCH, "dive", StormheronRareAnimations.DIVE),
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

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}