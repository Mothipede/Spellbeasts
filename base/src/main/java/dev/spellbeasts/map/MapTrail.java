package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.lair.Lairs;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The trail that a held map shows: glowing runes in the colour of its place, over the ground and straight towards the lair. When a map
 * is held for the first time it looks for the closest lair that isn't beaten, and stays with that one. It loses its magic
 * when its owner gets there, in the hand or not.
 */
final class MapTrail {
    private static final double STEP = 1.2;
    /** The first rune is this far from the player. */
    private static final double BEGINS_AT = 3;
    /** So close to the lair the trail grows uneasy: the runes tremble, the ground smokes and something can be heard. */
    private static final double DREAD = 100;
    private static final double SEEN_WITHIN = 24;
    /** So far from the straight line it is laid anew from where the player is now. */
    private static final double ASTRAY = 8;
    /** The trail can't climb or dig. So close, if the lair is that much higher or lower, words have to do. */
    private static final double ABOVE_IT = 16;
    private static final int MUCH_LOWER = 10;
    /** The time in each tick that one player's search may take. A tick has 50 million. */
    private static final long SEARCH_NANOS = 3_000_000;

    /** What a player's map is doing right now. Not saved, because it starts again by itself. */
    private static final AttachmentType<Trail> TRAIL = AttachmentRegistry.create(Spellbeasts.id("map_trail"));

    static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            // A copy, because an arriving player might be moved or removed by whatever listens.
            for (ServerPlayer player : List.copyOf(level.players())) {
                Trail trail = player.getAttached(TRAIL);
                if (trail != null && trail.search != null) {
                    trail.search.step(SEARCH_NANOS);
                }
                if (level.getGameTime() % 20 == 0) {
                    tick(level, player);
                }
            }
        });
    }

    private static void tick(ServerLevel level, ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            player.removeAttached(TRAIL);
            return;
        }
        useUpWhereItLeads(level, player);
        ItemStack map = heldMap(player);
        if (map == null) {
            player.removeAttached(TRAIL);
            return;
        }
        LairMapItem.draw(level, player, map);
        BeastGroup group = LairMapItem.groupOf(map);
        Trail trail = player.getAttached(TRAIL);
        // Another map, or the same one in another dimension.
        if (trail == null || trail.group != group || trail.range != LairMapItem.range(map) || trail.level != level) {
            trail = new Trail(level, group, LairMapItem.range(map));
            player.setAttached(TRAIL, trail);
        }
        LairTarget target = map.get(MapsModule.TARGET);
        if (target == null) {
            search(level, player, map, trail);
        } else if (target.dimension() != level.dimension()) {
            trail.sayOnce(player, Component.translatable("map.spellbeasts.elsewhere"));
        } else {
            lead(level, player, group, target, trail);
        }
    }

    /** The map in either hand. */
    private static @Nullable ItemStack heldMap(ServerPlayer player) {
        for (ItemStack held : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (LairMapItem.groupOf(held) != null) {
                return held;
            }
        }
        return null;
    }

    /** Starts the search for a lair, or takes what it has found. */
    private static void search(ServerLevel level, ServerPlayer player, ItemStack map, Trail trail) {
        if (trail.hasLairs && trail.search != null && trail.search.isDone() && trail.search.nearest() == null && trail.search.isFarFrom(player.blockPosition())) {
            trail.search = null;
            trail.hasSpoken = false;
        }
        if (trail.search == null) {
            HolderSet<Structure> lairs = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(trail.group.lairs())
                    .<HolderSet<Structure>>map(tag -> tag).orElse(HolderSet.empty());
            trail.search = new LairSearch(level, player.blockPosition(), trail.range, lairs, start -> !Lairs.isBeaten(level, start) && !hasMapTo(player, start));
            trail.hasLairs = !trail.search.isDone();
        }
        if (!trail.search.isDone()) {
            // A place that is far away can take ten seconds.
            player.sendOverlayMessage(Component.translatable("map.spellbeasts.searching", trail.group.displayName()));
            return;
        }
        StructureStart found = trail.search.nearest();
        if (found == null) {
            // The finished search stays, so that it isn't done again until the player is somewhere else.
            trail.sayOnce(player, trail.hasLairs ? Component.translatable("map.spellbeasts.none", trail.group.displayName(), trail.range)
                    : Component.translatable("map.spellbeasts.wrong_dimension", trail.group.displayName()));
            return;
        }
        trail.search = null;
        map.set(MapsModule.TARGET, new LairTarget(level.dimension(),
                level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getResourceKey(found.getStructure()).orElseThrow(), found.getChunkPos(), Lairs.entrance(found)));
    }

    /** Whether another map of the player leads there already. Two maps are meant for two lairs. */
    private static boolean hasMapTo(ServerPlayer player, StructureStart lair) {
        return player.getInventory().contains(map -> {
            LairTarget target = map.get(MapsModule.TARGET);
            return target != null && target.dimension() == player.level().dimension() && target.chunk().equals(lair.getChunkPos());
        });
    }

    /** Shows the runes near the player. */
    private static void lead(ServerLevel level, ServerPlayer player, BeastGroup group, LairTarget target, Trail trail) {
        Vec3 way = Vec3.atBottomCenterOf(target.at()).subtract(player.position());
        double distance = way.horizontalDistance();
        if (!trail.hasSpoken) {
            level.playSound(null, player.blockPosition(), MapsModule.TRAIL_SOUND, SoundSource.PLAYERS, 1, 1);
        }
        // In tens, because a map is no measuring tape.
        trail.sayOnce(player, Component.translatable("map.spellbeasts.distance", group.displayName(), Math.max(1, Math.round(distance / 10)) * 10));
        int deeper = (int) Math.round(-way.y);
        if (distance < ABOVE_IT && Math.abs(deeper) >= MUCH_LOWER) {
            player.sendOverlayMessage(Component.translatable(deeper > 0 ? "map.spellbeasts.below" : "map.spellbeasts.above", Math.abs(deeper)));
        }

        // The runes keep their places while the player walks along them, so they are counted from a fixed start.
        Vec3 end = Vec3.atBottomCenterOf(target.at());
        if (trail.from == null || distanceFromLine(trail.from, end, player.position()) > ASTRAY) {
            trail.from = player.position();
        }
        Vec3 line = end.subtract(trail.from).multiply(1, 0, 1);
        Vec3 ahead = line.normalize();
        double along = player.position().subtract(trail.from).dot(ahead);
        double height = groundBelow(level, player);
        long second = level.getGameTime() / 20;
        double danger = Math.clamp(1 - distance / DREAD, 0, 1);
        if (danger > 0 && second % 4 == 0) {
            // Only for the one with the map, louder and deeper with every step.
            player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(MapsModule.NEAR_SOUND), SoundSource.PLAYERS,
                    player.getX(), player.getY(), player.getZ(), (float) (0.3 + 0.7 * danger), (float) (1 - 0.4 * danger), level.getRandom().nextLong()));
        }
        for (int i = (int) Math.ceil((along + BEGINS_AT) / STEP); i * STEP < Math.min(along + SEEN_WITHIN, line.length()); i++) {
            Vec3 at = trail.from.add(ahead.scale(i * STEP));
            // Never waits for land that isn't there yet.
            if (level.getChunkSource().getChunkNow((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4) == null) {
                return;
            }
            Vec3 ground = ground(level, at.x, height, at.z, !player.isUnderWater());
            if (ground != null) {
                height = ground.y;
                TrailRunes.show(level, ground, ahead, danger, i, second, group.color());
            }
        }
    }

    /** From the straight line between the two, seen from above. Far away if the player has passed the end or gone back behind the start. */
    private static double distanceFromLine(Vec3 from, Vec3 to, Vec3 player) {
        Vec3 line = to.subtract(from).multiply(1, 0, 1);
        Vec3 way = player.subtract(from).multiply(1, 0, 1);
        double along = Math.clamp(way.dot(line.normalize()), 0, line.length());
        return way.subtract(line.normalize().scale(along)).length();
    }

    /** The height of the ground under a player who may be jumping, on a ladder or in the air. */
    private static double groundBelow(ServerLevel level, ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        for (int down = 0; down < SEEN_WITHIN; down++) {
            if (isGround(level, feet.below(down + 1), !player.isUnderWater())) {
                return feet.getY() - down;
            }
        }
        return player.getY();
    }

    /**
     * The ground that is nearest to this height, up or down, or null if there is only rock or only air. Not simply the surface,
     * because in caves and in the Nether that is far above.
     */
    private static @Nullable Vec3 ground(ServerLevel level, double x, double height, double z, boolean isOnWater) {
        for (int i = 0; i <= 24; i++) {
            // 0, 1 up, 1 down, 2 up, 2 down ...
            int offset = i % 2 == 0 ? -i / 2 : (i + 1) / 2;
            BlockPos open = BlockPos.containing(x, height + offset, z);
            if (isGround(level, open.below(), isOnWater) && !isGround(level, open, isOnWater)) {
                return Pawprints.onTop(level, x, open.getY(), z);
            }
        }
        return null;
    }

    /** Whether one can stand on it, or float on it. Trees don't count, or the trail would run over their tops. */
    private static boolean isGround(ServerLevel level, BlockPos pos, boolean isOnWater) {
        BlockState state = level.getBlockState(pos);
        return !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                && (!state.getCollisionShape(level, pos).isEmpty() || isOnWater && !state.getFluidState().isEmpty());
    }

    /** Looks through everything the player carries, so that nobody saves its magic by putting it away in front of the lair. */
    private static void useUpWhereItLeads(ServerLevel level, ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack map = inventory.getItem(slot);
            LairTarget target = map.get(MapsModule.TARGET);
            if (target == null || target.dimension() != level.dimension()) {
                continue;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(target.chunk().x(), target.chunk().z());
            if (chunk == null) {
                continue;
            }
            Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(target.structure());
            StructureStart lair = structure == null ? null : chunk.getStartForStructure(structure);
            if (lair != null && Lairs.hasReached(lair, player.blockPosition())) {
                arrive(level, player, slot);
            } else if (lair == null || Lairs.isBeaten(level, lair)) {
                // Somebody else was faster, or the lair is gone. The map looks for another one.
                map.remove(MapsModule.TARGET);
                player.removeAttached(TRAIL);
            }
        }
    }

    private static void arrive(ServerLevel level, ServerPlayer player, int slot) {
        Inventory inventory = player.getInventory();
        inventory.setItem(slot, LairMapItem.withoutMagic(inventory.getItem(slot)));
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(0.6), player.getZ(), 20, 0.3, 0.3, 0.3, 0.5);
        level.playSound(null, player.blockPosition(), MapsModule.ARRIVE_SOUND, SoundSource.PLAYERS, 1, 1);
        player.sendOverlayMessage(Component.translatable("map.spellbeasts.arrived"));
    }

    /** One player's trail. */
    private static final class Trail {
        private final ServerLevel level;
        private final BeastGroup group;
        private final int range;
        /** While it looks for a lair, and afterwards if there was none. */
        private @Nullable LairSearch search;
        /** Whether there is any chance to find a lair in this dimension. */
        private boolean hasLairs;
        /** Where the straight line to the lair begins. */
        private @Nullable Vec3 from;
        private boolean hasSpoken;

        private Trail(ServerLevel level, BeastGroup group, int range) {
            this.level = level;
            this.group = group;
            this.range = range;
        }

        private void sayOnce(ServerPlayer player, Component message) {
            if (!hasSpoken) {
                player.sendOverlayMessage(message);
                hasSpoken = true;
            }
        }
    }

    private MapTrail() {
    }
}
