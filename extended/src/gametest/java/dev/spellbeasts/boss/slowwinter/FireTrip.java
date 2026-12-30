package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.boss.Arena;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What a player does at one of the fires: sneak, look at it and use the weapon on it. */
final class FireTrip {
    static void heatAt(ServerPlayer player, Arena arena, int fire) {
        BlockPos plan = SlowWinterArena.FIRES.get(fire);
        BlockPos pos = arena.at(plan.getX(), plan.getY(), plan.getZ());
        // Low in the block, because a campfire is less than half a block high.
        Vec3 embers = Vec3.atBottomCenterOf(pos).add(0, 0.2, 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, embers);
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(embers, Direction.UP, pos, false));
        player.setShiftKeyDown(false);
    }

    private FireTrip() {
    }
}
