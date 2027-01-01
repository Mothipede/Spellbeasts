package dev.spellbeasts.client.gate;

import dev.spellbeasts.gate.GateModule;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/** One of the old runes, which rises out of the portal, sways a little and fades. */
public final class PortalRuneParticle extends SingleQuadParticle {
    /** From the red of the key blocks to the pale stars in the portal. */
    private static final int[] COLORS = {0xD62A22, 0xEE4431, 0xEE4431, 0xFF7C58, 0xFF7C58, 0xFFD9A8};
    private static final int FADES_IN = 8;
    private static final int FADES_OUT = 25;

    private final double swaysFrom;

    private PortalRuneParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite, RandomSource random) {
        super(level, x, y, z, sprite);
        int color = COLORS[random.nextInt(COLORS.length)];
        setColor(ARGB.red(color) / 255F, ARGB.green(color) / 255F, ARGB.blue(color) / 255F);
        quadSize = 0.1F + 0.06F * random.nextFloat();
        lifetime = 50 + random.nextInt(30);
        yd = 0.018 + 0.016 * random.nextDouble();
        swaysFrom = random.nextDouble() * Math.TAU;
    }

    public static void register() {
        ParticleProviderRegistry.getInstance().register(GateModule.PORTAL_RUNE, sprites ->
            (type, level, x, y, z, speedX, speedY, speedZ, random) -> new PortalRuneParticle(level, x, y, z, sprites.get(random), random));
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        y += yd;
        x += 0.006 * Math.sin(swaysFrom + age * 0.1);
        z += 0.006 * Math.cos(swaysFrom + age * 0.1);
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        float now = age + partialTick;
        setAlpha(Math.clamp(Math.min(now / FADES_IN, (lifetime - now) / FADES_OUT), 0, 1));
        super.extract(state, camera, partialTick);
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
