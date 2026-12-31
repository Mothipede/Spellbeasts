package dev.spellbeasts.beast;

import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Pieces of ice in the air: the fans that Slow Winter shakes out of its coat one after another, or what bursts out of a wall of ice. */
public final class IceShards {
    private static final int FANS = 3;
    private static final int FAN_EVERY = 10;
    private static final int IN_FAN = 11;
    private static final float BETWEEN = 16.5F;
    private static final int IN_BURST = 10;
    private static final double SPEED = 0.6;
    /** They fly this high over the ground. */
    private static final double HEIGHT = 1;

    /** When the last fan flies, in ticks after the wind-up. */
    public static final int LAST_FAN = (FANS - 1) * FAN_EVERY;

    public static final ParticleOptions FROST = new DustParticleOptions(0xEAF9FE, 1.6F);
    public static final ParticleOptions ICE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());

    /** One piece of ice in the air. */
    private record Shard(Vec3 from, Vec3 way, int thrownAt) {
        private Vec3 at(int tick) {
            return from.add(way.scale(SPEED * (tick - thrownAt)));
        }
    }

    private final Fighter bear;
    private final Attack shake;
    private final @Nullable FanStart onFan;
    private final List<Shard> shards = new ArrayList<>();

    /** Makes the noise of a fan that is about to fly, and whatever else belongs to it. The first has number 0. */
    public interface FanStart {
        void start(ServerLevel level, int fan);
    }

    public IceShards(Fighter bear, Attack shake, FanStart onFan) {
        this.bear = bear;
        this.shake = shake;
        this.onFan = onFan;
    }

    /** Without fans. Pieces only fly after a {@link #burst}. */
    public IceShards(Fighter bear, Attack pieces) {
        this.bear = bear;
        this.shake = pieces;
        this.onFan = null;
    }

    /** Pieces to all sides from here, one of them the way the bear looks. */
    public void burst(Vec3 from, int tick) {
        for (int i = 0; i < IN_BURST; i++) {
            shards.add(new Shard(from.add(0, HEIGHT, 0), bear.aim().yRot(i * Mth.TWO_PI / IN_BURST), tick));
        }
    }

    /** Call this in each tick of the attack. */
    public void tick(ServerLevel level, int tick) {
        if (tick == 0) {
            shards.clear();
        }
        int since = tick - shake.windUp();
        if (onFan != null && since >= 0 && since % FAN_EVERY == 0 && since / FAN_EVERY < FANS) {
            onFan.start(level, since / FAN_EVERY);
            throwFan(tick, since / FAN_EVERY);
        }
        if (shards.isEmpty()) {
            return;
        }
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, bear.getBoundingBox().inflate(shake.reach() + 1), bear::mayStrike);
        shards.removeIf(shard -> {
            Vec3 before = shard.at(tick);
            Vec3 now = shard.at(tick + 1);
            if (now.distanceTo(shard.from) > shake.reach() || hits(level, before, now, victims)) {
                return true;
            }
            WarningParticles.send(level, FROST, now.x, now.y, now.z, 2, 0.05, 0.05, 0.05, 0);
            level.sendParticles(ICE, now.x, now.y, now.z, 1, 0, 0, 0, 0);
            return false;
        });
    }

    /** Every second fan is turned by half a gap, so that it flies through the gaps of the one before. */
    private void throwFan(int tick, int fan) {
        // The next fan can hurt someone again who was hit by the last.
        bear.nextStrike();
        double middle = (IN_FAN - 1) / 2.0 + (fan % 2 == 0 ? 0 : 0.5);
        for (int i = 0; i < IN_FAN; i++) {
            Vec3 way = bear.aim().yRot((float) (i - middle) * BETWEEN * Mth.DEG_TO_RAD);
            shards.add(new Shard(bear.position().add(0, HEIGHT, 0), way, tick));
        }
    }

    /** Whether a shard ends on this part of its way, at a wall or at somebody. */
    private boolean hits(ServerLevel level, Vec3 from, Vec3 to, List<LivingEntity> victims) {
        if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bear)).getType() != HitResult.Type.MISS) {
            return true;
        }
        for (LivingEntity victim : victims) {
            AABB body = victim.getBoundingBox().inflate(0.15);
            if (body.contains(from) || body.clip(from, to).isPresent()) {
                bear.strike(victim, shake);
                return true;
            }
        }
        return false;
    }
}
