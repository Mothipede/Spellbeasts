package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A puffball in the snow. Whoever steps on it stands in a cloud of ice dust and sees nothing for a moment. It grows back. */
public class SnowPuffBlock extends PaperPlantBlock {
    public static final BooleanProperty BURST = BooleanProperty.create("burst");

    /** The game time at which somebody can see again. Only their own client knows it, which shows the dust as fog. */
    private static final AttachmentType<Long> DUST = AttachmentRegistry.create(Spellbeasts.id("snow_dust"),
        builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));
    private static final int DUST_TICKS = 50;
    /** How far the dust gets to somebody's eyes. */
    private static final double CLOUD = 1.5;
    /** Random ticks it takes on average to grow back, each about a minute. */
    private static final int GROWS_BACK = 4;
    private static final VoxelShape BALL = Block.box(2, 0, 2, 14, 10, 14);
    private static final VoxelShape HUSK = Block.box(3, 0, 3, 13, 4, 13);

    public SnowPuffBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BURST, false));
    }

    /** Ticks until the dust is out of somebody's eyes, 0 if they see well. Works on both sides. */
    public static int dustLeft(Player player) {
        return Math.clamp(player.getAttachedOrElse(DUST, 0L) - player.level().getGameTime(), 0, DUST_TICKS);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BURST);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BURST) ? HUSK : BALL;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (state.getValue(BURST) || !(entity instanceof Player) || !(level instanceof ServerLevel server) || !entity.getBoundingBox().intersects(BALL.bounds().move(pos))) {
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(BURST, true));
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        server.sendParticles(ParticleTypes.POOF, x, y + 0.3, z, 30, 0.5, 0.5, 0.5, 0.06);
        server.sendParticles(ParticleTypes.SNOWFLAKE, x, y + 0.5, z, 40, 0.5, 0.6, 0.5, 0.08);
        level.playSound(null, pos, BookwildSounds.PUFF_BURST, SoundSource.BLOCKS, 1, 1);
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(CLOUD))) {
            player.setAttached(DUST, level.getGameTime() + DUST_TICKS);
        }
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(BURST);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(GROWS_BACK) == 0) {
            level.setBlockAndUpdate(pos, state.setValue(BURST, false));
        }
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(HarmfulPlantBlock.FROZEN_GROUND);
    }
}
