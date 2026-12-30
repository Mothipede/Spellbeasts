package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.Elders;
import dev.spellbeasts.power.Hit;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/** The Elder power of Nine Swords: every hit makes the next one stronger, until its owner gets hurt. */
public final class BloodUp {
    /** The most that a hit gains, in health points. */
    static final int MOST = 5;

    /** How many hits its owner has landed since they were last hurt, up to {@link #MOST}. */
    private static final AttachmentType<Integer> HITS = AttachmentRegistry.create(Spellbeasts.id("blood_up"));

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
            if (victim instanceof ServerPlayer player && taken > 0) {
                player.removeAttached(HITS);
            }
        });
    }

    /** Called for every full hit of a player with an item, before it lands. The limit for all bonuses together still counts. */
    public static void onHit(ServerPlayer player, Hit hit) {
        if (!Elders.has(player, NineSwordsModule.TYPE)) {
            return;
        }
        int hits = player.getAttachedOrElse(HITS, 0);
        hit.add(hits);
        hit.afterwards(() -> {
            player.setAttached(HITS, Math.min(hits + 1, MOST));
            if (hits == MOST - 1) {
                // Only once, when it can't get any better.
                player.level().playSound(null, player.blockPosition(), NineSwordsModule.BLOOD_UP, SoundSource.PLAYERS, 0.7F, 1);
            }
            player.level().sendParticles(ParticleTypes.CRIT, hit.target().getX(), hit.target().getY(0.6), hit.target().getZ(), hits + 1, 0.3, 0.3, 0.3, 0.2);
        });
    }

    private BloodUp() {
    }
}
