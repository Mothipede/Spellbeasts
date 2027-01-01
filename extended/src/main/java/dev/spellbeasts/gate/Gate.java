package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.gate.KeyBlock.Lock;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The portal to the Bookwild: four {@link KeyBlock}s around an empty middle. Once a key has turned in each, a splash of Dragon's Breath in the
 * middle opens it, once the Ender Dragon has been beaten. Where it leads is in {@link GateTravel}.
 */
public final class Gate {
    /** Everything falls silent for this long before it opens. */
    private static final int SILENCE = 30;
    private static final double HEARD_WITHIN = 24;

    // Finding it

    /** Whether four key blocks in this state stand around {@code middle}. */
    static boolean isRing(BlockGetter level, BlockPos middle, Lock lock) {
        return Direction.Plane.HORIZONTAL.stream().allMatch(side -> isLock(level.getBlockState(middle.relative(side)), lock));
    }

    private static boolean isLock(BlockState state, Lock lock) {
        return state.is(GateModule.KEY_BLOCK) && state.getValue(KeyBlock.LOCK) == lock;
    }

    /** The middle between this key block and three others that are unlocked too, or null. */
    static @Nullable BlockPos middleBeside(BlockGetter level, BlockPos keyBlock) {
        return Direction.Plane.HORIZONTAL.stream().map(keyBlock::relative).filter(middle -> isReady(level, middle)).findFirst().orElse(null);
    }

    private static boolean isReady(BlockGetter level, BlockPos middle) {
        return level.getBlockState(middle).canBeReplaced() && isRing(level, middle, Lock.TURNED);
    }

    /** How many key blocks near this one are unlocked, itself included. */
    static int turnedAround(BlockGetter level, BlockPos keyBlock) {
        return Math.min(4, (int) BlockPos.betweenClosedStream(keyBlock.offset(-2, 0, -2), keyBlock.offset(2, 0, 2))
            .filter(pos -> isLock(level.getBlockState(pos), Lock.TURNED)).count());
    }

    // Opening it

    /** With the fourth lock the ground trembles, and a line in the chat hints at what is missing. */
    static void onKeyTurned(ServerLevel level, BlockPos keyBlock) {
        BlockPos middle = middleBeside(level, keyBlock);
        if (middle == null) {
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
        // It breaks on the ground in the middle, or on the top or the inner side of one of the key blocks.
        BlockPos middle = BlockPos.betweenClosedStream(hit.offset(-1, -1, -1), hit.offset(1, 0, 1)).map(BlockPos::immutable)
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
            // By a key block that belongs to this portal alone, or it might open the one on its other side.
            BlockPos opener = Direction.Plane.HORIZONTAL.stream().map(middle::relative).filter(block -> middle.equals(middleBeside(level, block)))
                .findFirst().orElse(middle.north());
            level.scheduleTick(opener, GateModule.KEY_BLOCK, SILENCE);
            GateTravel.prepare(level, middle);
        }
    }

    private static boolean isDragonBeaten(ServerLevel level) {
        ServerLevel end = level.getServer().getLevel(Level.END);
        return end == null || end.getDragonFight() == null || end.getDragonFight().hasPreviouslyKilledDragon();
    }

    /** Fills the middle. The four key blocks must stand there already. */
    public static void open(ServerLevel level, BlockPos middle) {
        fill(level, middle);
        GateLinks.of(level.getServer()).add(level.dimension(), middle);
        GateTravel.prepare(level, middle);
        level.playSound(null, middle, GateModule.PORTAL_OPENS, SoundSource.BLOCKS, 2, 1);
        level.sendParticles(new DustParticleOptions(0xFF5A3C, 1.4F), middle.getX() + 0.5, middle.getY() + 1, middle.getZ() + 0.5, 80, 0.4, 1.2, 0.4, 0.2);
        level.sendParticles(ParticleTypes.EXPLOSION, middle.getX() + 0.5, middle.getY() + 1, middle.getZ() + 0.5, 1, 0, 0, 0, 0);
        dust(level, middle, 100);
    }

    private static void fill(ServerLevel level, BlockPos middle) {
        // Without shape updates, or the first blocks would fall back while the others are still missing.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockState open = GateModule.KEY_BLOCK.defaultBlockState().setValue(KeyBlock.LOCK, Lock.OPEN);
        Direction.Plane.HORIZONTAL.forEach(side -> level.setBlock(middle.relative(side), open, flags));
        level.setBlock(middle, GateModule.PORTAL.defaultBlockState(), flags);
    }

    /** The other end of a portal, which appears by itself: an open one on a floor of black stone. */
    static void build(ServerLevel level, BlockPos middle) {
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, -1, -2), middle.offset(2, 3, 2))) {
            boolean isFloor = pos.getY() < middle.getY();
            level.setBlockAndUpdate(pos, (isFloor ? RuinBlocks.SMOOTH_BLACK_STONE : Blocks.AIR).defaultBlockState());
        }
        fill(level, middle);
        GateLinks.of(level.getServer()).add(level.dimension(), middle);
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
