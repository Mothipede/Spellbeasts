package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.lair.Tents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A Binders' camp, round, behind a bank of earth with leaning stakes. About the fire stand the big tent where they write down what
 * they have caught, the tents they sleep in, a lookout with their red flag, a frame with chains, a stone with a rune, and a cage. In some
 * camps a rare beast sits in it. Where each of them stands is what makes the layouts different.
 */
public final class CampPiece extends SitePiece {
    static final int SIZE = 39;
    public static final int LOOKS = 4;
    /** Of how many camps one has a beast in its cage. */
    static final int CAPTIVE_ONE_IN = 3;
    /** The fire, both ways. */
    private static final int M = SIZE / 2;
    /** Where the stakes stand, and the middle of what is inside of them. */
    private static final double BANK = 15;
    private static final double YARD = 9.7;
    /** How high the small tents are. */
    private static final int TENT = 6;
    /** How far the Binders walk from the fire. */
    private static final int STAY_WITHIN = 18;
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/binder_camp"));

    /** Which way each thing is from the fire, in degrees from ahead to the right. One comes in at 180. */
    private record Plan(int archive, int tower, int cage, int tent, int secondTent, int hooks, int stone) {
    }

    private static final Plan[] PLANS = {
            new Plan(0, -58, 62, 107, -100, -138, 143),
            new Plan(-75, 120, 72, -18, 25, -135, 152),
            new Plan(75, 8, -78, -34, -122, 130, -152),
            new Plan(-35, 78, 30, 122, -88, -130, 153)};
    private static final List<DyeColor> TENTS = List.of(DyeColor.GRAY, DyeColor.BROWN, DyeColor.LIGHT_GRAY, DyeColor.BLACK);

    /** Whether a rare beast sits in the cage. Otherwise it stands open. */
    private final boolean hasCaptive;

    public CampPiece(BlockPos corner, Direction ahead, int look, boolean hasCaptive) {
        super(BinderModule.CAMP_PIECE, corner, SIZE, ahead, look);
        this.hasCaptive = hasCaptive;
    }

    CampPiece(CompoundTag tag) {
        super(BinderModule.CAMP_PIECE, SIZE, tag);
        hasCaptive = tag.getBooleanOr("Captive", false);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putBoolean("Captive", hasCaptive);
    }

    @Override
    double fromYard(int x, int z) {
        return fromFire(x, z) - BANK;
    }

    private static double fromFire(int x, int z) {
        return Math.hypot(x - M, z - M);
    }

    /** The bank, which has sunk in here and there. */
    @Override
    int rise(int x, int z) {
        boolean isWayIn = z < M && Math.abs(x - M) < 5;
        return !isWayIn && Math.abs(fromFire(x, z) - BANK) < 0.5 + 1.2 * noise(x, z, 5, 3) ? 1 : 0;
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        Plan plan = PLANS[look % LOOKS];
        land(level, chunk);
        stakes(level, chunk);
        gate(level, chunk);
        fire(level, chunk);
        archive(level, chunk, at(plan.archive));
        tower(level, chunk, at(plan.tower));
        beast(level, chunk, at(plan.cage));
        tent(level, chunk, at(plan.tent));
        tent(level, chunk, at(plan.secondTent));
        hooks(level, chunk, at(plan.hooks));
        stone(level, chunk, at(plan.stone));
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (Math.hypot(x - at(plan.archive).x, z - at(plan.archive).z) < 3.8) {
                    put(level, chunk, Blocks.SPRUCE_PLANKS, x, -1, z);
                    continue;
                }
                boolean isWay = z < M && Math.abs(x - M) < 1.5 + 2 * noise(x, z, 4, 4);
                if (isHere(chunk, x, z) && (isWay || fromFire(x, z) < BANK - 1.5)) {
                    tread(level, chunk, x, z);
                }
            }
        }
        people(level, chunk);
    }

    // Places about the fire

    /** A place in the yard, and ways from there: {@code out} away from the fire and {@code right} of that, and the side of a block that looks to the fire. */
    private record Spot(int x, int z, double angle, Direction toFire) {
        int x(double out, double right) {
            return (int) Math.round(x + out * Math.sin(angle) + right * Math.cos(angle));
        }

        int z(double out, double right) {
            return (int) Math.round(z + out * Math.cos(angle) - right * Math.sin(angle));
        }

        /** One block towards the fire, along the straight way. In a piece north is ahead, where z grows. */
        int stepX() {
            return toFire.getStepX();
        }

        int stepZ() {
            return -toFire.getStepZ();
        }
    }

    private static Spot at(int degrees) {
        double angle = Math.toRadians(degrees);
        double x = Math.sin(angle);
        double z = Math.cos(angle);
        Direction toFire = Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.WEST : Direction.EAST : z > 0 ? BACK : AHEAD;
        // Doors and what stands inside look straight ahead, or they would be crooked.
        return new Spot((int) Math.round(M + YARD * x), (int) Math.round(M + YARD * z), Math.atan2(-toFire.getStepX(), toFire.getStepZ()), toFire);
    }

    /** One colour for each layout, with the Binders' red along the rim and at the pole. */
    private void cloth(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Tents.Shape shape) {
        Tents.build(this, level, chunk, x, y, z, shape, (out, angle, atX, up, atZ) -> shape.peak() != TENT && out > 0.92 && up >= shape.wall() || out < 0.2 ? DyeColor.RED
                : TENTS.get(look % LOOKS));
    }

    /** The big tent. Here they write down what they have caught, and here is what they have taken. */
    private void archive(WorldGenLevel level, BoundingBox chunk, Spot at) {
        cloth(level, chunk, at.x, 0, at.z, new Tents.Shape(4.2, 3, 8, 1.4, at.angle + Math.PI));
        fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, at.x, 5, at.z, at.x, 8, at.z);
        put(level, chunk, Blocks.SPRUCE_FENCE, at.x, 9, at.z);
        for (int right = -1; right <= 1; right++) {
            int x = at.x(3, right);
            int z = at.z(3, right);
            fill(level, chunk, Blocks.BOOKSHELF, x, 0, z, x, right == 0 ? 2 : 1, z);
        }
        candles(level, chunk, Blocks.CANDLE, at.x(3, 1), 2, at.z(3, 1), 3);
        loot(level, chunk, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), LOOT, at.x(0.5, 3), 0, at.z(0.5, 3));
        put(level, chunk, Blocks.CARTOGRAPHY_TABLE, at.x(0.5, -3), 0, at.z(0.5, -3));
        put(level, chunk, Blocks.DECORATED_POT, at.x(-1.4, -2.7), 0, at.z(-1.4, -2.7));
        // The place to the right of the lectern, at.x(1, 2) and at.z(1, 2), stays free for the stone on which runes are made.
        book(level, chunk, at.x - at.stepX(), 0, at.z - at.stepZ(), at.toFire);
        hang(level, chunk, at.x, 4, at.z);
    }

    /** For one of them, with a bed on the ground and a light at the pole. */
    private void tent(WorldGenLevel level, BoundingBox chunk, Spot at) {
        cloth(level, chunk, at.x, 0, at.z, new Tents.Shape(3.1, 0, TENT, 1.1, at.angle + Math.PI));
        put(level, chunk, Blocks.SPRUCE_FENCE, at.x, TENT, at.z);
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, at.toFire.getOpposite());
        put(level, chunk, bed.setValue(BedBlock.PART, BedPart.FOOT), at.x, 0, at.z);
        put(level, chunk, bed.setValue(BedBlock.PART, BedPart.HEAD), at.x - at.stepX(), 0, at.z - at.stepZ());
        hang(level, chunk, at.x, 3, at.z);
    }

    /** Legs that lean in, a round floor, and over the roof a flag that shows above the trees. */
    private void tower(WorldGenLevel level, BoundingBox chunk, Spot at) {
        int floor = 8;
        for (int side : new int[] {-1, 1}) {
            for (int end : new int[] {-1, 1}) {
                limb(chunk, logs(level, chunk, Blocks.SPRUCE_LOG), new double[] {at.x + 3 * side, 0, at.z + 3 * end, 0.6},
                        new double[] {at.x + 2 * side, 4, at.z + 2 * end, 0.6}, new double[] {at.x + 2 * side, floor + 4, at.z + 2 * end, 0.6});
            }
        }
        // Struts from the foot of the pole out to under the floor.
        for (Direction way : Direction.Plane.HORIZONTAL) {
            limb(chunk, logs(level, chunk, Blocks.STRIPPED_SPRUCE_LOG), new double[] {at.x, floor - 4, at.z, 0.6},
                    new double[] {at.x + 2 * way.getStepX(), floor - 1, at.z + 2 * way.getStepZ(), 0.6});
        }
        fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, at.x, 0, at.z, at.x, floor - 1, at.z);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double out = Math.hypot(x, z);
                if (out > 3.7) {
                    continue;
                }
                put(level, chunk, out < 2.9 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS, at.x + x, floor, at.z + z);
                if (out > 2.9) {
                    rail(level, chunk, Blocks.DARK_OAK_FENCE, (atX, atZ) -> {
                        double there = Math.hypot(atX - at.x, atZ - at.z);
                        return there > 2.8 && there < 3.7;
                    }, at.x + x, floor + 1, at.z + z);
                }
            }
        }
        for (int y = 0; y <= floor; y++) {
            put(level, chunk, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, at.toFire), at.x + at.stepX(), y, at.z + at.stepZ());
        }
        cloth(level, chunk, at.x, floor + 4, at.z, new Tents.Shape(3.7, 0, 3.5, 1.2, Double.NaN));
        hang(level, chunk, at.x - 1, floor + 4, at.z);
        put(level, chunk, Blocks.TARGET, at.x - at.stepX(), floor + 1, at.z - at.stepZ());
        int mast = floor + 4 + 4;
        fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, at.x, mast - 1, at.z, at.x, mast + 3, at.z);
        fill(level, chunk, Blocks.WOOL.red(), at.x + 1, mast + 2, at.z, at.x + 2, mast + 3, at.z);
        put(level, chunk, Blocks.WOOL.red(), at.x + 3, mast + 2, at.z);
    }

    /** The cage, empty or not. */
    private void beast(WorldGenLevel level, BoundingBox chunk, Spot at) {
        cage(level, chunk, at.x, 0, at.z, at.toFire, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.STRIPPED_DARK_OAK_LOG,
                Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, !hasCaptive), hasCaptive);
        if (hasCaptive) {
            captive(level, chunk, at.x, 0, at.z, beastLevel(level), BeastEntity::shutIn);
        } else {
            // It has been gone for a while, or hasn't been caught yet.
            put(level, chunk, Blocks.HAY_BLOCK, at.x + 1, 1, at.z + 1);
            put(level, chunk, Blocks.CARPET.pick(DyeColor.YELLOW), at.x - 1, 1, at.z + 1);
        }
    }

    /** A bent frame with chains, an anvil for them, and a straw figure to throw at. */
    private void hooks(WorldGenLevel level, BoundingBox chunk, Spot at) {
        limb(chunk, logs(level, chunk, Blocks.SPRUCE_LOG), new double[] {at.x - 3, 0, at.z, 0.6}, new double[] {at.x - 3, 2, at.z, 0.6},
                new double[] {at.x - 1, 4, at.z, 0.6}, new double[] {at.x + 1, 4, at.z, 0.6}, new double[] {at.x + 3, 2, at.z, 0.6}, new double[] {at.x + 3, 0, at.z, 0.6});
        // Something small sat in the lower one.
        put(level, chunk, Blocks.IRON_CHAIN, at.x - 1, 3, at.z);
        put(level, chunk, Blocks.IRON_BARS, at.x - 1, 2, at.z);
        hang(level, chunk, at.x + 1, 3, at.z);
        put(level, chunk, Blocks.ANVIL, at.x, 0, at.z);
        put(level, chunk, Blocks.SMITHING_TABLE, at.x + 1, 0, at.z);
        put(level, chunk, Blocks.HAY_BLOCK, at.x - 1, 0, at.z + 2);
        put(level, chunk, Blocks.TARGET, at.x - 1, 1, at.z + 2);
        put(level, chunk, Blocks.CARVED_PUMPKIN, at.x - 1, 2, at.z + 2);
    }

    /** Upright, with a round top and carvings down the middle. Candles burn at its foot. */
    private void stone(WorldGenLevel level, BoundingBox chunk, Spot at) {
        for (Direction side : new Direction[] {at.toFire.getClockWise(), at.toFire.getCounterClockWise()}) {
            int x = at.x + side.getStepX();
            int z = at.z - side.getStepZ();
            fill(level, chunk, Blocks.POLISHED_TUFF, x, 0, z, x, 3, z);
            stair(level, chunk, Blocks.POLISHED_TUFF_STAIRS, side.getOpposite(), Half.BOTTOM, x, 4, z);
            candles(level, chunk, Blocks.DYED_CANDLE.red(), x + at.stepX(), 0, z + at.stepZ(), 3);
        }
        fill(level, chunk, Blocks.POLISHED_TUFF, at.x, 0, at.z, at.x, 4, at.z);
        fill(level, chunk, Blocks.CHISELED_TUFF_BRICKS, at.x, 1, at.z, at.x, 3, at.z);
    }

    // Round about

    /** Sharpened logs that lean outwards. Here and there one has fallen out. */
    private void stakes(WorldGenLevel level, BoundingBox chunk) {
        for (int degrees = 0; degrees < 360; degrees += 12) {
            double x = Math.sin(Math.toRadians(degrees));
            double z = Math.cos(Math.toRadians(degrees));
            int footX = (int) Math.round(M + BANK * x);
            int footZ = (int) Math.round(M + BANK * z);
            if (Math.abs(degrees - 180) < 24 || chance(footX, 5, footZ, 6) == 0) {
                continue;
            }
            // One step out, to the side that it is on.
            int tipX = footX + (Math.abs(x) >= Math.abs(z) ? (int) Math.signum(x) : 0);
            int tipZ = footZ + (Math.abs(x) >= Math.abs(z) ? 0 : (int) Math.signum(z));
            int top = 3 + chance(footX, 6, footZ, 2);
            fill(level, chunk, Blocks.SPRUCE_LOG, footX, -1, footZ, footX, 2, footZ);
            fill(level, chunk, Blocks.SPRUCE_LOG, tipX, 2, tipZ, tipX, top, tipZ);
            put(level, chunk, Blocks.SPRUCE_FENCE, tipX, top + 1, tipZ);
        }
    }

    /** Two bent timbers that cross at the top, like the bow of a ship, and a lamp between them. */
    private void gate(WorldGenLevel level, BoundingBox chunk) {
        double z = M - BANK;
        for (int side : new int[] {-1, 1}) {
            limb(chunk, logs(level, chunk, Blocks.DARK_OAK_LOG), new double[] {M + 4 * side, -1, z, 1}, new double[] {M + 4.6 * side, 2, z, 1},
                    new double[] {M + 3.4 * side, 5, z, 1}, new double[] {M, 8, z, 0.7}, new double[] {M - 2.4 * side, 10, z, 0.6});
        }
        fill(level, chunk, Blocks.WOOL.red(), M - 1, 8, M - (int) BANK, M + 1, 8, M - (int) BANK);
        hang(level, chunk, M, 5, M - (int) BANK, 2);
    }

    /** A pot over it, and logs to sit on. */
    private void fire(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 1; x <= M + 1; x++) {
            for (int z = M - 1; z <= M + 1; z++) {
                put(level, chunk, x == M && z == M ? Blocks.CAMPFIRE : Blocks.COBBLESTONE_SLAB, x, 0, z);
            }
        }
        limb(chunk, logs(level, chunk, Blocks.STRIPPED_SPRUCE_LOG), new double[] {M - 2, 0, M, 0.6}, new double[] {M - 2, 2, M, 0.6}, new double[] {M, 4, M, 0.6},
                new double[] {M + 2, 2, M, 0.6}, new double[] {M + 2, 0, M, 0.6});
        put(level, chunk, Blocks.IRON_CHAIN, M, 3, M);
        put(level, chunk, Blocks.CAULDRON, M, 2, M);
        for (int side : new int[] {-1, 1}) {
            stair(level, chunk, Blocks.SPRUCE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, M + 4 * side, 0, M);
            limb(chunk, logs(level, chunk, Blocks.SPRUCE_LOG), new double[] {M + 3 * side, 0, M + 3, 0.6}, new double[] {M + 2 * side, 0, M + 3, 0.6});
        }
    }

    // Creatures

    private void people(WorldGenLevel level, BoundingBox chunk) {
        binder(level, chunk, BinderModule.CATCHER, M - 2, M - 3);
        binder(level, chunk, BinderModule.CATCHER, M + 2, M - 4);
        binder(level, chunk, BinderModule.GUARD, M + 1, 7);
        binder(level, chunk, BinderModule.SCRIBE, M, M + 3);
    }

    private void binder(WorldGenLevel level, BoundingBox chunk, EntityType<? extends Binder> type, int x, int z) {
        settle(level, chunk, type, beastLevel(level), x, 0, z, binder -> binder.setHomeTo(world(M, 0, M), STAY_WITHIN));
    }

    /** Not below II, because people come here with good gear. */
    private int beastLevel(WorldGenLevel level) {
        return Math.clamp(BeastEntity.wildLevel(level, world(M, 0, M)), 2, 3);
    }
}
