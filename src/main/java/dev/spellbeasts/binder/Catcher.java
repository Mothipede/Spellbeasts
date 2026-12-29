package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Puts chains on a player, and at the third takes the strongest beast out of the item in their hand and runs. From then on
 * {@link LostBeasts} owes it to the player: whatever takes him out of the world, it goes back to its owner as a book.
 */
public final class Catcher extends Binder {
    public static final Attack SLAP = new Attack("slap", 14, 4, 16, 2.5F, 4);
    public static final Attack CHAIN_THROW = new Attack("chain_throw", 20, 10, 20, 16, 2.5F);
    public static final List<Attack> ATTACKS = List.of(SLAP, CHAIN_THROW);

    /** Blocks a tick that he steps into his slap, because whoever moves is out of his reach by the time it lands. */
    private static final double SLAP_STEP = 0.7;
    /** Fast enough to catch up with someone who runs from him. */
    private static final double HOOK_SPEED = 1.8;
    private static final double THROW_FROM = 6;
    /** Less than the chain is long, so that someone who runs away is still within its length when it gets there. */
    private static final double THROW_WITHIN = 12;
    private static final int THROW_PAUSE = 100;
    /** Pulls about 5 blocks far. */
    private static final double PULL = 0.75;
    /** How long he keeps away after an attack before he darts in again. */
    private static final int DART_OUT = 25;
    private static final int WEAKNESS = 200;
    /** He runs with his catch, but not further than this from where he took it. */
    private static final int RUNS_WITHIN = 32;

    /** A beast in his book, and whose it is. Never saved with him, or there would be two of it after a restart. */
    private record Loot(BoundBeast beast, UUID owner) {
    }

    private @Nullable Loot loot;
    private int untilThrow;
    private int dartOut;

    public Catcher(EntityType<? extends Catcher> type, Level level) {
        super(type, level);
    }

    @Override
    public List<Attack> attacks() {
        return ATTACKS;
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (loot != null || !hasLineOfSight(target)) {
            return null;
        }
        if (untilThrow <= 0 && distance >= THROW_FROM && distance <= THROW_WITHIN) {
            untilThrow = THROW_PAUSE;
            return CHAIN_THROW;
        }
        return distance < SLAP.reach() + 1 ? SLAP : null;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return AIM_LOCK + (attack == CHAIN_THROW ? distance / HOOK_SPEED : SLAP.active() / 2.0);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SLAP) {
            if (tick == SLAP.windUp()) {
                playSound(BinderSounds.SLAP, 1, 1);
            }
            if (SLAP.isActive(tick)) {
                // Narrow, because he comes along: whoever backs off or turns round in time gets away.
                strikeInFront(SLAP, 70);
                dash(SLAP_STEP);
            }
        } else if (tick < CHAIN_THROW.windUp()) {
            if (tick % 5 == 0) {
                playSound(BinderSounds.WHIRL, 1, 0.9F + tick * 0.02F);
            }
        } else if (tick == CHAIN_THROW.windUp()) {
            playSound(BinderSounds.THROW, 1, 1);
            Vec3 from = getEyePosition().add(aim().scale(0.5));
            new ChainHook(BinderModule.CHAIN_HOOK, level).shoot(this, CHAIN_THROW, from, towardsTarget(from).scale(HOOK_SPEED));
        }
    }

    /** Called only for hits that hurt, so a raised shield keeps the chain off. */
    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == CHAIN_THROW) {
            // Never past him.
            double speed = Math.min(PULL, (distanceTo(victim) - 1) / 7);
            toss(victim, position().subtract(victim.position()), speed);
        } else if (victim instanceof ServerPlayer player) {
            int chains = Chains.on(player) + 1;
            playSound(BinderSounds.CHAIN_ON, 1, 0.8F + chains * 0.15F);
            Chains.set(player, chains < Chains.FULL ? chains : 0);
            if (chains >= Chains.FULL) {
                rob(player);
            }
        }
    }

    // Robbing

    private void rob(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        // Books are safe from him, because they are no weapon, and Elders are too big for his.
        BoundBeast beast = loot == null && BeastItems.canHold(held) ? BeastItems.strongest(held, false) : null;
        if (beast == null) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS), this);
            return;
        }
        player.sendOverlayMessage(Component.translatable("spellbeasts.binder.robbed", beast.displayName(), held.getHoverName()));
        BeastItems.remove(held, beast.type());
        LostBeasts.lend(player.level().getServer(), player.getUUID(), beast);
        loot = new Loot(beast, player.getUUID());
        setPersistenceRequired();
        setGlowingTag(true);
        setHomeTo(blockPosition(), RUNS_WITHIN);
        playSound(BinderSounds.ROB, 1, 1);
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

    /** Each hit that a player lands on him takes a chain off. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof ServerPlayer player && Chains.on(player) > 0) {
            Chains.set(player, Chains.on(player) - 1);
            playSound(BinderSounds.CHAIN_OFF, 1, 1.2F);
            trickWorked();
        }
        return hurt;
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        // From right below somebody he could neither slap nor throw.
        boolean isTooHigh = target.getY() - getY() > SLAP.reach();
        if (loot != null || (dartOut > 0 || isTooHigh) && distance < THROW_FROM) {
            runFrom(target);
        } else {
            super.moveInFight(target, distance);
        }
    }

    /** His chain gets people down from where he can't go. Once he has what he came for, he doesn't want to get at anybody. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return loot != null || distanceTo(target) <= THROW_WITHIN && hasLineOfSight(target) || super.canReach(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        untilThrow--;
        dartOut = currentAttack() == null ? dartOut - 1 : DART_OUT;
    }

    // Saving

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // The glow shows where the beast is. It was saved with him, but the beast wasn't.
        setGlowingTag(false);
    }
}
