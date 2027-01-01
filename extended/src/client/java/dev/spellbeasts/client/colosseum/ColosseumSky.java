package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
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
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.spellbeasts.Spellbeasts;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * The sky of the colosseum: a black hole above its gate, stars everywhere that circle it, the closer ones faster, and a
 * Milky Way on the other side. All are flat pictures on the sky. The hole is painted by black_hole.fsh, and circling_stars.vsh moves the stars.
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

    private static @Nullable GpuBuffer stars, picture, milkyWay, black;
    private static int milkyWaySquares;

    /** Draws it before the world, like the game does with its own sky. */
    public static void render(RenderPass pass) {
        render(pass, RenderSystem.getModelViewMatrixCopy());
    }

    /**
     * Draws it into a finished picture, wherever no block or creature is. Shader packs paint a sky with a sun and clouds over ours,
     * so with one this comes after it. The light and the shadows of the pack stay.
     */
    public static void renderOver(RenderTarget target, Matrix4fc view) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Colosseum sky", RenderPassLayouts.COLOR_DEPTH,
            target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            render(pass, new Matrix4f(view));
        }
    }

    private static void render(RenderPass pass, Matrix4f view) {
        buildAll();
        draw(pass, STARS, writeTransform(view), black, 6);
        draw(pass, STARS, writeTransform(view), milkyWay, milkyWaySquares);
        // The hole is straight ahead at -z.
        var transform = writeTransform(view.rotateY(LEFT * Mth.DEG_TO_RAD).rotateX(UP * Mth.DEG_TO_RAD));
        draw(pass, STARS, transform, stars, starCount());
        draw(pass, HOLE, transform, picture, 1);
    }

    private static void buildAll() {
        if (stars == null) {
            stars = build("Colosseum stars", DefaultVertexFormat.POSITION_TEX_COLOR, starCount(), ColosseumSky::addStars);
            picture = build("Black hole", DefaultVertexFormat.POSITION_TEX, 1, ColosseumSky::addPicture);
            milkyWay = build("Milky Way", DefaultVertexFormat.POSITION_TEX_COLOR, MilkyWay.SQUARES, builder -> milkyWaySquares = MilkyWay.add(builder, FAR));
            black = build("Black behind the stars", DefaultVertexFormat.POSITION_TEX_COLOR, 6, ColosseumSky::addBlack);
        }
    }

    private static GpuBufferSlice writeTransform(Matrix4fc place) {
        // The game keeps the matrix it gets, so it must not be one that is turned further afterwards.
        return RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(place), new Vector4f(1, 1, 1, 1));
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
            // The shaders put it as far away as anything can be, so it only shows where nothing else is.
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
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

    /** Black all around, as a box that is seen from inside. The sky color of the dimension is only there for shader packs, which light the shadows with it. */
    private static void addBlack(BufferBuilder builder) {
        for (Direction side : Direction.values()) {
            Vector3f out = side.step(), right = side.getAxis().isVertical() ? new Vector3f(1, 0, 0) : new Vector3f(out).cross(0, 1, 0);
            Vector3f up = new Vector3f(right).cross(out);
            addStar(builder, new Vector3f(out).sub(right).sub(up).mul(FAR), 0, 0xFF000000);
            addStar(builder, new Vector3f(out).add(right).sub(up).mul(FAR), 0, 0xFF000000);
            addStar(builder, new Vector3f(out).add(right).add(up).mul(FAR), 0, 0xFF000000);
            addStar(builder, new Vector3f(out).sub(right).add(up).mul(FAR), 0, 0xFF000000);
        }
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
