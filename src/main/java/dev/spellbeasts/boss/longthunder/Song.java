package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.lightning.Lightning;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Long Thunder's trick. The clouds light up one after another; then the players use the rods in the same order. If they
 * get it right, the bolt runs through the rods into the bird.
 */
final class Song {
    /** Ticks from the start of a new phase to the first song, and from the end of one song to the next. */
    static final int FIRST = 8 * 20;
    static final int PAUSE = 12 * 20;
    /** Before the first note, for the bird to rise and the players to look up. */
    static final int LEAD = 15;
    static final int NOTE_EVERY = 16;
    /** Time to answer: this much, and more for each note, because each one is a run across the roof. */
    private static final int ANSWER = 4 * 20;
    private static final int ANSWER_FOR_EACH = 2 * 20;

    private final LongThunder bird;
    /** The numbers of the rods, in order. Empty between two songs. */
    private final List<Integer> notes = new ArrayList<>();
    /** Ticks since the song began, or below 0 how long it is until the next. */
    private int tick = -FIRST;
    private int answered;

    Song(LongThunder bird) {
        this.bird = bird;
    }

    /** Whether the clouds are lighting up right now. */
    boolean isPlaying() {
        return !notes.isEmpty() && tick < length();
    }

    /** Whether the players may answer now. */
    boolean isAnswering() {
        return !notes.isEmpty() && !isPlaying();
    }

    /** The song that is going on, or an empty list. */
    List<Integer> notes() {
        return List.copyOf(notes);
    }

    private int length() {
        return LEAD + notes.size() * NOTE_EVERY;
    }

    void tick(ServerLevel level) {
        if (notes.isEmpty()) {
            if (tick < 0) {
                tick++;
            } else if (bird.currentAttack() == null) {
                begin(level);
            }
            return;
        }
        int sinceFirst = tick - LEAD;
        if (sinceFirst >= 0 && sinceFirst % NOTE_EVERY == 0 && sinceFirst / NOTE_EVERY < notes.size()) {
            int number = notes.get(sinceFirst / NOTE_EVERY);
            BlockPos cloud = LongThunderArena.cloud(bird.roof(), number);
            StormCloudBlock.light(level, cloud);
            // Down to its rod, for those who don't look up.
            Lightning.arc(level, Vec3.atCenterOf(cloud), Vec3.atCenterOf(LongThunderArena.rod(bird.roof(), number)));
        }
        tick++;
        if (tick == length()) {
            play(level, LongThunderModule.YOUR_TURN);
        } else if (tick >= length() + ANSWER + ANSWER_FOR_EACH * notes.size()) {
            fail(level);
        }
    }

    private void begin(ServerLevel level) {
        tick = 0;
        answered = 0;
        for (int i = 0; i < 2 + bird.phase(); i++) {
            int note = 1 + level.getRandom().nextInt(LongThunderArena.RODS);
            if (i > 0 && note == notes.get(i - 1)) {
                // Never the same twice in a row: that would look like one long note.
                note = note % LongThunderArena.RODS + 1;
            }
            notes.add(note);
        }
        lowerRods(level);
        play(level, LongThunderModule.CALL);
    }

    /** A player has used this rod. */
    void answer(ServerLevel level, int number) {
        // The same rod again is a slip of the finger, because no song asks for that.
        if (!isAnswering() || answered > 0 && notes.get(answered - 1) == number) {
            return;
        }
        if (notes.get(answered) != number) {
            fail(level);
        } else if (++answered == notes.size()) {
            solve(level);
        }
    }

    private void solve(ServerLevel level) {
        Vec3 from = null;
        for (int number : notes) {
            Vec3 rod = Vec3.atCenterOf(LongThunderArena.rod(bird.roof(), number).above());
            if (from != null) {
                Lightning.arc(level, from, rod);
            }
            from = rod;
        }
        Lightning.arc(level, from, bird.getEyePosition());
        stop(level, PAUSE);
        bird.strikeDown(level);
    }

    private void fail(ServerLevel level) {
        play(level, LongThunderModule.WRONG);
        stop(level, PAUSE);
    }

    /** Ends the song that may be going on. The next one comes after this many ticks. */
    void stop(ServerLevel level, int pause) {
        if (!notes.isEmpty()) {
            notes.clear();
            lowerRods(level);
        }
        tick = -pause;
    }

    private void lowerRods(ServerLevel level) {
        Arena arena = bird.roof();
        for (int number = 1; number <= LongThunderArena.RODS; number++) {
            StormRodBlock.setRaised(level, LongThunderArena.rod(arena, number), false);
        }
    }

    /** From the middle, so that everyone hears it equally well. */
    private void play(ServerLevel level, SoundEvent sound) {
        level.playSound(null, bird.roof().lectern(), sound, SoundSource.HOSTILE, 3, 1);
    }
}