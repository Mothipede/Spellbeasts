package dev.spellbeasts.client.gate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.gate.KeystoneBlock;
import dev.spellbeasts.gate.KeystoneBlockEntity;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the key that stands in a keystone. It sinks into the strip on the top, and turns with it. */
public final class KeystoneRenderer implements BlockEntityRenderer<KeystoneBlockEntity, KeystoneRenderer.State> {
    /** Of an item, which is as big as a block. */
    private static final float SIZE = 0.85F, THICK = 1.6F;
    /** Of the middle of the key above the ground. Its lower part is in the block. */
    private static final float HEIGHT = 1.24F;
    private static final float FALL = 0.4F;

    private final ItemModelResolver items;

    private KeystoneRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static void register() {
        BlockEntityRendererProvider<KeystoneBlockEntity, State> renderer = KeystoneRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Spellbeasts.id("keystone"), renderer);
    }

    static final class State extends BlockEntityRenderState {
        private final ItemStackRenderState key = new ItemStackRenderState();
        private boolean isThere;
        private float yaw;
        private float above;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(KeystoneBlockEntity lock, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(lock, state, partialTicks, camera, breaking);
        state.isThere = !lock.key().isEmpty();
        if (!state.isThere) {
            return;
        }
        // The block itself is dark inside.
        state.lightCoords = lock.getLevel() == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(lock.getLevel(), lock.getBlockPos().above());
        boolean isLocked = lock.getBlockState().getValue(KeystoneBlock.LOCK) == KeystoneBlock.Lock.EMPTY;
        float turned = !isLocked ? 1 : lock.isTurning() ? smooth(lock.time(partialTicks) / KeystoneBlockEntity.TURNS) : 0;
        state.yaw = 90 - 90 * turned - lock.getBlockState().getValue(KeystoneBlock.FACING).toYRot();
        state.above = isLocked && !lock.isTurning() ? FALL * (1 - smooth(lock.time(partialTicks) / KeystoneBlockEntity.SINKS)) : 0;
        items.updateForTopItem(state.key, lock.key(), ItemDisplayContext.NONE, lock.getLevel(), null, 0);
    }

    private static float smooth(float time) {
        float part = Math.clamp(time, 0, 1);
        return part * part * (3 - 2 * part);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.isThere) {
            return;
        }
        poses.pushPose();
        poses.translate(0.5F, HEIGHT + state.above, 0.5F);
        poses.rotateDegrees(Axis.YP, state.yaw);
        // In its picture the key lies slanted, with its bit at the lower right.
        poses.rotateDegrees(Axis.ZP, -45);
        poses.scale(SIZE, SIZE, THICK);
        state.key.submit(poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poses.popPose();
    }
}
