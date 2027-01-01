package dev.spellbeasts.gate;

import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.gate.KeystoneBlock.Lock;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The portal to the Bookwild: a ring around an empty middle of three by three blocks, like the one of the End portal. A
 * {@link KeystoneBlock} stands in the middle of each side, between two polished blackstone bricks, and the corners are redstone. Once a key has
 * turned in each, a splash of Dragon's Breath in the middle opens it, if the Ender Dragon has been beaten. Where it leads is in {@link GateTravel}.
 */
public final class Gate {
    /** Everything falls silent for this long before it opens. */
    private static final int SILENCE = 30;
    private static final double HEARD_WITHIN = 24;

    /** From the middle to the ring. */
    private static final int RING = 2;

    // Finding it

    private static boolean isLock(BlockState state, Lock lock) {
        return state.is(GateModule.KEYSTONE) && state.getValue(KeystoneBlock.LOCK) == lock;
    }

    private static boolean areUnlocked(BlockGetter level, BlockPos middle) {
        return Direction.Plane.HORIZONTAL.stream().allMatch(side -> isLock(level.getBlockState(middle.relative(side, RING)), Lock.TURNED));
    }

    /** What belongs there in the ring: redstone in the corners, and on each side a keystone between two bricks. */
    static Block ringStone(BlockPos fromMiddle) {
        int x = Math.abs(fromMiddle.getX()), z = Math.abs(fromMiddle.getZ());
        return x == z ? Blocks.REDSTONE_BLOCK : x == 0 || z == 0 ? GateModule.KEYSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS;
    }

    /** Whether the slot of a turned lock points at the middle. It lies across its facing then. */
    private static boolean pointsInwards(BlockState lock, BlockPos fromMiddle) {
        return lock.getValue(KeystoneBlock.FACING).getAxis() == (fromMiddle.getX() == 0 ? Direction.Axis.X : Direction.Axis.Z);
    }

    private static boolean isInside(BlockPos fromMiddle) {
        return Math.max(Math.abs(fromMiddle.getX()), Math.abs(fromMiddle.getZ())) < RING;
    }

    private static boolean isInRing(BlockPos fromMiddle) {
        return Math.max(Math.abs(fromMiddle.getX()), Math.abs(fromMiddle.getZ())) == RING;
    }

    /** The middle between this keystone and three others that are unlocked too, or null. */
    private static @Nullable BlockPos unlockedBeside(BlockGetter level, BlockPos keystone) {
        return Direction.Plane.HORIZONTAL.stream().map(side -> keystone.relative(side, RING)).filter(middle -> areUnlocked(level, middle)).findFirst().orElse(null);
    }

    /** The same, but only if nothing else is missing. */
    static @Nullable BlockPos middleBeside(BlockGetter level, BlockPos keystone) {
        return Direction.Plane.HORIZONTAL.stream().map(side -> keystone.relative(side, RING)).filter(middle -> isReady(level, middle)).findFirst().orElse(null);
    }

    private static boolean isReady(BlockGetter level, BlockPos middle) {
        return areUnlocked(level, middle) && BlockPos.betweenClosedStream(middle.offset(-RING, 0, -RING), middle.offset(RING, 0, RING)).allMatch(pos -> {
            BlockState state = level.getBlockState(pos);
            BlockPos from = pos.subtract(middle);
            return isInside(from) ? state.canBeReplaced() : state.is(ringStone(from)) && (!state.is(GateModule.KEYSTONE) || pointsInwards(state, from));
        });
    }

    /** How many keystones near this one are unlocked, itself included. */
    static int turnedAround(BlockGetter level, BlockPos keystone) {
        return Math.min(4, (int) BlockPos.betweenClosedStream(keystone.offset(-2 * RING, 0, -2 * RING), keystone.offset(2 * RING, 0, 2 * RING))
            .filter(pos -> isLock(level.getBlockState(pos), Lock.TURNED)).count());
    }

    // Opening it

    /** With the fourth lock the ground trembles, and a line in the chat hints at what is missing. */
    static void onKeyTurned(ServerLevel level, BlockPos keystone) {
        BlockPos middle = unlockedBeside(level, keystone);
        if (middle == null) {
            return;
        }
        if (!isReady(level, middle)) {
            tell(level, middle, "message.spellbeasts.portal.ring_open");
            return;
        }
        level.playSound(null, middle, GateModule.GROUND_TREMBLES, SoundSource.BLOCKS, 1.5F, 1);
        dust(level, middle, 60);
        tell(level, middle, "message.spellbeasts.portal.keys_set");
    }

    /**
     * A splash of Dragon's Breath has landed here.
     *
     * @param isTrying whether whoever threw it is in creative mode, where the Ender Dragon doesn't matter
     */
    static void breathe(ServerLevel level, Vec3 at, boolean isTrying) {
        BlockPos hit = BlockPos.containing(at);
        // It breaks on the ground inside, or on the top or the inner side of the ring.
        BlockPos middle = BlockPos.betweenClosedStream(hit.offset(-RING, -1, -RING), hit.offset(RING, 0, RING)).map(BlockPos::immutable)
            .filter(pos -> isReady(level, pos)).findFirst().orElse(null);
        if (middle == null) {
            return;
        }
        if (!GateTravel.canStandIn(level)) {
            tell(level, middle, "message.spellbeasts.portal.wrong_place");
        } else if (!isTrying && ExtendedConfig.get().portalNeedsDragon && !isDragonBeaten(level)) {
            tell(level, middle, "message.spellbeasts.portal.dragon_lives");
        } else {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, middle.getX() + 0.5, middle.getY() + 0.6, middle.getZ() + 0.5, 60, 0.3, 0.4, 0.3, 0.02);
            // By a keystone that belongs to this portal alone, or it might open the one on its other side.
            BlockPos opener = Direction.Plane.HORIZONTAL.stream().map(side -> middle.relative(side, RING)).filter(block -> middle.equals(middleBeside(level, block)))
                .findFirst().orElse(middle.north(RING));
            level.scheduleTick(opener, GateModule.KEYSTONE, SILENCE);
            GateTravel.prepare(level, middle);
        }
    }

    private static boolean isDragonBeaten(ServerLevel level) {
        ServerLevel end = level.getServer().getLevel(Level.END);
        return end == null || end.getDragonFight() == null || end.getDragonFight().hasPreviouslyKilledDragon();
    }

    /** Fills the middle. The ring must stand there already. */
    public static void open(ServerLevel level, BlockPos middle) {
        fill(level, middle);
        GateLinks.of(level.getServer()).add(level.dimension(), middle);
        GateTravel.prepare(level, middle);
        level.playSound(null, middle, GateModule.PORTAL_OPENS, SoundSource.BLOCKS, 2, 1);
        level.sendParticles(new DustParticleOptions(0xFF5A3C, 1.4F), middle.getX() + 0.5, middle.getY() + 1, middle.getZ() + 0.5, 160, 1.2, 1.2, 1.2, 0.2);
        level.sendParticles(ParticleTypes.EXPLOSION, middle.getX() + 0.5, middle.getY() + 1, middle.getZ() + 0.5, 1, 0, 0, 0, 0);
        dust(level, middle, 100);
    }

    private static void fill(ServerLevel level, BlockPos middle) {
        // Without shape updates, or the first blocks would fall back while the others are still missing.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        Direction.Plane.HORIZONTAL.forEach(side -> {
            BlockPos pos = middle.relative(side, RING);
            BlockState there = level.getBlockState(pos);
            boolean isFitting = there.is(GateModule.KEYSTONE) && there.getValue(KeystoneBlock.FACING).getAxis() != side.getAxis();
            BlockState lock = isFitting ? there : GateModule.KEYSTONE.defaultBlockState().setValue(KeystoneBlock.FACING, side.getClockWise());
            level.setBlock(pos, lock.setValue(KeystoneBlock.LOCK, Lock.OPEN), flags);
        });
        PortalBlock.fill(middle, false, (pos, state) -> level.setBlock(pos, state, flags));
    }

    /** The other end of a portal, which appears by itself: an open one. Where there is no ground to stand on, it brings some that looks like what is there. */
    static void build(ServerLevel level, BlockPos middle) {
        BlockState ground = level.getBlockState(middle.below());
        boolean isFirm = ground.isCollisionShapeFullBlock(level, middle.below()) && !(ground.getBlock() instanceof FallingBlock) && !ground.hasBlockEntity();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-RING - 1, -1, -RING - 1), middle.offset(RING + 1, 3, RING + 1))) {
            BlockPos from = pos.subtract(middle);
            if (from.getY() >= 0) {
                level.setBlockAndUpdate(pos, (from.getY() == 0 && isInRing(from) ? ringStone(from) : Blocks.AIR).defaultBlockState());
            } else if (!level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                level.setBlockAndUpdate(pos, isFirm ? ground : Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        fill(level, middle);
        GateLinks.of(level.getServer()).add(level.dimension(), middle);
    }

    // The portal's own blocks notice when something beside them goes. The corners only touch them edge to edge.
    static void register() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (!state.is(Blocks.REDSTONE_BLOCK)) {
                return;
            }
            for (int x = -1; x <= 1; x += 2) {
                for (int z = -1; z <= 1; z += 2) {
                    BlockPos inside = pos.offset(x, 0, z);
                    BlockState portal = level.getBlockState(inside);
                    if (portal.is(GateModule.PORTAL) && PortalBlock.middle(portal, inside).equals(pos.offset(RING * x, 0, RING * z))) {
                        level.setBlockAndUpdate(inside, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        });
    }

    // What one sees and reads

    /** Grit jumps from the ground all around. */
    private static void dust(ServerLevel level, BlockPos middle, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos column = middle.offset(level.getRandom().nextInt(9) - 4, 0, level.getRandom().nextInt(9) - 4);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            BlockPos ground = Math.abs(top.getY() - middle.getY()) > 3 ? column : top;
            BlockState below = level.getBlockState(ground.below());
            if (!below.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), ground.getX() + 0.5, ground.getY() + 0.1, ground.getZ() + 0.5,
                    3, 0.3, 0.05, 0.3, 0.12);
            }
        }
    }

    private static void tell(ServerLevel level, BlockPos middle, String key) {
        level.getPlayers(player -> player.position().closerThan(Vec3.atCenterOf(middle), HEARD_WITHIN))
            .forEach(player -> player.sendSystemMessage(Component.translatable(key).withStyle(net.minecraft.ChatFormatting.ITALIC, net.minecraft.ChatFormatting.GRAY)));
    }

    private Gate() {
    }
}
