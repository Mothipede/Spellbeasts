package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Pawprints in a beast's colour that lead one player to it. Whoever is with that player sees them too. They are
 * only particles, so nothing is left behind. They stop while the beast has a target, and come back when it is calm again and
 * that player is near.
 */
public final class Tracks {
    /** Its velocity isn't a movement but the direction the print points in. */
    public static final ParticleType<ColorParticleOption> PAWPRINT = new ParticleType<>(false) {
        @Override
        public MapCodec<ColorParticleOption> codec() {
            return ColorParticleOption.codec(this);
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
            return ColorParticleOption.streamCodec(this);
        }
    };

    /** Told when a hunter has stepped on one of the prints that lead them to a beast. Once for each hunt. */
    public static final Event<PrintFound> PRINT_FOUND = EventFactory.createArrayBacked(PrintFound.class, listeners -> (hunter, beast) -> {
        for (PrintFound listener : listeners) {
            listener.onPrintFound(hunter, beast);
        }
    });

    /** The player a beast appeared for. Saved with the beast, so its tracks outlive a death, a new login and an unloaded chunk. */
    private static final AttachmentType<UUID> HUNTER = AttachmentRegistry.createPersistent(Spellbeasts.id("hunter"), UUIDUtil.CODEC);
    /** Where a beast has walked, from near its hunter to the beast. Not saved, because it can be laid again. */
    private static final AttachmentType<List<Vec3>> PRINTS = AttachmentRegistry.create(Spellbeasts.id("prints"));

    /** Its hunter has stepped on a print. */
    private static final AttachmentType<Boolean> FOUND = AttachmentRegistry.createPersistent(Spellbeasts.id("tracks_found"), Codec.BOOL);

    private static final double STEP = 1.6;
    /** The first print is this far from the player: close enough to notice. */
    private static final double BEGINS_AT = 5;
    private static final double SEEN_WITHIN = 24;
    /** Prints are this close to a player who steps on them. Nearly {@link #STEP}, so nobody runs along them in between. */
    private static final double STEPPED_ON_WITHIN = 1.5;

    public static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("pawprint"), PAWPRINT);
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % 20 == 0) {
                level.getEntities(EntityTypeTest.forClass(BeastEntity.class), beast -> beast.hasAttached(HUNTER))
                        .forEach(beast -> tick(level, beast));
            }
        });
    }

    /** From now on, tracks lead this player to the beast. */
    static void lay(BeastEntity beast, ServerPlayer hunter) {
        beast.setAttached(HUNTER, hunter.getUUID());
    }

    /** The old beast is dead, and its hunter is after this one now. */
    public static void passOn(BeastEntity old, BeastEntity heir) {
        heir.setAttached(HUNTER, old.getAttached(HUNTER));
        heir.setAttached(PRINTS, old.getAttached(PRINTS));
        heir.setAttached(FOUND, old.getAttached(FOUND));
    }

    /** Whether this beast appeared for this player. */
    static boolean leadTo(BeastEntity beast, ServerPlayer hunter) {
        return hunter.getUUID().equals(beast.getAttached(HUNTER));
    }

    /** Shows the prints near each player, if there is anything to hunt right now. */
    private static void tick(ServerLevel level, BeastEntity beast) {
        // Looked up again, because the game makes a new player object after a death or a new login.
        ServerPlayer hunter = level.getServer().getPlayerList().getPlayer(beast.getAttached(HUNTER));
        if (hunter == null || !hunter.isAlive() || hunter.isSpectator() || hunter.level() != level || !beast.isAlive() || beast.getTarget() != null
                || !beast.closerThan(hunter, Hunts.NEARBY)) {
            beast.removeAttached(PRINTS);
            return;
        }
        List<Vec3> prints = beast.getAttached(PRINTS);
        // Out of sight of the old ones nobody can tell, so the tracks begin near the hunter again.
        if (prints == null || prints.stream().noneMatch(at -> at.closerThan(hunter.position(), SEEN_WITHIN))) {
            prints = trail(level, hunter.position(), beast.position());
            beast.setAttached(PRINTS, prints);
        }
        walkOn(prints, onGround(level, beast.getX(), beast.getY(), beast.getZ()));

        long second = level.getGameTime() / 20;
        for (int i = 1; i < prints.size(); i++) {
            Vec3 at = prints.get(i);
            show(level, at, at.subtract(prints.get(i - 1)).multiply(1, 0, 1).normalize(), i, second, beast.beastType().color());
            if (at.closerThan(hunter.position(), STEPPED_ON_WITHIN) && !beast.hasAttached(FOUND)) {
                beast.setAttached(FOUND, true);
                PRINT_FOUND.invoker().onPrintFound(hunter, beast);
            }
        }
    }

    /**
     * Shows one print to everyone near it.
     *
     * @param ahead  which way it points, along the ground and with a length of 1
     * @param number of the print, counted along the trail
     * @param second counts up by one whenever the trail is shown again
     * @param color  as {@code 0xRRGGBB}
     */
    public static void show(ServerLevel level, Vec3 at, Vec3 ahead, int number, long second, int color) {
        ColorParticleOption print = ColorParticleOption.create(PAWPRINT, ARGB.opaque(color));
        DustParticleOptions dust = new DustParticleOptions(color, 1.2F);
        // A puff of dust runs from print to print, as if something had just stepped there. It catches the eye where the flat
        // prints are only thin lines, and shows which way they lead.
        boolean stepped = Math.floorMod(number - second, 4) == 0;
        // Left and right foot by turns.
        double side = number % 2 == 0 ? 0.2 : -0.2;
        for (ServerPlayer player : level.players()) {
            if (at.closerThan(player.position(), SEEN_WITHIN)) {
                // A count of 0 sends one particle with exactly this velocity. "true" shows it whatever the player's
                // Particles setting is, because without the tracks there is no hunt.
                level.sendParticles(player, print, true, false, at.x - ahead.z * side, at.y + 0.02, at.z + ahead.x * side,
                        0, ahead.x, 0, ahead.z, 1);
                if (stepped) {
                    level.sendParticles(player, dust, true, false, at.x, at.y + 0.15, at.z, 4, 0.12, 0.08, 0.12, 0);
                }
            }
        }
    }

    /** A straight line of prints over the surface, from near the hunter to the beast. */
    private static List<Vec3> trail(ServerLevel level, Vec3 hunter, Vec3 beast) {
        List<Vec3> prints = new ArrayList<>();
        Vec3 way = beast.subtract(hunter).multiply(1, 0, 1);
        for (double distance = BEGINS_AT; distance < way.length(); distance += STEP) {
            Vec3 at = hunter.add(way.normalize().scale(distance));
            // Asking for the ground would load or wait for a chunk that isn't there. The rest is laid when the hunter gets
            // near. Not isLoaded, because that is already true for a chunk that is still being made.
            BlockPos column = BlockPos.containing(at);
            if (level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) != null) {
                prints.add(onGround(level, at.x, level.getMaxY(), at.z));
            }
        }
        return prints;
    }

    /** The beast strolls about, and its tracks follow it. */
    private static void walkOn(List<Vec3> prints, Vec3 beast) {
        // Back at an older print, the loop in between is left out, or the hunter would have to walk it too.
        for (int i = 0; i < prints.size(); i++) {
            if (beast.closerThan(prints.get(i), STEP)) {
                prints.subList(i + 1, prints.size()).clear();
                return;
            }
        }
        prints.add(beast);
    }

    /** The surface at this place, or this height if that is lower. */
    private static Vec3 onGround(ServerLevel level, double x, double y, double z) {
        return onTop(level, x, Math.min(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, y, z))), z);
    }

    /** On top of what lies at these feet or right under them: snow, a carpet, a slab. */
    public static Vec3 onTop(ServerLevel level, double x, double feet, double z) {
        BlockPos pos = BlockPos.containing(x, feet, z);
        for (BlockPos at : List.of(pos, pos.below())) {
            // Of all its shapes, this one has the height that snow is drawn with. What walks on snow sinks in a little.
            double top = level.getBlockState(at).getBlockSupportShape(level, at).max(Direction.Axis.Y, z - at.getZ(), x - at.getX());
            if (top > 0) {
                return new Vec3(x, at.getY() + top, z);
            }
        }
        return new Vec3(x, feet, z);
    }

    /** See {@link #PRINT_FOUND}. */
    @FunctionalInterface
    public interface PrintFound {
        void onPrintFound(ServerPlayer hunter, BeastEntity beast);
    }

    private Tracks() {
    }
}
