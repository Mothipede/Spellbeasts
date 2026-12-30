package dev.spellbeasts.client.rune;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.rune.RuneStoneBlock;
import dev.spellbeasts.rune.RuneStoneBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Registry;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the fragments on a rune stone: they lie in its hollows, then shake, and fly together over the middle. */
public final class RuneStoneRenderer implements BlockEntityRenderer<RuneStoneBlockEntity, RuneStoneRenderer.State> {
    /** From the middle of the stone to the middle of a hollow, both ways. */
    private static final float HOLLOW = 3.5F / 16;
    private static final float SIZE = 0.38F;
    /** The part of the time they only shake, before they fly. */
    private static final float SHAKES = 0.6F;
    private static final float SHAKE = 0.03F;
    private static final float RISE = 0.3F;

    private final ItemModelResolver items;

    private RuneStoneRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static void register() {
        BlockEntityRendererProvider<RuneStoneBlockEntity, State> renderer = RuneStoneRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Spellbeasts.id("rune_stone"), renderer);
    }

    static final class State extends BlockEntityRenderState {
        private final ItemStackRenderState fragment = new ItemStackRenderState();
        private int count;
        private float progress;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RuneStoneBlockEntity stone, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(stone, state, partialTicks, camera, breaking);
        state.count = stone.fragments();
        state.progress = stone.progress(partialTicks);
        if (state.count > 0) {
            items.updateForTopItem(state.fragment, new ItemStack(RuneItems.FRAGMENT), ItemDisplayContext.FIXED, stone.getLevel(), null, 0);
        }
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        float time = state.progress * RuneStoneBlock.TAKES;
        // Slowly at first, then all at once.
        float flown = Mth.square(Math.max(0, (state.progress - SHAKES) / (1 - SHAKES)));
        float shake = SHAKE * Math.min(1, state.progress / SHAKES) * (1 - flown);
        for (int i = 0; i < state.count; i++) {
            float out = HOLLOW * (1 - flown);
            // Round the stone, so that the first two lie side by side.
            float x = (i == 1 || i == 2 ? out : -out) + shake * Mth.sin(time * 3.1F + i * 2);
            float z = (i >= 2 ? out : -out) + shake * Mth.cos(time * 3.7F + i * 2);
            poses.pushPose();
            // Each a hair higher than the last, or they would flicker where they meet.
            poses.translate(0.5F + x, (float) RuneStoneBlock.TOP + 0.015F + RISE * flown + i * 0.002F, 0.5F + z);
            poses.rotateDegrees(Axis.YP, i * -90 + 360 * flown);
            poses.rotateDegrees(Axis.XP, 90);
            poses.scale(SIZE, SIZE, SIZE);
            state.fragment.submit(poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poses.popPose();
        }
    }
}
