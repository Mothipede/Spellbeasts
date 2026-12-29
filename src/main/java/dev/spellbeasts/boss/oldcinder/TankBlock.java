package dev.spellbeasts.boss.oldcinder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** The copper of the tanks. Shooting it does the same as pulling the lever below. */
final class TankBlock extends Block {
    TankBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (level instanceof ServerLevel server) {
            server.getEntitiesOfClass(OldCinder.class, new AABB(hit.getBlockPos()).inflate(32), LivingEntity::isAlive)
                    .forEach(cinder -> cinder.tip(hit.getBlockPos()));
        }
    }
}
