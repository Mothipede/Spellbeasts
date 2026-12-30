package dev.spellbeasts.beast;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.curse.DeathCurse;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Some nights a night hunter, the Clinger, the Gone Cat or the Glutton Hound, follows a player who has beaten a few beasts.
 * The code calls them curses. They belong to the add-on: the base mod has no such nights. It is over at sunrise, when the hunter is gone, or when it has got its prey. Each player has nights of their own; the others see and hear nothing of the warning.
 */
public final class CursedNight {
    private static final int BEATEN = 3;
    private static final double CHANCE = 0.2;
    /** For a player whom one of them has cursed: they need another to get rid of it, so it doesn't keep them waiting. */
    private static final double CHANCE_WHEN_HAUNTED = 0.5;
    private static final int NIGHTS_BETWEEN = 3;
    /** The level the fights are made for. Whoever is hunted has beaten beasts already. */
    private static final int MIN_LEVEL = 3;
    private static final int RINGS = 3;
    private static final int RING_EVERY = 35;
    /** If its prey is farther away than this, it comes after them another way. */
    private static final double LOST_BEYOND = 64;
    /** It doesn't appear above someone in a cave, or below someone on a tower. */
    private static final int SAME_HEIGHT = 16;

    /** On the level: the day of the last night that has begun. */
    static final AttachmentType<Long> LAST_NIGHTFALL =
            AttachmentRegistry.createPersistent(Spellbeasts.id("last_nightfall"), Codec.LONG);
    /** There while a player's night is cursed. The player's own game colours the sky by it. */
    public static final AttachmentType<Boolean> CURSED = AttachmentRegistry.create(Spellbeasts.id("cursed_night"),
            builder -> builder.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));
    /** The day of the player's last cursed night. */
    private static final AttachmentType<Long> LAST = AttachmentRegistry.create(Spellbeasts.id("last_cursed_night"),
            builder -> builder.persistent(Codec.LONG).copyOnDeath());
    /** On the player: the curse that follows them, once it has appeared. */
    private static final AttachmentType<UUID> FOLLOWER =
            AttachmentRegistry.createPersistent(Spellbeasts.id("cursed_night_follower"), UUIDUtil.CODEC);
    /** On the curse: the player it follows. */
    private static final AttachmentType<UUID> PREY =
            AttachmentRegistry.createPersistent(Spellbeasts.id("cursed_night_prey"), UUIDUtil.CODEC);

    private static final SoundEvent BELL = ModSounds.register("cursed_night.bell");
    private static final SimpleCommandExceptionType NOT_NOW =
            new SimpleCommandExceptionType(Component.translatable("commands.spellbeasts.cursednight.not_now"));

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> tick(level, CHANCE, CHANCE_WHEN_HAUNTED));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            // It has what it came for. Without this it would wait for them at every respawn.
            if (entity instanceof ServerPlayer player && isCursed(player)) {
                end(player);
            } else if (entity.level() instanceof ServerLevel level && hunted(entity, level) instanceof ServerPlayer prey) {
                end(prey);
            }
        });
        // The night stays cursed: if they come back in time, so does the curse.
        ServerPlayerEvents.LEAVE.register(player -> loseFollower(player, player.level()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> loseFollower(player, from));
        ServerEntityEvents.ENTITY_UNLOAD.register(CursedNight::onGone);
        ServerEntityEvents.ENTITY_LOAD.register(CursedNight::onLoad);
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
            if (SpellbeastsConfig.isExtended()) {
                // The whole word needs the rights: whoever registers it first decides that for all its parts.
                dispatcher.register(Commands.literal(Spellbeasts.MOD_ID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("cursednight").executes(command -> force(command.getSource().getPlayerOrException()))));
            }
        });
    }

    static boolean isCursed(ServerPlayer player) {
        return player.hasAttached(CURSED);
    }

    private static long day(ServerLevel level) {
        return level.getDefaultClockTime() / 24000;
    }

    /**
     * @param chance  that a night is cursed for a player who is due
     * @param haunted the same for one who has the curse of a night hunter
     */
    static void tick(ServerLevel level, double chance, double haunted) {
        if (!SpawnRule.hasDays(level)) {
            return;
        }
        if (hasNightBegun(level)) {
            for (ServerPlayer player : level.players()) {
                if (isDue(player) && level.getRandom().nextDouble() < (DeathCurse.isHaunted(player) ? haunted : chance)) {
                    start(player);
                }
            }
        }
        if (level.getGameTime() % 20 == 0) {
            level.players().stream().filter(CursedNight::isCursed).toList().forEach(CursedNight::follow);
        }
    }

    /**
     * Whether a night has begun since the last call: true once for each night. It doesn't wait for a certain tick, because the
     * clock may stop at it or jump over it.
     */
    static boolean hasNightBegun(ServerLevel level) {
        long today = day(level);
        if (!SpawnRule.isNight(level) || level.getAttachedOrElse(LAST_NIGHTFALL, -1L) == today) {
            return false;
        }
        level.setAttached(LAST_NIGHTFALL, today);
        return true;
    }

    /** Whether this night may be cursed for the player at all. */
    static boolean isDue(ServerPlayer player) {
        ServerLevel level = player.level();
        Long last = player.getAttached(LAST);
        return SpellbeastsConfig.isExtended() && SpellbeastsConfig.get().nightHunters && player.canBeSeenAsEnemy() && level.isSpawningMonsters() && level.getDifficulty() != Difficulty.PEACEFUL
                && beaten(player) >= BEATEN
                // An operator may have set the time back.
                && (last == null || DeathCurse.isHaunted(player) || Math.abs(day(level) - last) >= NIGHTS_BETWEEN);
    }

    /** How many beasts the player has killed, by the game's own statistics. */
    private static int beaten(ServerPlayer player) {
        return BeastTypes.all().stream().mapToInt(type -> player.getStats().getValue(Stats.ENTITY_KILLED.get(type.entity()))).sum();
    }

    /** The warning. The curse itself appears within a second, and needs a while to get to the player. */
    static void start(ServerPlayer player) {
        end(player);
        player.setAttached(LAST, day(player.level()));
        player.setAttached(CURSED, true);
        player.sendOverlayMessage(Component.translatable("spellbeasts.cursed_night"));
        for (int ring = 0; ring < RINGS; ring++) {
            // For this player only, and from no direction.
            Later.run(1 + ring * RING_EVERY, () -> player.connection.send(new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(BELL), SoundSource.AMBIENT,
                    player.getX(), player.getY(), player.getZ(), 1, 1, player.getRandom().nextLong())));
        }
    }

    /** Ends the night, or keeps the curse on the player's heels. Every second. */
    private static void follow(ServerPlayer player) {
        ServerLevel level = player.level();
        // Another day: the player logged out in a cursed night, and it is long over. Or the add-on was turned off meanwhile.
        if (!SpellbeastsConfig.isExtended() || !SpawnRule.isNight(level) || player.getAttachedOrElse(LAST, -1L) != day(level)) {
            end(player);
            return;
        }
        BeastEntity curse = follower(player);
        if (!player.canBeSeenAsEnemy()) {
            loseFollower(player, level);
            return;
        }
        if (curse != null && !curse.isAlive()) {
            return;
        }
        if (curse != null) {
            // Nobody else, not even those who hit it.
            if (curse.getTarget() != player) {
                curse.setTarget(player);
            }
            if (curse.distanceTo(player) < LOST_BEYOND) {
                return;
            }
        }
        BlockPos pos = Hunts.surfaceNear(player, 24, 40);
        if (pos == null || Math.abs(pos.getY() - player.getY()) > SAME_HEIGHT) {
            return;
        }
        if (curse != null) {
            curse.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        } else {
            appear(player, pos);
        }
    }

    private static void appear(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        List<BeastType<?>> curses = BeastTypes.all().stream().filter(BeastType::curse).toList();
        BeastType<?> type = Util.getRandom(curses, level.getRandom());
        if (!level.noCollision(type.entity().getSpawnAABB(Vec3.atBottomCenterOf(pos)))) {
            return;
        }
        BeastEntity curse = type.entity().spawn(level, pos, EntitySpawnReason.EVENT);
        if (curse != null) {
            curse.setBeastLevel(Math.max(MIN_LEVEL, curse.beastLevel()));
            curse.setAttached(PREY, player.getUUID());
            player.setAttached(FOLLOWER, curse.getUUID());
            curse.setTarget(player);
        }
    }

    /** The curse that follows this player, if it is loaded in the player's world. */
    static @Nullable BeastEntity follower(ServerPlayer player) {
        UUID id = player.getAttached(FOLLOWER);
        return id != null && player.level().getEntity(id) instanceof BeastEntity beast ? beast : null;
    }

    private static void end(ServerPlayer player) {
        // First, because sending the curse away calls this as well.
        player.removeAttached(CURSED);
        loseFollower(player, player.level());
    }

    /** Sends the player's curse away from this level, so that it doesn't look for somebody else. */
    private static void loseFollower(ServerPlayer player, ServerLevel level) {
        // First, because without this the night is over when the curse is gone.
        UUID id = player.removeAttached(FOLLOWER);
        // A dying one still drops its things.
        if (id != null && level.getEntity(id) instanceof BeastEntity curse && curse.isAlive()) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, curse.getX(), curse.getY(0.5), curse.getZ(), 25, 0.4, 0.4, 0.4, 0.02);
            curse.discard();
        }
    }

    /** Caught in a chained book, or lost in some other way than by dying. */
    private static void onGone(Entity entity, ServerLevel level) {
        Entity.RemovalReason reason = entity.getRemovalReason();
        if (reason != null && reason.shouldDestroy() && hunted(entity, level) instanceof ServerPlayer player) {
            end(player);
        }
    }

    /** One that was left behind far away is not needed any more: the night is over, or another took its place. */
    private static void onLoad(Entity entity, ServerLevel level) {
        if (entity.hasAttached(PREY) && hunted(entity, level) == null) {
            // Not while the game is still busy loading it.
            Later.run(1, entity::discard);
        }
    }

    /** The player whom this curse, and no other, follows right now. */
    private static @Nullable ServerPlayer hunted(Entity curse, ServerLevel level) {
        UUID prey = curse.getAttached(PREY);
        ServerPlayer player = prey == null ? null : level.getServer().getPlayerList().getPlayer(prey);
        return player != null && curse.getUUID().equals(player.getAttached(FOLLOWER)) ? player : null;
    }

    private static int force(ServerPlayer player) throws CommandSyntaxException {
        if (!SpawnRule.hasDays(player.level()) || !SpawnRule.isNight(player.level()) || player.level().getDifficulty() == Difficulty.PEACEFUL) {
            throw NOT_NOW.create();
        }
        start(player);
        return 1;
    }

    private CursedNight() {
    }
}
