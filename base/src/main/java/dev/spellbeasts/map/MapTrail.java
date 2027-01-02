package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.lair.Lairs;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The trail that a held map shows: {@link Pawprints} in the colour of its place that lead straight towards the lair. Where each of
 * them is, {@link TrailCourse} knows. The enchanting table has found the lair already. A map from a chest looks for the closest one that
 * isn't beaten when it is held for the first time, and stays with that one. It loses its magic when its owner gets there, in the hand or not.
 */
final class MapTrail {
    /** So close to the lair the trail grows uneasy: the runes over the prints tremble, the ground smokes and something can be heard. */
    private static final double DREAD = 100;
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
            trail.leadsNowhere(player);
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
            trail.isNew = true;
        }
        if (trail.search == null) {
            trail.search = searchFor(level, player.blockPosition(), trail.range, trail.group, player);
            trail.hasLairs = !trail.search.isDone();
        }
        if (!trail.search.isDone()) {
            return;
        }
        StructureStart found = trail.search.nearest();
        if (found == null) {
            // The finished search stays, so that it isn't done again until the player is somewhere else.
            trail.leadsNowhere(player);
            return;
        }
        trail.search = null;
        map.set(MapsModule.TARGET, LairTarget.of(level, found));
    }

    /** Looks for the closest lair of this land that isn't beaten and that no other map of the player leads to. */
    static LairSearch searchFor(ServerLevel level, BlockPos from, int range, BeastGroup group, Player player) {
        HolderSet<Structure> lairs = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(group.lairs())
                .<HolderSet<Structure>>map(tag -> tag).orElse(HolderSet.empty());
        return new LairSearch(level, from, range, lairs, start -> !Lairs.isBeaten(level, start) && !hasMapTo(level, player, start));
    }

    /** Whether another map of the player leads there already. Two maps are meant for two lairs. */
    private static boolean hasMapTo(ServerLevel level, Player player, StructureStart lair) {
        Predicate<ItemStack> leadsThere = map -> {
            LairTarget target = map.get(MapsModule.TARGET);
            return target != null && target.dimension() == level.dimension() && target.chunk().equals(lair.getChunkPos());
        };
        // At the enchanting table the last one may still hang on the mouse.
        return player.getInventory().contains(leadsThere) || leadsThere.test(player.containerMenu.getCarried());
    }

    /** Shows the prints near the player. */
    private static void lead(ServerLevel level, ServerPlayer player, BeastGroup group, LairTarget target, Trail trail) {
        Vec3 way = Vec3.atBottomCenterOf(target.at()).subtract(player.position());
        double distance = way.horizontalDistance();

        trail.from = TrailCourse.beginning(trail.from, Vec3.atBottomCenterOf(target.at()), player.position());
        long second = level.getGameTime() / 20;
        double danger = Math.clamp(1 - distance / DREAD, 0, 1);
        if (danger > 0 && second % 4 == 0) {
            // Only for the one with the map, louder and deeper with every step.
            player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(MapsModule.NEAR_SOUND), SoundSource.PLAYERS,
                    player.getX(), player.getY(), player.getZ(), (float) (0.3 + 0.7 * danger), (float) (1 - 0.4 * danger), level.getRandom().nextLong()));
        }
        for (TrailCourse.Place place : TrailCourse.of(level, player, target.at(), trail.from)) {
            Pawprints.show(level, place, danger, second, group.color());
        }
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
            // Fresh from the table it has no land on it yet.
            LairMapItem.draw(level, player, map);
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
        level.playSound(null, player.blockPosition(), MapsModule.FADE_SOUND, SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(0.6), player.getZ(), 20, 0.3, 0.3, 0.3, 0.5);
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
        /** Whether it still has to sound, or to click because it leads nowhere. */
        private boolean isNew = true;

        private Trail(ServerLevel level, BeastGroup group, int range) {
            this.level = level;
            this.group = group;
            this.range = range;
        }

        /** It clicks once, like a locked chest. */
        private void leadsNowhere(ServerPlayer player) {
            if (isNew) {
                level.playSound(null, player.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.PLAYERS, 0.7F, 1.3F);
                isNew = false;
            }
        }
    }

    private MapTrail() {
    }
}
