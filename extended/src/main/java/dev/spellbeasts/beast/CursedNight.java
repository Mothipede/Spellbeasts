package dev.spellbeasts.beast;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Every fifth night is cursed in the Bookwild, where the sun never sets otherwise. Nights are counted at home, because the
 * clock doesn't show in the Bookwild. A bell tolls for everybody there, the sun goes down, the sky turns green-black, and until the
 * morning one Clinger after the other comes, in all lands and caves, besides the beasts that roam there anyway.
 */
public final class CursedNight {
    /** In ticks, as long as a night at home. For one that somebody has asked for. */
    private static final int LENGTH = 11000;
    private static final int RINGS = 3;
    private static final int RING_EVERY = 35;
    /** Ticks from the first toll to the first Clinger, and from each one to the next. */
    private static final int FIRST_AFTER = 20 * 20;
    private static final int NEXT_AFTER = 90 * 20, NEXT_AFTER_AT_MOST = 150 * 20;
    private static final int FROM = 24, TO = 40;

    /** There while it is a cursed night around a player. The player's own game colours the sky by it. */
    public static final AttachmentType<Boolean> CURSED = AttachmentRegistry.create(Spellbeasts.id("cursed_night"),
            builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));
    /** On a player: the game time at which the next Clinger comes for them. */
    static final AttachmentType<Long> NEXT = AttachmentRegistry.create(Spellbeasts.id("next_clinger"));
    /** On the level: the game time until which the night that somebody asked for lasts. */
    private static final AttachmentType<Long> ASKED_UNTIL = AttachmentRegistry.create(Spellbeasts.id("cursed_night_until"));

    /** On a Clinger that came with such a night, and goes with it. */
    private static final AttachmentType<Boolean> OF_THE_NIGHT = AttachmentRegistry.createPersistent(Spellbeasts.id("of_the_cursed_night"), Codec.BOOL);

    private static final SoundEvent BELL = ModSounds.register("cursed_night.bell");
    private static final SimpleCommandExceptionType NOT_HERE =
            new SimpleCommandExceptionType(Component.translatable("commands.spellbeasts.cursednight.not_here"));

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.dimension() == BookwildModule.DIMENSION) {
                tick(level, isCursed(level));
            }
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> end(player));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
            // The whole word needs the rights: whoever registers it first decides that for all its parts.
            dispatcher.register(Commands.literal(Spellbeasts.MOD_ID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("cursednight").executes(command -> ask(command.getSource().getLevel()))));
        });
    }

    private static boolean isCursed(ServerLevel wilds) {
        return wilds.getDifficulty() != Difficulty.PEACEFUL
                && (isCursed(wilds.getServer().overworld().getDefaultClockTime()) || wilds.getGameTime() < wilds.getAttachedOrElse(ASKED_UNTIL, 0L));
    }

    /** @param time of the clock at home */
    static boolean isCursed(long time) {
        int every = ExtendedConfig.get().cursedNightEvery;
        long hour = time % 24000;
        return every > 0 && hour >= 12000 && hour < 23000 && time / 24000 % every == every - 1;
    }

    /** Begins or ends the night for whoever is there, and sends the Clingers. */
    static void tick(ServerLevel wilds, boolean isCursed) {
        for (ServerPlayer player : List.copyOf(wilds.players())) {
            if (isCursed && !player.hasAttached(CURSED)) {
                begin(player);
            } else if (!isCursed && player.hasAttached(CURSED)) {
                end(player);
            }
            if (isCursed && wilds.getGameTime() % 20 == 0 && wilds.getGameTime() >= player.getAttachedOrElse(NEXT, 0L)) {
                send(player);
            }
        }
        if (!isCursed && wilds.getGameTime() % 20 == 0) {
            wilds.getEntities(EntityTypeTest.forClass(BeastEntity.class), beast -> beast.isAlive() && hasBrought(beast)).forEach(CursedNight::vanish);
        }
    }

    private static void begin(ServerPlayer player) {
        player.setAttached(CURSED, true);
        player.setAttached(NEXT, player.level().getGameTime() + FIRST_AFTER);
        for (int ring = 0; ring < RINGS; ring++) {
            // From no direction, and for each player when it begins for them.
            Later.run(1 + ring * RING_EVERY, () -> player.connection.send(new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(BELL), SoundSource.AMBIENT,
                    player.getX(), player.getY(), player.getZ(), 1, 1, player.getRandom().nextLong())));
        }
    }

    private static void end(ServerPlayer player) {
        player.removeAttached(CURSED);
        player.removeAttached(NEXT);
    }

    /** One more Clinger for this player. If there is no place for it right now, it is tried again a second later. */
    static @Nullable BeastEntity send(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!player.canBeSeenAsEnemy() || !level.isSpawningMonsters()) {
            return null;
        }
        BlockPos pos = Hunts.near(player, FROM, TO);
        if (pos == null || !level.noCollision(ClingerModule.TYPE.entity().getSpawnAABB(Vec3.atBottomCenterOf(pos)))) {
            return null;
        }
        BeastEntity clinger = ClingerModule.TYPE.entity().spawn(level, pos, EntitySpawnReason.EVENT);
        if (clinger != null) {
            clinger.setAttached(OF_THE_NIGHT, true);
            clinger.setTarget(player);
            player.setAttached(NEXT, level.getGameTime() + player.getRandom().nextIntBetweenInclusive(NEXT_AFTER, NEXT_AFTER_AT_MOST));
        }
        return clinger;
    }

    /** Whether this one came with such a night. */
    static boolean hasBrought(BeastEntity beast) {
        return beast.hasAttached(OF_THE_NIGHT);
    }

    private static void vanish(BeastEntity beast) {
        ((ServerLevel) beast.level()).sendParticles(ParticleTypes.LARGE_SMOKE, beast.getX(), beast.getY(0.5), beast.getZ(), 25, 0.4, 0.4, 0.4, 0.02);
        beast.discard();
    }

    /** {@code /spellbeasts cursednight}: one that begins right now. */
    private static int ask(ServerLevel level) throws CommandSyntaxException {
        if (level.dimension() != BookwildModule.DIMENSION || level.getDifficulty() == Difficulty.PEACEFUL) {
            throw NOT_HERE.create();
        }
        level.setAttached(ASKED_UNTIL, level.getGameTime() + LENGTH);
        return 1;
    }

    private CursedNight() {
    }
}
