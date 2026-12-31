package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.gate.GateModule;
import dev.spellbeasts.places.BuiltPiece;
import dev.spellbeasts.shapeshifter.Lands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The altar on its island in a black lake: a round floor of pale stone two steps above the land, a stand for the piece of each
 * shapeshifter, a tall stone with a glowing rune behind each stand, and a black seal in the middle. Height 0 is the first block
 * above the ink.
 */
final class AltarPiece extends BuiltPiece {
    static final int SIZE = 45;
    private static final int C = SIZE / 2;
    /** Less than the ink lies above the bottom of the world, or nothing of the island is made. */
    private static final int BELOW = 30;
    private static final int ABOVE = 16;
    private static final double LAND = 19;
    private static final double FLOOR = 11.5;
    private static final double STANDS = 7;
    private static final double STONES = 14.5;
    /** What one stands on in front of the altar and on it. */
    static final int GROUND = 2;
    private static final int TOP = GROUND + 2;

    AltarPiece(BlockPos corner, Direction ahead) {
        super(WildSites.ALTAR, new BoundingBox(corner.getX(), corner.getY() - BELOW, corner.getZ(),
            corner.getX() + SIZE - 1, corner.getY() + ABOVE, corner.getZ() + SIZE - 1), ahead);
    }

    AltarPiece(CompoundTag tag) {
        super(WildSites.ALTAR, tag);
    }

    /** On the island, in front of the steps. */
    BlockPos front() {
        return getWorldPos(C, BELOW + GROUND, C - (int) STONES);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk,
                            ChunkPos chunkPos, BlockPos reference) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                BlockPos pos = getWorldPos(x, 0, z);
                if (chunk.isInside(pos)) {
                    column(level, chunk, x, z);
                }
            }
        }
        int count = Lands.values().length;
        for (int i = 0; i < count; i++) {
            // Half a step aside, so that nothing stands in the way in.
            double angle = Math.PI * (2 * i + 1) / count;
            double sin = Math.sin(angle), cos = -Math.cos(angle);
            put(level, chunk, GateModule.ALTAR_STAND, C + (int) Math.round(STANDS * sin), BELOW + TOP, C + (int) Math.round(STANDS * cos));
            stone(level, chunk, (int) Math.round(C + STONES * sin), (int) Math.round(C + STONES * cos), i);
        }
    }

    private void column(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = Math.hypot(x - C, z - C);
        // A ragged shore that slopes into the ink.
        double land = LAND - out + 2.4 * Math.sin(x * 0.5 + z * 0.2) + 1.6 * Math.cos(z * 0.6 - x * 0.3);
        if (land <= -2) {
            return;
        }
        int top = out <= FLOOR ? TOP : out <= FLOOR + 1 ? TOP - 1 : (int) Math.clamp(Math.floor(land / 2.2), -2, GROUND);
        for (int y = BELOW + top - 1; y >= 0; y--) {
            Block block;
            if (out <= FLOOR + 1) {
                block = y == BELOW + top - 1 ? floor(x, z, out) : RuinBlocks.PALE_STONE;
            } else {
                block = y == BELOW + top - 1 && top > 0 ? BookwildBlocks.CRIMSON_MOSS : y >= BELOW + top - 4 ? BookwildBlocks.PAPER_SOIL : BookwildBlocks.PRESSED_PAPER;
            }
            // Down to the bed of the lake.
            boolean isBed = y < BELOW - 3 && getBlock(level, x, y, z, chunk).isSolid();
            if (isBed) {
                break;
            }
            put(level, chunk, block, x, y, z);
        }
        for (int y = BELOW + Math.max(top, 0); y <= BELOW + ABOVE; y++) {
            put(level, chunk, Blocks.AIR, x, y, z);
        }
    }

    /** Dark, between a pale edge and a pale ring around the seal, with a line from the ring to each stand. */
    private Block floor(int x, int z, double out) {
        int across = x - C, along = z - C;
        if (Math.abs(across) <= 1 && Math.abs(along) <= 1) {
            return GateModule.ALTAR_SEAL;
        }
        if (Math.abs(across) <= 2 && Math.abs(along) <= 2) {
            return RuinBlocks.OLD_RUNE;
        }
        if (out > FLOOR - 1.5 || out < 4.5) {
            return RuinBlocks.PALE_STONE;
        }
        int count = Lands.values().length;
        double turn = Math.IEEEremainder(Math.atan2(across, -along) - Math.PI / count, 2 * Math.PI / count);
        return Math.abs(Math.sin(turn)) * out < 0.8 && out < STANDS ? RuinBlocks.OLD_RUNE : RuinBlocks.SMOOTH_BLACK_STONE;
    }

    /** Five wide and three thick, with its broad side to the middle and a rune on it. */
    private void stone(WorldGenLevel level, BoundingBox chunk, int x, int z, int rune) {
        boolean isAcross = Math.abs(z - C) > Math.abs(x - C);
        int tall = 10 + rune * 3 % 4;
        for (int side = -3; side <= 3; side++) {
            for (int deep = -1; deep <= 1; deep++) {
                int atX = isAcross ? x + side : x + deep, atZ = isAcross ? z + deep : z + side;
                // The upper corner has broken off.
                int top = tall - Math.max(0, side * (rune % 2 == 0 ? 1 : -1) - 1);
                for (int y = -3; y <= top; y++) {
                    boolean isCarved = deep != 0 && OldRunes.isCarved(rune, side, y - 3);
                    put(level, chunk, isCarved ? RuinBlocks.OLD_RUNE : RuinBlocks.PALE_STONE, atX, BELOW + y, atZ);
                }
            }
        }
    }
}
