package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.util.WarningParticles;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The four bells of one fight: which can be rung, which rest after ringing, and which are wrapped in silk. */
final class Bells {
    /** How long a bell rests once it has been rung. */
    static final int REST = 20 * 20;
    /** So many blows tear the silk off. */
    static final int BLOWS = 3;
    /** Blocks from below a bell to someone who can ring it. */
    private static final double RINGS_FROM = 5;
    private static final int HUM_EVERY = 40;
    /** Each bell hums its own note, so a player learns to hear which one it is. */
    private static final float[] PITCHES = {0.7F, 0.94F, 1.19F, 1.5F};

    private final ServerLevel level;
    private final List<Bell> all;

    /** One bell in the world. */
    static final class Bell {
        final BlockPos pos;
        private final float pitch;
        private int rest;
        private int blows;

        private Bell(BlockPos pos, float pitch) {
            this.pos = pos;
            this.pitch = pitch;
        }

        /** Whether something here would hear it. Only the distance along the floor counts, as the ring on the floor shows. */
        boolean reaches(Vec3 point) {
            return Mth.square(point.x - pos.getX() - 0.5) + Mth.square(point.z - pos.getZ() - 0.5)
                    <= Mth.square(TheQuietOneArena.REACH);
        }
    }

    Bells(ServerLevel level, Arena arena) {
        this.level = level;
        all = TheQuietOneArena.BELLS.stream()
                .map(plan -> new Bell(arena.at(plan.getX(), plan.getY(), plan.getZ()), PITCHES[TheQuietOneArena.BELLS.indexOf(plan)]))
                .toList();
    }

    @Nullable Bell at(BlockPos pos) {
        return all.stream().filter(bell -> bell.pos.equals(pos)).findFirst().orElse(null);
    }

    /** The bells that one of these players is close enough to ring. */
    List<Bell> near(List<ServerPlayer> players) {
        return all.stream().filter(bell -> players.stream()
                .anyMatch(player -> player.position().closerThan(Vec3.atBottomCenterOf(bell.pos.below(2)), RINGS_FROM))).toList();
    }

    List<Bell> ready() {
        return all.stream().filter(this::isReady).toList();
    }

    boolean isReady(Bell bell) {
        return bell.rest == 0 && !isWrapped(bell);
    }

    long countWrapped() {
        return all.stream().filter(this::isWrapped).count();
    }

    boolean isWrapped(Bell bell) {
        return level.getBlockState(bell.pos).getValueOrElse(QuietBellBlock.SILK, false);
    }

    /** @param hums whether this bell has something in its reach that makes it hum */
    void tick(Predicate<Bell> hums) {
        for (Bell bell : all) {
            if (bell.rest > 0 && --bell.rest == 0) {
                showReady(bell);
                play(bell, TheQuietOneModule.HUM, 0.6F);
            }
            // Two bells never hum at once: together they would only be a noise.
            if ((level.getGameTime() + all.indexOf(bell) * 10) % HUM_EVERY == 0 && isReady(bell) && hums.test(bell)) {
                play(bell, TheQuietOneModule.HUM, 1.5F);
                // For those who can't hear it. The first number of a note is its colour.
                WarningParticles.send(level, ParticleTypes.NOTE, bell.pos.getX() + 0.5, bell.pos.getY() - 0.1,
                        bell.pos.getZ() + 0.5, 0, bell.pitch / 1.5, 0, 0, 1);
            }
        }
    }

    void startRest(Bell bell) {
        bell.rest = REST;
        showReady(bell);
    }

    void wrap(Bell bell) {
        bell.blows = 0;
        setSilk(bell, true);
        play(bell, TheQuietOneModule.WRAP, 1.5F);
    }

    /** One blow against the silk. The last one tears it off. */
    void tear(Bell bell) {
        play(bell, TheQuietOneModule.TEAR, 1);
        level.sendParticles(ParticleTypes.CLOUD, bell.pos.getX() + 0.5, bell.pos.getY() + 0.4, bell.pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
        if (++bell.blows >= BLOWS) {
            setSilk(bell, false);
        }
    }

    /** Leaves them the way they hang while the moth sleeps. */
    void reset() {
        for (Bell bell : all) {
            bell.rest = 0;
            setSilk(bell, false);
        }
    }

    private void setSilk(Bell bell, boolean silk) {
        // What is unloaded is mended before the next fight. Loading it here could hold up the server.
        if (!level.isLoaded(bell.pos)) {
            return;
        }
        BlockState state = level.getBlockState(bell.pos);
        if (state.getValueOrElse(QuietBellBlock.SILK, silk) != silk) {
            level.setBlock(bell.pos, state.setValue(QuietBellBlock.SILK, silk), Block.UPDATE_CLIENTS);
        }
        showReady(bell);
    }

    /** The lamp over the bell burns while it can be rung. */
    private void showReady(Bell bell) {
        BlockPos lamp = bell.pos.above();
        BlockState state = level.getBlockState(lamp);
        boolean lit = isReady(bell);
        if (state.getBlock() instanceof CopperBulbBlock && state.getValue(CopperBulbBlock.LIT) != lit) {
            level.setBlock(lamp, state.setValue(CopperBulbBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    /** As the voice of a monster, because the sounds of blocks are hushed in this room. */
    void play(Bell bell, SoundEvent sound, float volume) {
        level.playSound(null, bell.pos, sound, SoundSource.HOSTILE, volume, sound == TheQuietOneModule.HUM ? bell.pitch : 1);
    }
}
