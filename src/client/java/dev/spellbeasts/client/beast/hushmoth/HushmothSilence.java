package dev.spellbeasts.client.beast.hushmoth;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** The silence of a Hushmoth that hunts you: the closer it is behind you, the deeper. */
final class HushmothSilence implements Silence.Source {
    private static final float FULL = 0.15F;
    private static final double FULL_WITHIN = 3;
    private static final double STARTS_AT = 16;
    /** Cosine of the angle from the middle of the view past which a moth counts as behind you, 60 degrees. */
    private static final double BEHIND = 0.5;
    private static final int SUBTITLE_EVERY = 40;
    /** The part of the edge that shows how near it is. The rest is for the heartbeats. */
    private static final float NEARNESS = 0.65F;

    /** The number of the nearest moth that hunts the player from behind, or -1. Not the moth itself, which would keep a left world in memory. */
    private int mothId = -1;
    /** How near it is, from 0 at 16 blocks to 1 at 3, and the same faded so that the edge doesn't jump. */
    private float nearness;
    private float shown;
    private int sinceSubtitle;

    @Override
    public float volume(LocalPlayer player) {
        Hushmoth moth = null;
        double distance = STARTS_AT;
        for (Hushmoth other : player.level().getEntitiesOfClass(Hushmoth.class, player.getBoundingBox().inflate(STARTS_AT))) {
            boolean behind = other.position().subtract(player.position()).normalize().dot(player.getLookAngle()) < BEHIND;
            if (other.distanceTo(player) < distance && behind && other.bringsSilenceTo(player)) {
                distance = other.distanceTo(player);
                moth = other;
            }
        }
        mothId = moth == null ? -1 : moth.getId();
        nearness = (float) Mth.clampedMap(distance, STARTS_AT, FULL_WITHIN, 0, 1);
        return Mth.lerp(nearness, 1, FULL);
    }

    @Override
    public float edge(LocalPlayer player) {
        shown = Mth.approach(shown, nearness, 0.05F);
        sinceSubtitle++;
        if (!(player.level().getEntity(mothId) instanceof Hushmoth moth)) {
            return shown * NEARNESS;
        }
        if (sinceSubtitle >= SUBTITLE_EVERY && nearness > 0.2F) {
            sinceSubtitle = 0;
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(HushmothModule.SILENCE, SoundSource.HOSTILE, 1, 1,
                    SoundInstance.createUnseededRandom(), moth.getX(), moth.getY(), moth.getZ()));
        }
        return shown * NEARNESS + heartbeat(moth) * (1 - NEARNESS);
    }

    /** 1 at each of the two heartbeats before the kiss, fading in between. The edge shows them to those who can't hear them. */
    private static float heartbeat(Hushmoth moth) {
        Attack attack = moth.shownAttack();
        if (attack == null || !attack.name().equals("dust_kiss")) {
            return 0;
        }
        float tick = moth.actionAnimation.getTimeInMillis(moth.tickCount) / 50F;
        float sinceBeat = tick >= 12 ? tick - 12 : tick - 2;
        return sinceBeat < 0 ? 0 : Math.max(0, 1 - sinceBeat / 8);
    }
}
