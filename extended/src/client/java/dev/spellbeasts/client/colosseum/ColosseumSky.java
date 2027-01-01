package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.spellbeasts.Spellbeasts;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * The sky of the colosseum: a black hole above its gate, stars everywhere that circle it, the closer ones faster, and a Milky
 * Way that stands still. All are flat pictures on the sky. The hole is painted by black_hole.fsh, and circling_stars.vsh moves the stars.
 */
public final class ColosseumSky {
    /** @param size half as wide as the smallest */
    private record Layer(int count, float size, int color) {
    }

    private static final Layer[] LAYERS = {
        new Layer(5200, 0.07F, 0xFF757585),
        new Layer(1500, 0.12F, 0xFFD9D9E6),
        new Layer(420, 0.15F, 0xFF52B8AD),
        new Layer(300, 0.15F, 0xFF9E70CC),
        new Layer(130, 0.24F, 0xFFFFF7E6)};
    private static final RenderPipeline STARS = pipeline("circling_stars", DefaultVertexFormat.POSITION_TEX_COLOR);
    private static final RenderPipeline HOLE = pipeline("black_hole", DefaultVertexFormat.POSITION_TEX);
    private static final float FAR = 100;

    /** Where it is for somebody who arrives and looks north along the walk, in degrees. */
    private static final float LEFT = 8, UP = 48;
    /** From the middle of the hole to its edge, in degrees. */
    private static final float RADIUS = 11;
    /** How far the picture reaches, in radii of the hole. */
    private static final float PICTURE = 4.6F;

    private static @Nullable GpuBuffer stars, picture, milkyWay;
    private static int milkyWayCount;

    /** The Milky Way, in squares of half a degree. */
    private static final float MILKY_WAY_PIXEL = 0.5F;
    /** How many squares it is long and wide. */
    private static final int MILKY_WAY_LONG = 380, MILKY_WAY_WIDE = 64;
    /** In degrees: how far it tilts, and where its brightest part is, counted from the north towards the east. */
    private static final float MILKY_WAY_TILT = 34, MILKY_WAY_MIDDLE = -35;

    public static void render(RenderPass pass) {
        if (stars == null || picture == null || milkyWay == null) {
            stars = build("Colosseum stars", DefaultVertexFormat.POSITION_TEX_COLOR, starCount(), ColosseumSky::addStars);
            picture = build("Black hole", DefaultVertexFormat.POSITION_TEX, 1, ColosseumSky::addPicture);
            milkyWay = build("Milky Way", DefaultVertexFormat.POSITION_TEX_COLOR, MILKY_WAY_LONG * MILKY_WAY_WIDE, ColosseumSky::addMilkyWay);
        }
        draw(pass, STARS, writeTransform(RenderSystem.getModelViewMatrixCopy()), milkyWay, milkyWayCount);
        // The hole is straight ahead at -z.
        Matrix4f place = RenderSystem.getModelViewMatrixCopy().rotateY(LEFT * Mth.DEG_TO_RAD).rotateX(UP * Mth.DEG_TO_RAD);
        var transform = writeTransform(place);
        draw(pass, STARS, transform, stars, starCount());
        draw(pass, HOLE, transform, picture, 1);
    }

    private static GpuBufferSlice writeTransform(Matrix4f place) {
        return RenderSystem.getDynamicUniforms().writeTransform(place, new Vector4f(1, 1, 1, 1));
    }

    private static void draw(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice transform, GpuBuffer buffer, int quads) {
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transform);
        pass.setVertexBuffer(0, buffer.slice());
        pass.setIndexBuffer(indices.getBuffer(quads * 6), indices.type());
        pass.drawIndexed(quads * 6, 1, 0, 0, 0);
    }

    private static RenderPipeline pipeline(String shader, VertexFormat format) {
        return RenderPipeline.builder()
            .withLocation(Spellbeasts.id("pipeline/" + shader))
            .withVertexShader(Spellbeasts.id("core/" + shader))
            .withFragmentShader(Spellbeasts.id("core/" + shader))
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withVertexBinding(0, format)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .build();
    }

    private static int starCount() {
        int count = 0;
        for (Layer layer : LAYERS) {
            count += layer.count;
        }
        return count;
    }

    private static void addStars(BufferBuilder builder) {
        RandomSource random = RandomSource.create(1);
        float hole = RADIUS * Mth.DEG_TO_RAD;
        for (Layer layer : LAYERS) {
            for (int i = 0; i < layer.count; i++) {
                // The hole bends the light of the stars around itself, which pushes them outwards.
                float from = (float) Math.acos(1 - 2 * random.nextDouble());
                float away = (from + Mth.sqrt(from * from + 6 * hole * hole)) / 2;
                away = Math.min(away, Mth.PI - 0.01F);
                float turns = Math.max(1, Math.round(90 / Math.pow(away / hole, 1.5)));
                float half = layer.size * (1 + random.nextFloat() * 0.8F);
                // Close to it they are drawn out along their way.
                float along = half * (1 + 5 * (float) Math.pow(hole / away, 2));
                float around = random.nextFloat() * Mth.TWO_PI;
                Vector3f out = new Vector3f(Mth.cos(around), Mth.sin(around), 0);
                Vector3f side = new Vector3f(-out.y, out.x, 0);
                Vector3f at = new Vector3f(out).mul(Mth.sin(away)).add(0, 0, -Mth.cos(away)).mul(FAR);
                Vector3f up = new Vector3f(out).mul(Mth.cos(away)).add(0, 0, Mth.sin(away)).mul(half);
                side.mul(along);
                addStar(builder, new Vector3f(at).sub(side).sub(up), turns, layer.color);
                addStar(builder, new Vector3f(at).sub(side).add(up), turns, layer.color);
                addStar(builder, new Vector3f(at).add(side).add(up), turns, layer.color);
                addStar(builder, new Vector3f(at).add(side).sub(up), turns, layer.color);
            }
        }
    }

    private static void addStar(BufferBuilder builder, Vector3f corner, float turns, int color) {
        builder.addVertex(corner.x, corner.y, corner.z).setUv(turns, 0).setColor(color);
    }

    /** The soft band of light that one sees from a dark place on Earth, in clouds and with dark dust in its middle. */
    private static void addMilkyWay(BufferBuilder builder) {
        // Along the band x goes from south over west to north. It tilts up in the west and dips below the horizon in the east.
        Matrix4f place = new Matrix4f().rotateZ(-MILKY_WAY_TILT * Mth.DEG_TO_RAD);
        RandomSource random = RandomSource.create(3);
        milkyWayCount = 0;
        for (int x = 0; x < MILKY_WAY_LONG; x++) {
            for (int y = 0; y < MILKY_WAY_WIDE; y++) {
                float along = (x + 0.5F) * MILKY_WAY_PIXEL, across = (y + 0.5F - MILKY_WAY_WIDE / 2F) * MILKY_WAY_PIXEL;
                float cloud = 0.5F * noise(along / 13, across / 7, 1) + 0.3F * noise(along / 5, across / 3, 2) + 0.2F * noise(along / 1.8F, across / 1.3F, 3);
                // It wanders a little, and is thicker in some places than in others.
                float off = across + 5 * (noise(along / 24, 0, 4) - 0.5F);
                float wide = 4.5F + 5 * noise(along / 18, 0, 5);
                float light = (float) Math.exp(-off * off / (wide * wide)) * (0.25F + 1.25F * cloud);
                float dust = (float) Math.exp(-Mth.square((off - 1.5F + 4 * (noise(along / 9, 0, 6) - 0.5F)) / 1.7F));
                light *= 1 - 0.85F * dust * Math.clamp(noise(along / 8, across / 4, 7) * 2.2F - 0.5F, 0.0F, 1.0F);
                // Nothing is left of it at both ends, nor at the edges of the band.
                light *= Mth.sin(along / (MILKY_WAY_LONG * MILKY_WAY_PIXEL) * Mth.PI);
                int shade = Math.round(light * 9 + random.nextFloat() * 0.8F - 0.4F);
                if (shade <= 0) {
                    continue;
                }
                int tint = noise(along / 15, across / 8, 8) < 0.5F ? 0xFF5E5A96 : 0xFF4A7C90;
                int color = ARGB.color(Math.min(shade * 17, 150), ARGB.srgbLerp(Math.min(shade / 9F, 1), tint, 0xFFF0E6EE));
                milkyWayCount++;
                addMilkyWayCorner(builder, place, x, y, color);
                addMilkyWayCorner(builder, place, x + 1, y, color);
                addMilkyWayCorner(builder, place, x + 1, y + 1, color);
                addMilkyWayCorner(builder, place, x, y + 1, color);
            }
        }
    }

    private static void addMilkyWayCorner(BufferBuilder builder, Matrix4f place, int x, int y, int color) {
        float along = (x - MILKY_WAY_LONG / 2F) * MILKY_WAY_PIXEL * Mth.DEG_TO_RAD;
        float up = (y - MILKY_WAY_WIDE / 2F) * MILKY_WAY_PIXEL * Mth.DEG_TO_RAD;
        float middle = MILKY_WAY_MIDDLE * Mth.DEG_TO_RAD;
        Vector3f at = place.transformPosition(new Vector3f(Mth.sin(along + middle) * Mth.cos(up), Mth.sin(up), -Mth.cos(along + middle) * Mth.cos(up)).mul(FAR));
        addStar(builder, at, 0, color);
    }

    /** Soft clouds, from 0 to 1. */
    private static float noise(float x, float y, int seed) {
        int left = Mth.floor(x), low = Mth.floor(y);
        float dx = (float) Mth.smoothstep(x - left), dy = (float) Mth.smoothstep(y - low);
        return Mth.lerp(dy, Mth.lerp(dx, dice(left, low, seed), dice(left + 1, low, seed)), Mth.lerp(dx, dice(left, low + 1, seed), dice(left + 1, low + 1, seed)));
    }

    private static float dice(int x, int y, int seed) {
        return RandomSource.create(Mth.getSeed(x, seed, y)).nextFloat();
    }

    private static void addPicture(BufferBuilder builder) {
        float half = PICTURE * (float) Math.tan(RADIUS * Mth.DEG_TO_RAD) * FAR;
        builder.addVertex(-half, -half, -FAR).setUv(-PICTURE, -PICTURE);
        builder.addVertex(half, -half, -FAR).setUv(PICTURE, -PICTURE);
        builder.addVertex(half, half, -FAR).setUv(PICTURE, PICTURE);
        builder.addVertex(-half, half, -FAR).setUv(-PICTURE, PICTURE);
    }

    private static GpuBuffer build(String name, VertexFormat format, int quads, Consumer<BufferBuilder> content) {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(format.getVertexSize() * quads * 4)) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, format);
            content.accept(builder);
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    private ColosseumSky() {
    }
}
