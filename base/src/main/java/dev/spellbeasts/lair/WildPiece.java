package dev.spellbeasts.lair;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Shapes without straight lines. The lairs of the water and the snow share it. */
abstract class WildPiece extends LairPiece {
    protected WildPiece(StructurePieceType type, Layout layout, BlockPos door, Direction ahead) {
        super(type, layout, door, ahead);
    }

    protected WildPiece(StructurePieceType type, Layout layout, CompoundTag tag) {
        super(type, layout, tag);
    }

    // Numbers

    /** Hills from 0 to 1, about this many blocks from one to the next. The same place always gives the same, like {@link #chance}. */
    protected final double noise(int x, int z, int scale, int salt) {
        return noise(x, z, scale, scale, salt);
    }

    /** How far this place is from the nearest point of a line through these places. */
    protected static double fromLine(double[][] line, double x, double z) {
        double nearest = Double.MAX_VALUE;
        for (int i = 1; i < line.length; i++) {
            double alongX = line[i][0] - line[i - 1][0];
            double alongZ = line[i][1] - line[i - 1][1];
            double part = Math.clamp(((x - line[i - 1][0]) * alongX + (z - line[i - 1][1]) * alongZ) / (alongX * alongX + alongZ * alongZ), 0, 1);
            nearest = Math.min(nearest, Math.hypot(x - line[i - 1][0] - part * alongX, z - line[i - 1][1] - part * alongZ));
        }
        return nearest;
    }

    // Shapes

    /** A ball of old rock. Strung together they make arches, roots and boulders. */
    protected final void ball(WorldGenLevel level, BoundingBox chunk, Mix mix, double x, double y, double z, double radius) {
        for (int atX = Mth.floor(x - radius); atX <= Mth.ceil(x + radius); atX++) {
            for (int atZ = Mth.floor(z - radius); atZ <= Mth.ceil(z + radius); atZ++) {
                if (isHere(chunk, atX, atZ)) {
                    for (int atY = Mth.floor(y - radius); atY <= Mth.ceil(y + radius); atY++) {
                        if (Mth.square(atX - x) + Mth.square(atY - y) + Mth.square(atZ - z) <= radius * radius) {
                            mix(level, chunk, mix, atX, atY, atZ);
                        }
                    }
                }
            }
        }
    }

    /** From one end to the other, both included, without gaps. */
    protected final void beam(WorldGenLevel level, BoundingBox chunk, BlockState state, double x0, double y0, double z0, double x1, double y1, double z1) {
        int steps = Mth.ceil(2 * Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0))));
        for (int i = 0; i <= steps; i++) {
            double part = steps == 0 ? 0 : i / (double) steps;
            put(level, chunk, state, (int) Math.round(Mth.lerp(part, x0, x1)), (int) Math.round(Mth.lerp(part, y0, y1)), (int) Math.round(Mth.lerp(part, z0, z1)));
        }
    }
}
