package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.util.ExtendedSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The Catcher as Extended has him: with the third chain he takes the strongest beast out of the item in the player's hand and
 * runs. From then on {@link LostBeasts} owes it to the player: whatever takes him out of the world, it goes back to its owner as
 * a book.
 */
public final class RobbingCatcher extends Catcher {
    /** He runs with his catch, but not further than this from where he took it. */
    private static final int RUNS_WITHIN = 32;

    /**
     * A beast in his book, and whose it is. Never saved with him, or there would be two of it after a restart.
     *
     * @param home where he belongs when he doesn't run, or null if nowhere
     */
    private record Loot(BoundBeast beast, UUID owner, @Nullable BlockPos home, int homeRadius) {
    }

    private @Nullable Loot loot;

    public RobbingCatcher(EntityType<? extends Catcher> type, Level level) {
        super(type, level);
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        return loot == null ? super.pickAttack(target, distance) : null;
    }

    // Robbing

    @Override
    protected void rob(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        // Books are safe from him, because they are no weapon, and Elders are too big for his.
        BoundBeast beast = loot == null && BeastItems.canHold(held) ? BeastItems.strongest(held, false) : null;
        if (beast == null) {
            super.rob(player);
            return;
        }
        player.sendOverlayMessage(Component.translatable("spellbeasts.binder.robbed", beast.displayName(), held.getHoverName()));
        BeastItems.remove(held, beast.type());
        LostBeasts.lend(player.level().getServer(), player.getUUID(), beast);
        loot = new Loot(beast, player.getUUID(), hasHome() ? getHomePosition() : null, getHomeRadius());
        setPersistenceRequired();
        setGlowingTag(true);
        setHomeTo(blockPosition(), RUNS_WITHIN);
        playSound(ExtendedSounds.ROB, 1, 1);
        ((ServerLevel) level()).sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1), player.getZ(), 40, 0.5, 0.5, 0.5, 1);
    }

    /** Gives the beast back to its owner. Safe to call more than once: he forgets it the first time. */
    private void giveBack(ServerLevel level) {
        if (loot != null) {
            Loot returned = loot;
            loot = null;
            setGlowingTag(false);
            LostBeasts.giveBackLent(level.getServer(), returned.owner, returned.beast);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && isDeadOrDying()) {
            giveBack(level);
        }
    }

    /** Every other way to disappear, like a command, unloading or a portal. */
    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (level() instanceof ServerLevel level) {
            giveBack(level);
        }
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (loot != null) {
            runFrom(target);
        } else {
            super.moveInFight(target, distance);
        }
    }

    /** Once he has what he came for, he doesn't want to get at anybody. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return loot != null || super.canReach(target);
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (loot != null) {
            output.putBoolean("WasRunning", true);
            output.storeNullable("HomeBefore", BlockPos.CODEC, loot.home);
            output.putInt("HomeRadiusBefore", loot.homeRadius);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // The glow shows where the beast is. It was saved with him, but the beast wasn't.
        setGlowingTag(false);
        if (input.getBooleanOr("WasRunning", false)) {
            clearHome();
            input.read("HomeBefore", BlockPos.CODEC).ifPresent(home -> setHomeTo(home, input.getIntOr("HomeRadiusBefore", 0)));
        }
    }
}
