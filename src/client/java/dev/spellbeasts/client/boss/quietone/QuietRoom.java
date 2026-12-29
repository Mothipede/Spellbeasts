package dev.spellbeasts.client.boss.quietone;

import dev.spellbeasts.boss.quietone.TheQuietOne;
import dev.spellbeasts.client.beast.hushmoth.Silence;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** The silence in the Quiet One's room, until it is brought down. The edge of the screen pales only while it steals a kiss. */
public final class QuietRoom implements Silence.Source {
    private static final float QUIET = 0.1F;
    /** The room is 27 blocks across. */
    private static final double SEARCH = 32;
    /**
     * How pale the edge gets with the first heartbeat and with the second, and in how many ticks. It only grows until the kiss
     * is over: a light that flashes in a dark room can make people ill.
     */
    private static final float FIRST = 0.35F;
    private static final float SECOND = 0.6F;
    private static final float GROWS = 4;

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
        float kiss = player.level().getEntity(mothId) instanceof TheQuietOne moth && moth.kisses(player)
                ? edgeAt(moth.ticksShown()) : 0;
        shown = Math.max(kiss, Mth.approach(shown, 0, 0.05F));
        return shown;
    }

    /** Grows in two steps, one for each heartbeat. */
    public static float edgeAt(float tick) {
        if (tick > TheQuietOne.KISS.windUp()) {
            return 0;
        }
        return Mth.clampedLerp((tick - TheQuietOne.FIRST_BEAT) / GROWS, 0, FIRST)
                + Mth.clampedLerp((tick - TheQuietOne.SECOND_BEAT) / GROWS, 0, SECOND - FIRST);
    }
}
