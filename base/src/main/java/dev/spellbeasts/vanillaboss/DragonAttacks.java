package dev.spellbeasts.vanillaboss;

import dev.spellbeasts.beast.DifficultyScale;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the Ender Dragon does besides its vanilla fight. In the air: burning breath that rains on marked places, and a dive at
 * one player. On its perch: a beat of the wings that rolls outwards along the ground and throws whoever doesn't jump over it
 * into the sky.
 */
public final class DragonAttacks {
    /** One of its new attacks. */
    public enum Kind { RAIN, DIVE, GUST }

    private static final int PAUSE = 160;
    private static final int PAUSE_WHEN_ANGRY = 100;
    /** How far from the dragon a player still counts. The island is about this big. */
    private static final double SIGHT = 120;

    private static final int RAIN_WIND_UP = 28;
    private static final int BETWEEN_WAVES = 12;
    private static final int WAVES = 3;
    private static final int WAVES_WHEN_ANGRY = 5;
    private static final float RAIN_RADIUS = 2;
    /** Goes through armour, so it is less than the others. */
    private static final float RAIN_DAMAGE = 5;
    /** The furthest that a wave is aimed ahead of a running player. */
    private static final double MOST_AHEAD = 8;

    private static final int DIVE_WIND_UP = 25;
    /** From here on it no longer follows the player. */
    private static final double AIM_FIXED = 35;
    private static final float DIVE_RING = 3;

    private static final int GUST_WIND_UP = 25;
    private static final double GUST_FROM = 3;
    private static final double GUST_TO = 18;
    private static final double GUST_SPEED = 0.6;
    private static final float GUST_DAMAGE = 6;
    /**
     * Carries a player about 15 blocks up on Hard, whatever they wear. The fall from there takes 12, past all armour but
     * Feather Falling.
     */
    private static final double GUST_UP = 1.7;
    /** They come down about four blocks further out. */
    private static final double GUST_OUT = 0.4;
    /** A player this much higher or lower than the feet of the dragon is not in its way. */
    private static final double GUST_HEIGHT = 5;

    private static final ParticleOptions MARK = new DustParticleOptions(0xB422FF, 1.6F);
    private static final ParticleOptions BREATH = PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1);

    private final EnderDragon dragon;
    private final GroundMarks rain = new GroundMarks(RAIN_RADIUS, MARK);
    private final Set<ServerPlayer> struck = new HashSet<>();
    private @Nullable Kind current;
    private int tick;
    private int pause = PAUSE;
    private @Nullable ServerPlayer prey;
    private Vec3 diveAt = Vec3.ZERO;

    DragonAttacks(EnderDragon dragon) {
        this.dragon = dragon;
    }

    /** Begins this attack now. */
    public void start(Kind kind) {
        current = kind;
        tick = 0;
        struck.clear();
        prey = null;
        if (kind == Kind.GUST) {
            sound(SoundEvents.ENDER_DRAGON_FLAP, 0.5F);
        } else {
            sound(SoundEvents.ENDER_DRAGON_GROWL, kind == Kind.DIVE ? 0.6F : 1.2F);
        }
    }

    public @Nullable Kind current() {
        return current;
    }

    void tick(ServerLevel level) {
        if (dragon.isDeadOrDying() || phase() == EnderDragonPhase.DYING) {
            current = null;
            return;
        }
        if (current == null) {
            if (!dragon.isNoAi() && --pause <= 0) {
                choose(level);
            }
            return;
        }
        tick++;
        boolean goesOn = switch (current) {
            case RAIN -> rain(level);
            case DIVE -> dive(level);
            case GUST -> gust(level);
        };
        if (!goesOn) {
            current = null;
            pause = isAngry() ? PAUSE_WHEN_ANGRY : PAUSE;
        }
    }

    /** Only while it circles or sits. While it lands and takes off, vanilla has other plans for it. */
    private void choose(ServerLevel level) {
        if (players(level, SIGHT).isEmpty()) {
            return;
        }
        if (dragon.getPhaseManager().getCurrentPhase().isSitting()) {
            if (!players(level, GUST_TO).isEmpty()) {
                start(Kind.GUST);
            }
        } else if (isCircling()) {
            start(dragon.getRandom().nextBoolean() ? Kind.RAIN : Kind.DIVE);
        }
    }

    /** Every second wave falls where a player will be who just runs on, the others where they are. */
    private boolean rain(ServerLevel level) {
        int waves = isAngry() ? WAVES_WHEN_ANGRY : WAVES;
        int wave = (tick - 1) / BETWEEN_WAVES;
        if ((tick - 1) % BETWEEN_WAVES == 0 && wave < waves) {
            for (ServerPlayer player : players(level, SIGHT)) {
                Vec3 ahead = player.getKnownMovement().multiply(1, 0, 1).scale(RAIN_WIND_UP);
                if (ahead.length() > MOST_AHEAD) {
                    ahead = ahead.normalize().scale(MOST_AHEAD);
                }
                Vec3 ground = GroundMarks.ground(level, wave % 2 == 0 ? player.position() : player.position().add(ahead));
                if (ground != null) {
                    rain.add(ground, RAIN_WIND_UP);
                }
            }
        }
        rain.tick(level, at -> {
            level.sendParticles(BREATH, true, false, at.x, at.y + 0.3, at.z, 50, RAIN_RADIUS / 2, 0.2, RAIN_RADIUS / 2, 0.05);
            // The streak it came down in.
            level.sendParticles(BREATH, true, false, at.x, at.y + 5, at.z, 40, 0.15, 2.5, 0.15, 0.01);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.HOSTILE, 1.5F, 1.2F);
            for (ServerPlayer player : level.getPlayers(DragonAttacks::isPrey)) {
                if (VanillaBosses.isInside(player, at, RAIN_RADIUS)) {
                    player.hurtServer(level, dragon.damageSources().indirectMagic(dragon, dragon), RAIN_DAMAGE);
                }
            }
        });
        return wave < waves || !rain.isEmpty();
    }

    /** Vanilla's charge does the flying and the biting. This picks the player, keeps the aim up to date and shows it. */
    private boolean dive(ServerLevel level) {
        if (prey == null) {
            List<ServerPlayer> players = players(level, SIGHT);
            if (players.isEmpty()) {
                return false;
            }
            prey = players.get(dragon.getRandom().nextInt(players.size()));
        }
        boolean isDiving = phase() == EnderDragonPhase.CHARGING_PLAYER;
        if (tick < DIVE_WIND_UP ? !isCircling() : tick > DIVE_WIND_UP && !isDiving) {
            return false;
        }
        boolean isFixed = isDiving && dragon.position().distanceTo(diveAt) < AIM_FIXED;
        if (!isFixed && isPrey(prey) && prey.level() == level) {
            diveAt = prey.position();
        }
        if (tick >= DIVE_WIND_UP) {
            // Does nothing if it is in that phase already.
            dragon.getPhaseManager().setPhase(EnderDragonPhase.CHARGING_PLAYER);
            dragon.getPhaseManager().getPhase(EnderDragonPhase.CHARGING_PLAYER).setTarget(diveAt);
        }
        if (tick % 3 == 0) {
            Vec3 ground = GroundMarks.ground(level, diveAt);
            GroundMarks.ring(level, MARK, ground == null ? diveAt : ground, DIVE_RING);
        }
        return true;
    }

    private boolean gust(ServerLevel level) {
        if (tick < GUST_WIND_UP) {
            if (tick % 4 == 0) {
                Vec3 middle = GroundMarks.ground(level, dragon.position());
                GroundMarks.ring(level, ParticleTypes.CLOUD, middle == null ? dragon.position() : middle, GUST_FROM);
            }
            return true;
        }
        if (tick == GUST_WIND_UP) {
            sound(SoundEvents.ENDER_DRAGON_FLAP, 0.8F);
            sound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.6F);
        }
        double radius = GUST_FROM + (tick - GUST_WIND_UP) * GUST_SPEED;
        int points = (int) (radius * 4);
        for (int i = 0; i < points; i++) {
            Vec3 at = GroundMarks.ground(level, GroundMarks.onCircle(dragon.position(), radius, i / (double) points).add(0, 2, 0));
            if (at != null) {
                WarningParticles.send(level, ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
        for (ServerPlayer player : players(level, GUST_TO + 1)) {
            Vec3 out = player.position().subtract(dragon.position());
            boolean isReached = Math.abs(out.horizontalDistance() - radius) <= GUST_SPEED && Math.abs(out.y) < GUST_HEIGHT;
            if (isReached && player.onGround() && struck.add(player)
                    && player.hurtServer(level, dragon.damageSources().mobAttack(dragon), GUST_DAMAGE)) {
                throwUp(level, player, out);
            }
        }
        return radius < GUST_TO;
    }

    /**
     * Straight up where the way out leads over lava or the void. The game's falls are the same on every difficulty, so this
     * throws less high on the easier ones: about 12 blocks on Normal and 10 on Easy.
     */
    private static void throwUp(ServerLevel level, ServerPlayer player, Vec3 out) {
        boolean isSafe = !Abyss.isOnTheWay(level, player.position(), out, GUST_OUT * Targets.THROW_LENGTH * 2);
        Vec3 flat = isSafe ? out.multiply(1, 0, 1).normalize().scale(GUST_OUT) : Vec3.ZERO;
        double up = GUST_UP * (1 + DifficultyScale.of(level.getDifficulty())) / 2;
        Targets.fling(player, flat.add(0, up, 0));
    }

    private boolean isAngry() {
        return dragon.getHealth() < dragon.getMaxHealth() / 2;
    }

    /** Also while it looks for a line to spit its fireball, which it does most of the time if a player is near the portal. */
    private boolean isCircling() {
        return phase() == EnderDragonPhase.HOLDING_PATTERN || phase() == EnderDragonPhase.STRAFE_PLAYER;
    }

    private EnderDragonPhase<?> phase() {
        return dragon.getPhaseManager().getCurrentPhase().getPhase();
    }

    private List<ServerPlayer> players(ServerLevel level, double distance) {
        return level.getPlayers(player -> isPrey(player)
                && player.position().subtract(dragon.position()).horizontalDistance() < distance);
    }

    private static boolean isPrey(ServerPlayer player) {
        return player.isAlive() && player.canBeSeenAsEnemy();
    }

    private void sound(SoundEvent sound, float pitch) {
        // As loud as its own voice: it is heard on the whole island.
        dragon.level().playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), sound, SoundSource.HOSTILE, 8, pitch);
    }
}
