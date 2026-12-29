package dev.spellbeasts.client.boss.quietone;

import dev.spellbeasts.boss.quietone.TheQuietOne;
import dev.spellbeasts.client.beast.hushmoth.Silence;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** The silence in the Quiet One's room, until it is brought down. The edge of the screen pales only while it steals a kiss. */
final class QuietRoom implements Silence.Source {
    private static final float QUIET = 0.1F;
    /** The room is 27 blocks across. */
    private static final double SEARCH = 32;
    private static final double KISSES_WITHIN = 5;
    /** How pale the edge is between the heartbeats, and for how many ticks each one flares. */
    private static final float BETWEEN = 0.45F;
    private static final float FLARE = 8;

    /** The number of the moth that hushes the player, or -1. Not the moth itself, which would keep a left world in memory. */
    private int mothId = -1;
    private float shown;

    @Override
    public float volume(LocalPlayer player) {
        mothId = player.level().getEntitiesOfClass(TheQuietOne.class, player.getBoundingBox().inflate(SEARCH), moth -> moth.hushes(player))
                .stream().findFirst().map(TheQuietOne::getId).orElse(-1);
        return mothId < 0 ? 1 : QUIET;
    }

    @Override
    public float edge(LocalPlayer player) {
        float kiss = player.level().getEntity(mothId) instanceof TheQuietOne moth && moth.shownAttack() == TheQuietOne.KISS
                && moth.distanceTo(player) < KISSES_WITHIN ? edgeAt(moth.ticksShown()) : 0;
        // Up at once, so that the beat can be seen, and down softly.
        shown = Math.max(kiss, Mth.approach(shown, 0, 0.05F));
        return shown;
    }

    /** Flares at each of the two heartbeats, and is gone when the kiss is over. */
    private static float edgeAt(float tick) {
        float sinceBeat = tick - (tick < TheQuietOne.SECOND_BEAT ? TheQuietOne.FIRST_BEAT : TheQuietOne.SECOND_BEAT);
        return sinceBeat < 0 || tick > TheQuietOne.KISS.windUp() ? 0 : Mth.lerp(Math.min(sinceBeat / FLARE, 1), 1, BETWEEN);
    }
}
