package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * The stars above, below and all around the colosseum. There are far more than in the Overworld, in the colors that shine in an
 * End portal, and most of the faint ones lie in a band across the sky. They turn so slowly that one hardly sees it.
 */
public final class ColosseumSky {
    /** @param size half as wide as the smallest @param inBand which part of them lies in the band */
    private record Layer(int count, float size, float inBand, Vector4f color, int seed) {
    }

    private static final Layer[] LAYERS = {
        new Layer(5200, 0.07F, 0.72F, new Vector4f(0.46F, 0.46F, 0.52F, 1), 1),
        new Layer(1500, 0.12F, 0.35F, new Vector4f(0.85F, 0.85F, 0.9F, 1), 2),
        new Layer(420, 0.15F, 0.5F, new Vector4f(0.32F, 0.72F, 0.68F, 1), 3),
        new Layer(300, 0.15F, 0.5F, new Vector4f(0.62F, 0.44F, 0.8F, 1), 4),
        new Layer(130, 0.24F, 0.2F, new Vector4f(1, 0.97F, 0.9F, 1), 5)};
    private static final float FAR = 100;
    private static final float DEGREES_PER_TICK = 0.0015F;

    private static @Nullable GpuBuffer @Nullable [] buffers;

    public static void render(RenderPass pass) {
        if (buffers == null) {
            buffers = new GpuBuffer[LAYERS.length];
            for (int i = 0; i < LAYERS.length; i++) {
                buffers[i] = build(LAYERS[i]);
            }
        }
        float turn = Minecraft.getInstance().level.getGameTime() % 240000 * DEGREES_PER_TICK * Mth.DEG_TO_RAD;
        Matrix4f place = RenderSystem.getModelViewMatrixCopy().rotateXYZ(0.5F, turn, 0.35F);
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.STARS)), pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        for (int i = 0; i < LAYERS.length; i++) {
            int count = LAYERS[i].count * 6;
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(place, LAYERS[i].color));
            pass.setVertexBuffer(0, buffers[i].slice());
            pass.setIndexBuffer(indices.getBuffer(count), indices.type());
            pass.drawIndexed(count, 1, 0, 0, 0);
        }
    }

    private static GpuBuffer build(Layer layer) {
        RandomSource random = RandomSource.create(layer.seed);
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(DefaultVertexFormat.POSITION.getVertexSize() * layer.count * 4)) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
            for (int i = 0; i < layer.count; i++) {
                Vector3f at = new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian());
                if (random.nextFloat() < layer.inBand) {
                    at.y *= 0.16F;
                }
                at.normalize(FAR);
                float size = layer.size * (1 + random.nextFloat() * 0.8F);
                Matrix3f turn = new Matrix3f().rotateTowards(new Vector3f(at).negate(), new Vector3f(0, 1, 0)).rotateZ(random.nextFloat() * Mth.TWO_PI);
                builder.addVertex(new Vector3f(size, -size, 0).mul(turn).add(at));
                builder.addVertex(new Vector3f(size, size, 0).mul(turn).add(at));
                builder.addVertex(new Vector3f(-size, size, 0).mul(turn).add(at));
                builder.addVertex(new Vector3f(-size, -size, 0).mul(turn).add(at));
            }
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Colosseum stars", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    private ColosseumSky() {
    }
}
