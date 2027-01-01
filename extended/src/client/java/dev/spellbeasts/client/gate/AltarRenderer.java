package dev.spellbeasts.client.gate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.client.colosseum.Rays;
import dev.spellbeasts.gate.AltarBlock;
import dev.spellbeasts.gate.AltarBlockEntity;
import dev.spellbeasts.shapeshifter.Lands;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Draws the tablets on the altar and the ending, whose steps are in {@link AltarBlockEntity}. {@code art/bookwild/gate.py} makes a
 * stone and its runes for each tablet as two flat pictures of the whole, so that all of them fit together in the same place.
 */
public final class AltarRenderer implements BlockEntityRenderer<AltarBlockEntity, AltarRenderer.State> {
    private static final int RED = 0xE8281E, GOLD = 0xFFBE28;
    /** From the ground to the top of the slanting plate, in its middle. */
    private static final float TOP = 14.5F / 16, PLATE = 1.5F / 16;
    /** The pictures are as wide as the altar. */
    private static final float SIZE = 3, THICK = 2;
    /** How far a tablet lies from its place in the whole. Also in {@code gate.py}, which makes the hollows. */
    private static final float ASIDE = 4 / 16F, ALONG = 3 / 16F;
    private static final float SHAKE = 0.045F;
    /** How high the whole tablet rises, and how far it turns up towards whoever stands before it. */
    private static final float HEIGHT = 1.5F, UPRIGHT = 60;
    private static final float BEAM = 70, BEAM_WIDTH = 4.5F;
    private static final float GLOW = 3.2F;
    private static final int GLOW_CORNERS = 24;

    private final ItemModelResolver items;

    private AltarRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static void register() {
        BlockEntityRendererProvider<AltarBlockEntity, State> renderer = AltarRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Spellbeasts.id("altar"), renderer);
    }

    static final class State extends BlockEntityRenderState {
        private final Tablet[] tablets = Stream.generate(Tablet::new).limit(Lands.values().length).toArray(Tablet[]::new);
        private float yaw;
        private float time;
        /** From 0 to 1 each: how near the tablets have come, how high the whole has risen, how golden it is and how bright. */
        private float joined, risen, gold, bright;
    }

    private static final class Tablet {
        private final ItemStackRenderState stone = new ItemStackRenderState();
        private final ItemStackRenderState runes = new ItemStackRenderState();
        private boolean isThere;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(AltarBlockEntity altar, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(altar, state, partialTicks, camera, breaking);
        // The altar itself is in the way of the light where it stands.
        state.lightCoords = altar.getLevel() == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(altar.getLevel(), altar.getBlockPos().above(2));
        state.yaw = -altar.getBlockState().getValue(AltarBlock.FACING).toYRot();
        state.time = altar.time(partialTicks);
        boolean isOne = altar.isJoined();
        state.joined = isOne ? 1 : Mth.square(part(state.time, AltarBlockEntity.JOIN, AltarBlockEntity.RISE));
        state.risen = smooth(part(state.time, AltarBlockEntity.RISE, AltarBlockEntity.SHINE));
        state.bright = smooth(part(state.time, AltarBlockEntity.SHINE, AltarBlockEntity.END - 20));
        state.gold = isOne ? 1 : smooth(part(state.time, AltarBlockEntity.RISE, AltarBlockEntity.SHINE));
        int color = ARGB.opaque(ARGB.srgbLerp(state.gold, RED, GOLD));
        for (Lands lands : Lands.values()) {
            Tablet tablet = state.tablets[lands.ordinal()];
            tablet.isThere = altar.has(lands);
            if (tablet.isThere) {
                items.updateForTopItem(tablet.stone, picture("tablet", lands), ItemDisplayContext.NONE, altar.getLevel(), null, 0);
                ItemStack runes = picture("runes", lands);
                runes.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(color)));
                items.updateForTopItem(tablet.runes, runes, ItemDisplayContext.NONE, altar.getLevel(), null, 0);
            }
        }
    }

    private static ItemStack picture(String of, Lands lands) {
        ItemStack stack = new ItemStack(lands.piece());
        stack.set(DataComponents.ITEM_MODEL, Spellbeasts.id("altar/" + of + "_" + lands.getSerializedName()));
        return stack;
    }

    private static float part(float time, int from, int to) {
        return Math.clamp((time - from) / (to - from), 0, 1);
    }

    private static float smooth(float part) {
        return part * part * (3 - 2 * part);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        poses.translate(0.5F, TOP + HEIGHT * state.risen, 0.5F);
        poses.rotateDegrees(Axis.YP, state.yaw);
        poses.rotateDegrees(Axis.XP, AltarBlock.SLANT + UPRIGHT * state.risen);
        poses.translate(0, PLATE, 0);
        // Flat on its back, with its upper edge away from the reader.
        poses.rotateDegrees(Axis.XP, -90);
        int stoneLight = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.pack((int) (15 * Math.max(state.bright, state.gold * 0.6F)), 0));
        float shaking = SHAKE * part(state.time, 0, AltarBlockEntity.JOIN) * (1 - state.joined);
        for (int i = 0; i < state.tablets.length; i++) {
            Tablet tablet = state.tablets[i];
            if (!tablet.isThere) {
                continue;
            }
            float apart = 1 - state.joined;
            poses.pushPose();
            poses.translate((i % 3 - 1) * ASIDE * apart + shaking * Mth.sin(state.time * 2.9F + i * 2), (i < 3 ? ALONG : -ALONG) * apart + shaking * Mth.cos(state.time * 3.7F + i * 3),
                Math.abs(shaking * Mth.sin(state.time * 2.3F + i)) + 0.5F * Mth.sin(state.joined * Mth.PI) * (state.risen > 0 ? 0 : 0.5F));
            poses.scale(SIZE, SIZE, THICK);
            tablet.stone.submit(poses, collector, stoneLight, OverlayTexture.NO_OVERLAY, 0);
            // The runes stand out a little on both sides.
            poses.scale(1, 1, 1.12F);
            tablet.runes.submit(poses, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poses.popPose();
        }
        if (state.bright > 0) {
            glow(poses, collector, state.bright);
        }
        poses.popPose();
        if (state.bright > 0) {
            beam(state, poses, collector);
        }
    }

    /** A soft light before and behind the tablet. */
    private static void glow(PoseStack poses, SubmitNodeCollector collector, float bright) {
        int inside = ARGB.color((int) (190 * bright), GOLD), outside = GOLD & 0xFFFFFF;
        float size = GLOW * (0.5F + 0.5F * bright);
        collector.submitCustomGeometry(poses, RenderTypes.dragonRays(), (place, buffer) -> {
            for (float away : new float[] {-0.15F, 0.15F}) {
                for (int i = 0; i < GLOW_CORNERS; i++) {
                    // Turned so that each can be seen from its own side.
                    float from = Mth.TWO_PI * i / GLOW_CORNERS, to = Mth.TWO_PI * (i + 1) / GLOW_CORNERS;
                    float first = away > 0 ? from : to, second = away > 0 ? to : from;
                    buffer.addVertex(place, 0, 0, away).setColor(inside);
                    buffer.addVertex(place, size * Mth.cos(first), size * Mth.sin(first), away).setColor(outside);
                    buffer.addVertex(place, size * Mth.cos(second), size * Mth.sin(second), away).setColor(outside);
                }
            }
        });
    }

    /** One of the rays of the dying dragon, straight up into the sky. */
    private static void beam(State state, PoseStack poses, SubmitNodeCollector collector) {
        float bright = state.bright;
        poses.pushPose();
        poses.translate(0.5F, TOP + HEIGHT * state.risen, 0.5F);
        poses.rotateDegrees(Axis.YP, state.time * 2.5F);
        collector.submitCustomGeometry(poses, RenderTypes.dragonRays(), (place, buffer) -> {
            // The same ray three times, each narrower than the last, so that its middle is the brightest.
            for (float width = BEAM_WIDTH; width > 1; width /= 2) {
                Rays.ray(place, buffer, new Quaternionf(), BEAM * bright, width * bright, ARGB.colorFromFloat(1, bright, bright, bright), GOLD & 0xFFFFFF);
            }
        });
        poses.popPose();
    }

    /** The beam reaches far beyond the altar. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
