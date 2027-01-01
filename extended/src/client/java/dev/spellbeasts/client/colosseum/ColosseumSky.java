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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * The sky of the colosseum: a black hole above its gate, and stars everywhere that circle it, the closer ones faster. Both are flat
 * pictures on the sky. The hole is painted by black_hole.fsh, and circling_stars.vsh moves the stars.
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

    private static @Nullable GpuBuffer stars, picture;

    public static void render(RenderPass pass) {
        if (stars == null || picture == null) {
            stars = build("Colosseum stars", DefaultVertexFormat.POSITION_TEX_COLOR, starCount(), ColosseumSky::addStars);
            picture = build("Black hole", DefaultVertexFormat.POSITION_TEX, 1, ColosseumSky::addPicture);
        }
        // The hole is straight ahead at -z.
        Matrix4f place = RenderSystem.getModelViewMatrixCopy().rotateY(LEFT * Mth.DEG_TO_RAD).rotateX(UP * Mth.DEG_TO_RAD);
        var transform = RenderSystem.getDynamicUniforms().writeTransform(place, new Vector4f(1, 1, 1, 1));
        draw(pass, STARS, transform, stars, starCount());
        draw(pass, HOLE, transform, picture, 1);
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
