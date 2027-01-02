package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.GroundMark;
import java.util.Locale;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A round mark on the ground for one frame, in pixels as large as those of the blocks and in line with them. It lies on every
 * block by itself, so slopes don't hide it. A row of small spikes stands on its rim, to be seen in tall grass, and they shoot
 * up in the last part. Its inside fills up from the middle until the blow comes. The pictures come from {@code art/kit/Marks}.
 */
public final class GroundMarkShape {
    /** Of a block. */
    private static final int PIXELS = 16;
    /** Pixels of the dark edge, and of that and the rim together. */
    private static final int EDGE = 1;
    private static final int RIM = 3;
    /** The picture's width and height, and the place of its four tiles and of the two rows of spikes in it. */
    private static final float SIZE = 128;
    private static final int TILE = 32;
    private static final int FILL_TILE = 0;
    private static final int RIM_TILE = 1;
    private static final int LOOSE_RIM_TILE = 2;
    private static final int EDGE_TILE = 3;
    /** The shadow of something above it, below everything else in the picture. */
    private static final int SHADOW_TILE = 4;
    private static final int LOW_SPIKES = 32;
    private static final int HIGH_SPIKES = 64;
    private static final int SPIKES_CHANGE_EVERY = 3;
    /** How full it is when the spikes shoot up. */
    private static final float NEARLY = 0.4F;
    /** Above the ground, so that the two don't flicker. */
    private static final float LIFT = 0.03F;

    private Identifier texture = texture(GroundMark.Style.BOLT);
    private boolean hasShadow;
    private float filled;
    private int frame;
    private int radius;
    /** Its middle in whole pixels of the world, and where that lies as seen from the place it is drawn at. */
    private int middleX;
    private int middleZ;
    private float offsetX;
    private float offsetZ;
    /** Height of the ground in each block below it. Not a number where there is none. */
    private float[][] ground = {};

    private static Identifier texture(GroundMark.Style style) {
        return Spellbeasts.id("textures/entity/marks/" + style.name().toLowerCase(Locale.ROOT) + ".png");
    }

    /**
     * Before {@link #submit}.
     *
     * @param y      about the height of the ground
     * @param filled how full it is, 0 to 1. Below 0 it may still move, and its rim is broken
     */
    public void extract(Level level, GroundMark.Style style, double x, double y, double z, float blocks, float filled, float age) {
        texture = texture(style);
        hasShadow = style == GroundMark.Style.LEAD;
        this.filled = Math.min(filled, 1);
        frame = (int) age / SPIKES_CHANGE_EVERY;
        radius = Math.round(blocks * PIXELS);
        middleX = Mth.floor(x * PIXELS);
        middleZ = Mth.floor(z * PIXELS);
        offsetX = (float) (middleX / (double) PIXELS - x);
        offsetZ = (float) (middleZ / (double) PIXELS - z);
        int fromX = block(middleX - radius);
        int fromZ = block(middleZ - radius);
        ground = new float[block(middleX + radius) - fromX + 1][block(middleZ + radius) - fromZ + 1];
        // One that hangs in deep water has no ground to lie on.
        boolean floats = !level.getFluidState(BlockPos.containing(x, y, z)).isEmpty() && !level.getFluidState(BlockPos.containing(x, y + 1, z)).isEmpty();
        for (int i = 0; i < ground.length; i++) {
            for (int j = 0; j < ground[i].length; j++) {
                ground[i][j] = floats ? 0 : ground(level, fromX + i, y, fromZ + j);
            }
        }
    }

    private static int block(int pixel) {
        return Math.floorDiv(pixel, PIXELS);
    }

    /** The top of the ground near this height, relative to it. */
    private static float ground(Level level, int x, double y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, Mth.floor(y + 1), z);
        for (int i = 0; i < 6; i++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            // The outline and not the collision shape, because one sinks into mud. Thin snow has no collision shape at all.
            boolean solid = !state.is(BlockTags.LEAVES) && (state.is(Blocks.SNOW) || !state.getCollisionShape(level, pos).isEmpty());
            double top = solid ? state.getShape(level, pos).max(Direction.Axis.Y) : 0;
            top = Math.max(top, state.getFluidState().getHeight(level, pos));
            if (top > 0) {
                return (float) (pos.getY() + top - y);
            }
        }
        return Float.NaN;
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), this::draw);
    }

    private void draw(PoseStack.Pose pose, VertexConsumer buffer) {
        int inner = radius - RIM;
        int full = (int) (filled * inner);
        for (int row = -radius; row < radius; row++) {
            int edge = halfWidth(radius, row);
            int rim = halfWidth(radius - EDGE, row);
            int inside = halfWidth(inner, row);
            int fill = Math.max(halfWidth(full, row), 0);
            both(pose, buffer, row, rim, edge, EDGE_TILE);
            both(pose, buffer, row, inside, rim, filled < 0 ? LOOSE_RIM_TILE : RIM_TILE);
            run(pose, buffer, row, -fill, fill, FILL_TILE);
            if (hasShadow) {
                both(pose, buffer, row, fill, inside, SHADOW_TILE);
            }
        }
        spikes(pose, buffer);
    }

    /** How many pixels a circle reaches to each side of its middle in this row. */
    private static int halfWidth(int radius, int row) {
        double square = radius * radius - (row + 0.5) * (row + 0.5);
        return radius <= 0 || square <= 0 ? 0 : (int) Math.round(Math.sqrt(square));
    }

    private void both(PoseStack.Pose pose, VertexConsumer buffer, int row, int inner, int outer, int tile) {
        run(pose, buffer, row, -outer, -inner, tile);
        run(pose, buffer, row, inner, outer, tile);
    }

    /** A row of pixels, cut where one block ends and the next one begins. */
    private void run(PoseStack.Pose pose, VertexConsumer buffer, int row, int from, int to, int tile) {
        int z = middleZ + row;
        for (int x = middleX + from; x < middleX + to; ) {
            int end = Math.min((block(x) + 1) * PIXELS, middleX + to);
            float y = ground[block(x) - block(middleX - radius)][block(z) - block(middleZ - radius)] + LIFT;
            if (!Float.isNaN(y)) {
                float left = offsetX + (x - middleX) / (float) PIXELS;
                float right = offsetX + (end - middleX) / (float) PIXELS;
                float back = offsetZ + row / (float) PIXELS;
                float front = back + 1F / PIXELS;
                float u = (tile == SHADOW_TILE ? 0 : tile * TILE) + Math.floorMod(x, TILE);
                float v = (tile == SHADOW_TILE ? SIZE - TILE : 0) + Math.floorMod(z, TILE);
                vertex(pose, buffer, left, y, back, u, v);
                vertex(pose, buffer, left, y, front, u, v + 1);
                vertex(pose, buffer, right, y, front, u + end - x, v + 1);
                vertex(pose, buffer, right, y, back, u + end - x, v);
            }
            x = end;
        }
    }

    /** Pieces of about a block stand round the rim. Each shows another part of the picture, and another one again a little later. */
    private void spikes(PoseStack.Pose pose, VertexConsumer buffer) {
        int pieces = Math.max(8, Math.round(Mth.TWO_PI * radius / PIXELS));
        float out = (radius - RIM / 2F) / PIXELS;
        int row = filled > NEARLY ? HIGH_SPIKES : LOW_SPIKES;
        for (int i = 0; i < pieces; i++) {
            float from = Mth.TWO_PI * i / pieces;
            float to = Mth.TWO_PI * (i + 1) / pieces;
            float middle = (from + to) / 2;
            int x = block(middleX + (int) (Mth.cos(middle) * (radius - 1))) - block(middleX - radius);
            int z = block(middleZ + (int) (Mth.sin(middle) * (radius - 1))) - block(middleZ - radius);
            float bottom = ground[x][z];
            if (Float.isNaN(bottom)) {
                continue;
            }
            float top = bottom + TILE / (float) PIXELS;
            float u = (i + frame) % 8 * PIXELS;
            float fromX = offsetX + Mth.cos(from) * out;
            float fromZ = offsetZ + Mth.sin(from) * out;
            float toX = offsetX + Mth.cos(to) * out;
            float toZ = offsetZ + Mth.sin(to) * out;
            vertex(pose, buffer, fromX, bottom, fromZ, u, row + TILE);
            vertex(pose, buffer, toX, bottom, toZ, u + PIXELS, row + TILE);
            vertex(pose, buffer, toX, top, toZ, u + PIXELS, row);
            vertex(pose, buffer, fromX, top, fromZ, u, row);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u / SIZE, v / SIZE)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
