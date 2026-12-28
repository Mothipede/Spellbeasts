package dev.spellbeasts.bookwild;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A folded page that carries you down. Hold use in the air to glide where you look. It wears out after
 * {@link #SECONDS} seconds in the air, enough for several drops off a cliff.
 *
 * <p>It moves the player from {@link #onUseTick}, which runs on both sides, so there is nothing to send over the network.
 */
public class PageGliderItem extends Item {
    static final int SECONDS = 24;

    /** Falling speed while gliding, in blocks per tick. */
    private static final double SINK = -0.11;
    /** Forward speed it settles at, a bit faster than a sprint. */
    private static final double SPEED = 0.42;

    public PageGliderItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!canGlide(player)) {
            return InteractionResult.PASS;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000; // as long as the button is held, like a bow
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksLeft) {
        if (!canGlide(entity)) {
            entity.stopUsingItem();
            return;
        }
        Vec3 motion = entity.getDeltaMovement();
        Vec3 ahead = Vec3.directionFromRotation(0.0F, entity.getYRot()).scale(SPEED);
        // Ease towards the look direction, so turning feels like banking and not like steering a cart.
        entity.setDeltaMovement(
            motion.x + (ahead.x - motion.x) * 0.12,
            motion.y < SINK ? motion.y + (SINK - motion.y) * 0.35 : motion.y,
            motion.z + (ahead.z - motion.z) * 0.12);
        entity.resetFallDistance();
        if (!level.isClientSide() && ticksLeft % 20 == 0) {
            stack.hurtAndBreak(1, entity, entity.getUsedItemHand());
        }
    }

    private static boolean canGlide(LivingEntity entity) {
        return !entity.onGround() && !entity.isInWater() && !entity.isInLava() && !entity.onClimbable() && !entity.isPassenger() && !entity.isFallFlying();
    }
}