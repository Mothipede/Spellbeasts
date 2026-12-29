package dev.spellbeasts.client.beast.gonecat;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/** A print of the unseen cat: small, not glowing like the tracks of a hunt, and it stays for a while before it fades. */
final class CatPrintParticle extends SingleQuadParticle {
    private static final int LIFETIME = 100;
    private static final int FADES_FOR = 50;
    /** Bright enough to follow at night, and not so bright that it glows. */
    private static final int LEAST_LIGHT = 5;

    private final Quaternionf rotation;

    /** @param yaw which way the toes point, in radians */
    private CatPrintParticle(ClientLevel level, double x, double y, double z, float yaw, boolean pale, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        rotation = new Quaternionf().rotationY(Mth.PI - yaw).rotateX(-Mth.HALF_PI);
        lifetime = LIFETIME;
        quadSize = 0.09F;
        hasPhysics = false;
        if (pale) {
            setColor(0.72F, 0.75F, 0.8F);
        } else {
            setColor(0.1F, 0.1F, 0.12F);
        }
    }

    @Override
    public void extract(QuadParticleRenderState renderState, Camera camera, float partialTicks) {
        setAlpha(0.75F * Math.clamp((lifetime - age - partialTicks) / FADES_FOR, 0, 1));
        extractRotatedQuad(renderState, camera, rotation, partialTicks);
    }

    @Override
    public int getLightCoords(float partialTicks) {
        int light = super.getLightCoords(partialTicks);
        return LightCoordsUtil.withBlock(light, Math.max(LEAST_LIGHT, LightCoordsUtil.block(light)));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    /** Makes prints from {@link dev.spellbeasts.beast.gonecat.GoneCatModule#PRINT}, which says what the "speeds" mean. */
    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double yaw, double tone, double unused, RandomSource random) {
            return new CatPrintParticle(level, x, y, z, (float) yaw, tone > 0, sprites.get(random));
        }
    }
}
