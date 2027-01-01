package dev.spellbeasts.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A letter of a map's trail, or a small one over a pawprint. It glows, rises slowly and fades, and the server sends the next one before it is gone. */
final class RuneParticle extends SingleQuadParticle {
    private static final int LIFETIME = 36;
    private static final double RISE = 0.012;
    private static final float SHADE = 0.25F;

    private final float tremble;

    /**
     * @param size   how large it is from nearby
     * @param danger from 0 to 1, how much it trembles
     */
    RuneParticle(ClientLevel level, double x, double y, double z, float size, double danger, ColorParticleOption color, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        setColor(color.getRed(), color.getGreen(), color.getBlue());
        tremble = (float) danger * 0.25F;
        // Larger far away, or the thin letters couldn't be seen there.
        double away = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(new Vec3(x, y, z));
        quadSize = size * (float) Math.clamp(away / 7, 1, 2.5);
        lifetime = LIFETIME;
    }

    @Override
    public void tick() {
        yo = y;
        y += RISE;
        oRoll = roll;
        roll = (random.nextFloat() - 0.5F) * 2 * tremble;
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        setAlpha((float) Math.sin(Math.PI * Math.min((age + partialTick) / lifetime, 1)));
        super.extract(state, camera, partialTick);
    }

    /** Seen from the camera. Behind the letter comes its shadow, one pixel lower and to the right as in the game's texts, or pale letters couldn't be read on snow and sand. */
    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partialTick) {
        float pixel = quadSize / 4;
        Vector3f shadow = rotation.transform(new Vector3f(pixel, -pixel, 0)).add(x, y, z).mul(1.005F);
        float red = rCol;
        float green = gCol;
        float blue = bCol;
        setColor(red * SHADE, green * SHADE, blue * SHADE);
        super.extractRotatedQuad(state, rotation, shadow.x, shadow.y, shadow.z, partialTick);
        setColor(red, green, blue);
        super.extractRotatedQuad(state, rotation, x, y, z, partialTick);
    }

    @Override
    public int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }
}
