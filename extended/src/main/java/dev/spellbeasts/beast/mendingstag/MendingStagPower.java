package dev.spellbeasts.beast.mendingstag;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Mends the item it lives in and heals its owner. In a hoe it also replants crops. */
public final class MendingStagPower extends BeastPower {
    private static final int HELP_INTERVAL = 40;
    private static final double HELP_RANGE = 8;

    private static final ByLevel REPAIR = new ByLevel(1, 2, 3, 4, 5, 6, 8);
    private static final ByLevel KILL = new ByLevel(1, 1, 1.5F, 2, 2.5F, 3, 4);
    private static final ByLevel FRIEND = new ByLevel(2, 2.5F, 3.5F, 4.5F, 5.5F, 7, 10);
    private static final ByLevel GUARD = new ByLevel(0.5F, 0.5F, 1, 1, 1.5F, 2, 3);
    /** Armour: seconds without being hurt until the healing starts, and seconds for each health point then. */
    private static final ByLevel CALM = new ByLevel(10, 9, 8, 7, 6, 5, 4);
    private static final ByLevel PULSE = new ByLevel(6, 5, 4, 3.5F, 3, 2.5F, 1.5F);

    private static final int REPAIR_INTERVAL = 100;
    private static final int KILL_PAUSE = 40;
    private static final int GUARD_PAUSE = 80;

    /** Crops that aren't {@link CropBlock}s: each needs an "age", and must drop the item it is planted with. */
    private static final TagKey<Block> REPLANTS = TagKey.create(Registries.BLOCK, Spellbeasts.id("replants"));

    // Repairing

    @Override
    public void wornTick(PowerUse use) {
        // Called every 10 ticks, so exactly one call falls into the first 10 of each interval.
        if (use.stack().isDamaged() && use.world().getGameTime() % REPAIR_INTERVAL < 10) {
            use.stack().setDamageValue(use.stack().getDamageValue() - (int) use.at(REPAIR));
            ServerPlayer player = use.player();
            use.world().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY(0.6), player.getZ(), 3, 0.4, 0.3, 0.4, 0);
        }
    }

    /** An item that an Anvilback keeps from breaking comes back to life by itself. */
    @Override
    public boolean repairs() {
        return true;
    }

    // Healing

    @Override
    public void onKill(PowerUse use, LivingEntity victim) {
        // A bow heals friends instead, see onFriendHit.
        if (use.family() == Family.MELEE) {
            healOwner(use, KILL, KILL_PAUSE);
        }
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        healOwner(use, GUARD, GUARD_PAUSE);
    }

    private static void healOwner(PowerUse use, ByLevel amount, int pause) {
        ServerPlayer player = use.player();
        if (player.getHealth() < player.getMaxHealth() && use.tryUse(pause)) {
            heal(use.world(), player, use.at(amount));
        }
    }

    @Override
    public void onFriendHit(PowerUse use, Hit hit) {
        healInstead(use, hit);
    }

    /** Golems belong to nobody, so the core lets powers harm them. This one is good to them all the same. */
    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        if (hit.target() instanceof AbstractGolem) {
            healInstead(use, hit);
        }
    }

    private static void healInstead(PowerUse use, Hit hit) {
        // A golem or a stranger's pet that is after a player gets no help.
        if (!Targets.isHostile(hit.target())) {
            hit.cancel();
            // The game has just told your wolves that you attacked this one.
            use.player().setLastHurtMob(null);
            heal(use.world(), hit.target(), use.at(FRIEND));
        }
    }

    private static void heal(ServerLevel level, LivingEntity target, float amount) {
        target.heal(amount);
        level.sendParticles(ParticleTypes.HEART, target.getX(), target.getY(1), target.getZ(), 3, 0.4, 0.2, 0.4, 0);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY(0.6), target.getZ(), 6, 0.4, 0.4, 0.4, 0);
        level.playSound(null, target, MendingStagModule.HEAL, target.getSoundSource(), 1, 1);
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        use.pause((int) (use.at(CALM) * 20));
    }

    @Override
    public void armourTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (player.getHealth() < player.getMaxHealth() && use.tryUse((int) (use.at(PULSE) * 20))) {
            // Quiet and small, because it goes on for as long as you are hurt.
            player.heal(1);
            use.world().sendParticles(ParticleTypes.HEART, player.getX(), player.getY(1), player.getZ(), 1, 0.3, 0.1, 0.3, 0);
        }
    }

    // Replanting

    /** Done with the drops, because one of the seeds among them goes back into the ground. */
    @Override
    public void modifyDrops(PowerUse use, LootContext loot, List<ItemStack> drops) {
        BlockState crop = loot.getOptional(LootContextParams.BLOCK_STATE);
        Vec3 origin = loot.getOptional(LootContextParams.ORIGIN);
        if (crop == null || origin == null || !use.stack().is(ItemTags.HOES) || use.player().isShiftKeyDown()) {
            return;
        }
        ServerLevel level = use.world();
        BlockPos pos = BlockPos.containing(origin);
        BlockState seedling = seedlingOf(crop);
        if (seedling == null || !level.isEmptyBlock(pos) || !seedling.canSurvive(level, pos)) {
            return;
        }
        // The item you would get by picking the block is the one it is planted with, in vanilla and in mods.
        Item seed = crop.getCloneItemStack(level, pos, false).getItem();
        for (ItemStack drop : drops) {
            if (drop.is(seed)) {
                drop.shrink(1);
                drops.removeIf(ItemStack::isEmpty);
                level.setBlockAndUpdate(pos, seedling);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0);
                level.playSound(null, pos, MendingStagModule.HEAL, use.player().getSoundSource(), 0.6F, 1.3F);
                return;
            }
        }
    }

    /** The crop as it is right after planting, or null if this isn't a ripe crop. */
    private static @Nullable BlockState seedlingOf(BlockState crop) {
        if (crop.getBlock() instanceof CropBlock block) {
            return block.isMaxAge(crop) ? block.getStateForAge(0) : null;
        }
        // A stem isn't used up by its fruit, so whoever breaks one wants it gone.
        if (crop.is(REPLANTS) && !(crop.getBlock() instanceof StemBlock)) {
            for (Property<?> property : crop.getProperties()) {
                if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                    List<Integer> ages = age.getPossibleValues();
                    // Everything else stays, for example the side of the tree that cocoa hangs on.
                    return crop.getValue(age).equals(ages.getLast()) ? crop.setValue(age, ages.getFirst()) : null;
                }
            }
        }
        return null;
    }

    // Tooltip

    @Override
    protected Object[] numbers(Family family, int level) {
        String repair = REPAIR.text(level);
        return switch (family) {
            case MELEE -> new Object[] {KILL.text(level), repair};
            case RANGED -> new Object[] {FRIEND.text(level), repair};
            case TOOLS -> new Object[] {repair};
            case GUARD -> new Object[] {GUARD.text(level), repair};
            case ARMOUR -> new Object[] {CALM.text(level), PULSE.text(level), repair};
        };
    }

    @Override
    public void tickHelping(BeastEntity stag, ServerLevel level, ServerPlayer owner) {
        if (stag.tickCount % HELP_INTERVAL == 0 && stag.distanceTo(owner) < HELP_RANGE && owner.getHealth() < owner.getMaxHealth()) {
            owner.heal(1);
            level.sendParticles(ParticleTypes.HEART, owner.getX(), owner.getY(1), owner.getZ(), 1, 0.3, 0.2, 0.3, 0);
            // Sparks that fly from its antlers to the one it heals.
            level.sendParticles(new TrailParticleOption(owner.getEyePosition().add(0, -0.4, 0), MendingStagModule.GREEN, 12),
                    stag.getX(), stag.getY(1.1), stag.getZ(), 8, 0.4, 0.3, 0.4, 0);
        }
    }
}
