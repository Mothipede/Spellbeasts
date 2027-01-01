package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.boss.Arena;
import java.util.Comparator;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The four campfires of one fight. The blocks say which of them burn, because a burning arrow can light one again too. */
final class Fires {
    /** How long one stays out before it flares up by itself. */
    static final int OUT_FOR = 20 * 20;
    private static final int COUNT = SlowWinterArena.FIRES.size();

    private final ServerLevel level;
    private final Arena arena;
    /** For each fire, how many ticks until it burns again; 0 while it burns. */
    private final int[] out = new int[COUNT];

    Fires(ServerLevel level, Arena arena) {
        this.level = level;
        this.arena = arena;
    }

    void tick() {
        for (int i = 0; i < COUNT; i++) {
            if (out[i] > 0) {
                if (--out[i] == 0) {
                    setBurning(i, true);
                }
            } else if (!isBurning(i)) {
                // A player has put it out, with a shovel or a splash of water.
                out[i] = OUT_FOR;
            }
        }
    }

    boolean isBurning(int fire) {
        return CampfireBlock.isLitCampfire(level.getBlockState(at(fire)));
    }

    /** Puts out what lies in this cone, but never the last fire: without one nobody could heat a blade any more. */
    void blowOut(Vec3 from, Vec3 aim, double reach, double degrees) {
        double limit = Math.cos(Math.toRadians(degrees / 2));
        for (int i = 0; i < COUNT; i++) {
            Vec3 to = Vec3.atBottomCenterOf(at(i)).subtract(from).multiply(1, 0, 1);
            if (to.length() <= reach && to.normalize().dot(aim) >= limit && isBurning(i) && burning() > 1) {
                blowOut(i);
            }
        }
    }

    /** Puts out this many of those that burn, the nearest first, but never the last one. */
    void blowOutNearest(Vec3 from, int count) {
        IntStream.range(0, COUNT).filter(this::isBurning).boxed()
                .sorted(Comparator.comparingDouble(i -> Vec3.atBottomCenterOf(at(i)).distanceToSqr(from)))
                .limit(Math.max(0, Math.min(count, burning() - 1))).forEach(this::blowOut);
    }

    private void blowOut(int fire) {
        out[fire] = OUT_FOR;
        setBurning(fire, false);
    }

    private int burning() {
        int burning = 0;
        for (int i = 0; i < COUNT; i++) {
            burning += isBurning(i) ? 1 : 0;
        }
        return burning;
    }

    /** Lights those that are still out, after a fight. */
    void reset() {
        for (int i = 0; i < COUNT; i++) {
            // What is unloaded is mended before the next fight. Loading it here could hold up the server.
            if (out[i] > 0 && level.isLoaded(at(i))) {
                setBurning(i, true);
            }
            out[i] = 0;
        }
    }

    private BlockPos at(int fire) {
        BlockPos plan = SlowWinterArena.FIRES.get(fire);
        return arena.at(plan.getX(), plan.getY(), plan.getZ());
    }

    private void setBurning(int fire, boolean burns) {
        BlockPos pos = at(fire);
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CampfireBlock) || state.getValue(CampfireBlock.LIT) == burns) {
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, burns));
        level.playSound(null, pos, burns ? SlowWinterModule.FIRE_LIT : SlowWinterModule.FIRE_OUT, SoundSource.BLOCKS, 2, 1);
        level.sendParticles(burns ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                20, 0.25, 0.2, 0.25, 0.03);
    }
}
