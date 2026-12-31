package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.colosseum.Island;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** One island that blows up, on this player's computer only. The server just takes its blocks away behind the light. */
final class IslandBlast {
    private static final int LASTS = 90;
    private static final int CHUNKS = 56;
    /** The seed of an explosion of TNT makes six clouds a tick for eight ticks. */
    private static final int TNT_TICKS = 8;
    private static final int TNT_CLOUDS = 6;
    private static final float TNT_SIZE = 6;
    private static final int FIRE_TICKS = 12;

    /** A block that flies off and tumbles. */
    private static final class Chunk {
        private final BlockState state;
        private final Quaternionf turn = new Quaternionf();
        private final float spinX, spinY, size;
        private Vec3 at, last, speed;

        private Chunk(BlockState state, Vec3 at, Vec3 speed, RandomSource random) {
            this.state = state;
            this.at = last = at;
            this.speed = speed;
            spinX = random.nextFloat() * 0.5F - 0.25F;
            spinY = random.nextFloat() * 0.5F - 0.25F;
            size = 1 + random.nextFloat() * 1.6F;
        }
    }

    private final ClientLevel level;
    private final Island island;
    private final boolean isLikeTnt;
    private final RandomSource random = RandomSource.create();
    private final List<Chunk> chunks = new ArrayList<>();
    private int age;

    IslandBlast(ClientLevel level, Island island, boolean isLikeTnt) {
        this.level = level;
        this.island = island;
        this.isLikeTnt = isLikeTnt;
        Vec3 heart = island.heart();
        // Loud enough to be heard in the whole arena, and at once instead of when the sound would arrive.
        level.playLocalSound(heart.x, heart.y, heart.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 14, 0.55F, false);
        if (isLikeTnt) {
            return;
        }
        level.playLocalSound(heart.x, heart.y, heart.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 14, 0.5F, false);
        // The game's own lightning lights up everything in the same way.
        level.setSkyFlashTime(3);
        List<BlockPos> places = new ArrayList<>(island.blocks().keySet());
        for (int i = 0; i < CHUNKS; i++) {
            BlockPos pos = places.get(random.nextInt(places.size()));
            BlockState state = island.blocks().get(pos);
            if (!state.canOcclude()) {
                continue;
            }
            Vec3 at = Vec3.atCenterOf(pos);
            Vec3 out = at.subtract(heart).normalize().add(0, 0.35, 0);
            chunks.add(new Chunk(state, at, out.scale(0.7 + random.nextDouble() * 0.9), random));
        }
        ring(heart);
    }

    int age() {
        return age;
    }

    boolean isLikeTnt() {
        return isLikeTnt;
    }

    Island island() {
        return island;
    }

    /** Whether there is still something to see. */
    boolean tick() {
        Vec3 heart = island.heart();
        if (isLikeTnt && age < TNT_TICKS) {
            for (int i = 0; i < TNT_CLOUDS; i++) {
                cloud(ParticleTypes.EXPLOSION, heart.add(somewhere(island.radius)), Vec3.ZERO, TNT_SIZE);
            }
        } else if (!isLikeTnt && age < FIRE_TICKS) {
            // Grows from the heart outward: white inside, and in the color of fire where it is older.
            float old = (float) age / FIRE_TICKS;
            for (int i = 0; i < 12; i++) {
                Particle fire = cloud(ParticleTypes.EXPLOSION, heart.add(somewhere(island.radius * (0.3 + 0.95 * old))), Vec3.ZERO, 5 + 5 * random.nextFloat());
                float heat = Math.clamp(1.25F - old - random.nextFloat() * 0.5F, 0, 1);
                tint(fire, 1, 0.42F + 0.58F * heat, 0.12F + 0.85F * heat * heat);
            }
            if (age % 2 == 0) {
                smoke(12);
            }
        }
        for (Chunk chunk : chunks) {
            chunk.last = chunk.at;
            chunk.at = chunk.at.add(chunk.speed);
            chunk.speed = chunk.speed.scale(0.985).add(0, -0.03, 0);
            if (age < 34 && age % 2 == 0) {
                Particle trail = cloud(age < 14 ? ParticleTypes.FLAME : ParticleTypes.POOF, chunk.at, Vec3.ZERO, age < 14 ? 6 : 5);
                if (age >= 14) {
                    tint(trail, 0.45F, 0.4F, 0.38F);
                }
            }
        }
        return ++age < LASTS;
    }

    private Vec3 somewhere(double reach) {
        return new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize().scale(reach * Math.cbrt(random.nextDouble()));
    }

    /** A ring of dust that runs outward, level with the island, until it reaches the arena. */
    private void ring(Vec3 heart) {
        for (int i = 0; i < 90; i++) {
            double angle = i * Mth.TWO_PI / 90;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Particle dust = cloud(ParticleTypes.CLOUD, heart.add(out.scale(8)), out.scale(3.2), 16);
            if (dust != null) {
                dust.setLifetime(24 + random.nextInt(10));
            }
        }
    }

    /** What still hangs in the air when the fire is out. */
    private void smoke(int puffs) {
        for (int i = 0; i < puffs; i++) {
            Vec3 out = somewhere(island.radius * 0.9);
            Particle puff = cloud(ParticleTypes.POOF, island.heart().add(out), out.scale(0.012).add(0, 0.03, 0), 22 + random.nextInt(14));
            if (puff != null) {
                puff.setLifetime(35 + random.nextInt(40));
                float gray = 0.28F + random.nextFloat() * 0.22F;
                tint(puff, gray * 1.1F, gray, gray * 0.95F);
            }
        }
    }

    private static void tint(@Nullable Particle particle, float red, float green, float blue) {
        if (particle instanceof SingleQuadParticle quad) {
            quad.setColor(red, green, blue);
        }
    }

    /** Null if the player has turned particles down. */
    private @Nullable Particle cloud(ParticleOptions type, Vec3 at, Vec3 speed, float size) {
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(type, at.x, at.y, at.z, 0, 0, 0);
        if (particle != null) {
            particle.scale(size);
            particle.setParticleSpeed(speed.x, speed.y, speed.z);
        }
        return particle;
    }

    void draw(SubmitNodeCollector collector, PoseStack pose, Vec3 camera, float partial) {
        for (Chunk chunk : chunks) {
            Vec3 at = chunk.last.lerp(chunk.at, partial).subtract(camera);
            BlockPos pos = BlockPos.containing(chunk.at);
            MovingBlockRenderState state = new MovingBlockRenderState();
            state.randomSeedPos = pos;
            state.blockPos = pos;
            state.blockState = chunk.state;
            state.biome = level.getBiome(pos);
            state.cardinalLighting = level.cardinalLighting();
            state.lightEngine = level.getLightEngine();
            float time = age + partial, size = chunk.size * Math.min(1, (LASTS - time) / 25);
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.rotate(chunk.turn.rotationXYZ(chunk.spinX * time, chunk.spinY * time, 0));
            pose.scale(size, size, size);
            pose.translate(-0.5, -0.5, -0.5);
            collector.submitMovingBlock(pose, state, 0);
            pose.popPose();
        }
    }
}
