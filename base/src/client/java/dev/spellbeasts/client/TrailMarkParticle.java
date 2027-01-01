package dev.spellbeasts.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;

/** A pawprint or a rune that lies flat on the ground, or on the face of a cliff, and fades. The server renews it every second. */
public final class TrailMarkParticle extends SingleQuadParticle {
    private static final int LIFETIME = 40;
    private final Quaternionf lying;

    /**
     * @param size   half of its width, in blocks
     * @param aheadX with {@code aheadZ} which way it points, along the ground
     * @param slope  how steeply it points up, as an angle: 0 on the ground, half of pi on the face of a cliff
     */
    public TrailMarkParticle(ClientLevel level, double x, double y, double z, double aheadX, double slope, double aheadZ, float size,
                     ColorParticleOption color, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        setColor(color.getRed(), color.getGreen(), color.getBlue());
        quadSize = size;
        lifetime = LIFETIME;
        // Turned to where it points, then laid on its back as far as the slope asks.
        lying = new Quaternionf().rotationY((float) Math.atan2(-aheadX, -aheadZ)).rotateX((float) (slope - Math.PI / 2));
    }

    @Override
    public void tick() {
        // Only grows older. The usual tick would let it fall and move.
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        // Fades in and out, so that the renewed one on top of the old one doesn't flicker.
        setAlpha((float) Math.sin(Math.PI * Math.min((age + partialTick) / lifetime, 1)));
        extractRotatedQuad(state, camera, lying, partialTick);
    }

    @Override
    public int getLightCoords(float partialTick) {
        // Lit like the ground, but never so dark that it can't be found at night.
        return LightCoordsUtil.max(super.getLightCoords(partialTick), LightCoordsUtil.pack(9, 0));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }
}
