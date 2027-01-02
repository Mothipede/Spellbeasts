package dev.spellbeasts.client.gate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.gate.KeystoneBlock;
import dev.spellbeasts.gate.KeystoneBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Registry;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the key that stands in a keystone. It sinks into the strip on the top, and turns with it. The northern keystone of a portal also
 * draws the sheet while it fades in, because blocks can only be there or not.
 */
public final class KeystoneRenderer implements BlockEntityRenderer<KeystoneBlockEntity, KeystoneRenderer.State> {
    /** Of an item, which is as big as a block. */
    private static final float SIZE = 0.85F, THICK = 1.6F;
    /** Of the middle of the key above the ground. Its lower part is in the block. */
    private static final float HEIGHT = 1.24F;
    private static final float FALL = 0.4F;

    private static final RenderType GLOWS = RenderTypes.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS);
    private static final SpriteId SHEET = picture("bookwild_portal"), LIGHT = picture("bookwild_portal_light");
    /** As in the models of the portal, but a hair lower, so that the blocks cover it once they are there. */
    private static final float LEVEL = 0.749F, LIGHT_INSIDE = 0.002F;

    private static SpriteId picture(String name) {
        return new SpriteId(TextureAtlas.LOCATION_BLOCKS, Spellbeasts.id("block/" + name));
    }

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
        /** How much of the portal is there. Less than 0 if it isn't fading. */
        private float faded;
        private boolean isOpen;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(KeystoneBlockEntity lock, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(lock, state, partialTicks, camera, breaking);
        state.faded = lock.faded(partialTicks);
        state.isOpen = state.faded >= 0 && lock.isOpen();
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
        if (state.faded >= 0) {
            collector.submitCustomGeometry(poses, GLOWS, (pose, buffer) -> drawPortal(state, pose, buffer));
        }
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

    /** The portal lies three blocks wide to the south, with a ring stone between. */
    private static void drawPortal(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        int color = ARGB.white(smooth(state.faded));
        AtlasManager sprites = Minecraft.getInstance().getAtlasManager();
        TextureAtlasSprite sheet = sprites.get(SHEET), light = sprites.get(LIGHT);
        vertex(-1, LEVEL, 1, sheet.getU0(), sheet.getV0(), color, pose, buffer);
        vertex(-1, LEVEL, 4, sheet.getU0(), sheet.getV1(), color, pose, buffer);
        vertex(2, LEVEL, 4, sheet.getU1(), sheet.getV1(), color, pose, buffer);
        vertex(2, LEVEL, 1, sheet.getU1(), sheet.getV0(), color, pose, buffer);
        if (state.isOpen) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            wall(i - 1, 1 + LIGHT_INSIDE, i, 1 + LIGHT_INSIDE, light, color, pose, buffer);
            wall(i - 1, 4 - LIGHT_INSIDE, i, 4 - LIGHT_INSIDE, light, color, pose, buffer);
            wall(-1 + LIGHT_INSIDE, i + 1, -1 + LIGHT_INSIDE, i + 2, light, color, pose, buffer);
            wall(2 - LIGHT_INSIDE, i + 1, 2 - LIGHT_INSIDE, i + 2, light, color, pose, buffer);
        }
    }

    /** One block of the light that rises at the edge. */
    private static void wall(float fromX, float fromZ, float toX, float toZ, TextureAtlasSprite light, int color, PoseStack.Pose pose, VertexConsumer buffer) {
        vertex(fromX, LEVEL, fromZ, light.getU0(), light.getV1(), color, pose, buffer);
        vertex(toX, LEVEL, toZ, light.getU1(), light.getV1(), color, pose, buffer);
        vertex(toX, LEVEL + 1, toZ, light.getU1(), light.getV0(), color, pose, buffer);
        vertex(fromX, LEVEL + 1, fromZ, light.getU0(), light.getV0(), color, pose, buffer);
    }

    private static void vertex(float x, float y, float z, float u, float v, int color, PoseStack.Pose pose, VertexConsumer buffer) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    /** The portal may be in view while the keystone isn't. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
