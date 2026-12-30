package dev.spellbeasts.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;

/** A print that lies flat on the ground and fades. The server renews it every second. */
final class PawprintParticle extends SingleQuadParticle {
    private static final int LIFETIME = 40;
    private final Quaternionf lying;

    /** {@code aheadX} and {@code aheadZ} say which way the print points, along the ground. */
    PawprintParticle(ClientLevel level, double x, double y, double z, double aheadX, double aheadZ,
                     ColorParticleOption color, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        setColor(color.getRed(), color.getGreen(), color.getBlue());
        quadSize = 0.38F;
        lifetime = LIFETIME;
        // Turned to where it points, then laid on its back.
        lying = new Quaternionf().rotationY((float) Math.atan2(-aheadX, -aheadZ)).rotateX((float) -Math.PI / 2);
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
        // Fades in and out, so that the renewed print on top of the old one doesn't flicker.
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
