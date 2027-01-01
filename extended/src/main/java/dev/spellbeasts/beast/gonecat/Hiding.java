package dev.spellbeasts.beast.gonecat;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import java.util.Collections;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Watches one player who carries an Omen Cat: makes them invisible when they have stood still for long enough, and visible
 * again when they move, attack or are hurt. Not saved, and gone as soon as they put the item away.
 */
final class Hiding {
    private static final AttachmentType<Hiding> TYPE = AttachmentRegistry.createDefaulted(Spellbeasts.id("hiding"), Hiding::new);

    /** The power reports every 10 ticks that the item is still there; after this long it isn't. */
    private static final int KEPT_FOR = 15;
    /** The first hit counts as an ambush for this long after the hiding has ended. */
    private static final int AMBUSH_FOR = 60;
    /** The effect is renewed well before its icon would start to blink. */
    private static final int EFFECT = 300;
    private static final int RENEW_AT = 210;
    /** A little more than what rounding does to a player who stands still, squared. */
    private static final double MOVED = 0.0004;

    private long keptUntil;
    private long levelTime;
    private int level;

    private Vec3 spot = Vec3.ZERO;
    private long movedAt;
    private int stillFor;
    private boolean hidden;
    private long ambushUntil;
    private int lastAttack;
    /** Whether the player was drawing a bow with this beast. Letting go is the shot. */
    private boolean aiming;

    static Hiding of(ServerPlayer player) {
        return player.getAttachedOrCreate(TYPE);
    }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Hiding hiding = player.getAttached(TYPE);
                if (hiding != null) {
                    hiding.tick(player);
                }
            }
        });
        // The effect is saved with the player, but this is not, so nothing would end it.
        ServerPlayerEvents.LEAVE.register(player -> {
            Hiding hiding = player.getAttached(TYPE);
            if (hiding != null) {
                hiding.show(player);
            }
        });
    }

    /** The player still carries the beast. With several, the strongest one counts. */
    void keep(long now, int itemLevel) {
        level = now == levelTime ? Math.max(level, itemLevel) : itemLevel;
        levelTime = now;
        keptUntil = now + KEPT_FOR;
    }

    boolean isMoving(long now) {
        return now - movedAt <= 2;
    }

    /** Whether this is the first hit out of hiding. True only once, and the waiting starts over. */
    boolean useAmbush(long now) {
        boolean first = hidden || now < ambushUntil;
        stillFor = 0;
        hidden = false;
        ambushUntil = 0;
        return first;
    }

    private void tick(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (now > keptUntil || !player.isAlive()) {
            show(player);
            player.removeAttached(TYPE);
            return;
        }
        if (player.position().distanceToSqr(spot) > MOVED) {
            spot = player.position();
            movedAt = now;
            stillFor = 0;
        }
        if (isDisturbed(player)) {
            stillFor = 0;
        }
        if (stillFor == 0 || !hidden && isOurs(player.getEffect(MobEffects.INVISIBILITY))) {
            show(player);
        }
        if (++stillFor > GoneCatPower.WAIT.at(level) * 20) {
            hide(player);
        }
    }

    /** Whether the player does anything but stand there, look around, and work with a tool or shield that holds the beast. */
    private boolean isDisturbed(ServerPlayer player) {
        boolean attacked = player.getLastHurtMobTimestamp() != lastAttack;
        lastAttack = player.getLastHurtMobTimestamp();
        boolean shot = aiming && !player.isUsingItem();
        aiming = player.isUsingItem() && holdsCat(player.getUseItem(), Set.of(Family.RANGED));
        boolean using = player.isUsingItem() && !aiming && !isQuiet(player.getUseItem());
        LivingEntity.SwingDescription swing = player.getCurrentSwing();
        boolean swinging = swing != null && !isQuiet(player.getItemInHand(swing.hand()));
        return attacked || shot || using || swinging || player.hurtTime > 0;
    }

    /** Working with this item doesn't end the hiding. */
    private static boolean isQuiet(ItemStack stack) {
        return holdsCat(stack, Set.of(Family.TOOLS, Family.GUARD));
    }

    private static boolean holdsCat(ItemStack stack, Set<Family> families) {
        return BeastItems.level(stack, GoneCatModule.TYPE.id()) > 0 && !Collections.disjoint(Family.of(stack), families);
    }

    private void hide(ServerPlayer player) {
        MobEffectInstance effect = player.getEffect(MobEffects.INVISIBILITY);
        if (!hidden) {
            hidden = true;
            // Only for the player: the others shouldn't be told where to look.
            player.connection.send(new ClientboundSoundEntityPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(GoneCatModule.HIDE),
                    SoundSource.PLAYERS, player, 0.5F, 1, player.getRandom().nextLong()));
            player.level().sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.4), player.getZ(), 10, 0.3, 0.5, 0.3, 0.01);
        }
        // A potion the player drank is left alone.
        if (effect == null || isOurs(effect) && effect.getDuration() < RENEW_AT) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, EFFECT, 0, true, false, true));
        }
    }

    private void show(ServerPlayer player) {
        if (hidden) {
            hidden = false;
            ambushUntil = player.level().getGameTime() + AMBUSH_FOR;
        }
        if (isOurs(player.getEffect(MobEffects.INVISIBILITY))) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
    }

    /** No potion, beacon or command gives an effect that is both from the surroundings and without particles. */
    private static boolean isOurs(@Nullable MobEffectInstance effect) {
        return effect != null && effect.isAmbient() && !effect.isVisible();
    }
}
