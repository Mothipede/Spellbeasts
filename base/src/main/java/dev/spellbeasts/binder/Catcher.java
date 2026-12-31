package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Puts chains on a player. At the third he snatches what the player holds and throws it behind him, for them to come and get. */
public class Catcher extends Binder {
    public static final Attack SLAP = new Attack("slap", 14, 4, 16, 2.5F, 4);
    public static final Attack CHAIN_THROW = new Attack("chain_throw", 20, 10, 20, 16, 2.5F);
    public static final List<Attack> ATTACKS = List.of(SLAP, CHAIN_THROW);

    /** Blocks a tick that he steps into his slap, because whoever moves is out of his reach by the time it lands. */
    private static final double SLAP_STEP = 0.7;
    /** Any closer and he stands in the player's face, where neither can see what he does. */
    private static final double SLAP_STOP = 2;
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
    private static final int SLOWNESS = 100;
    /** Throws what he has snatched about 5 blocks far. */
    private static final double SNATCH_THROW = 0.4;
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
        if (!hasLineOfSight(target)) {
            return null;
        }
        // Sooner at somebody who eats or draws a bow.
        if (untilThrow <= (isBusy(target) ? THROW_PAUSE / 2 : 0) && distance >= THROW_FROM && distance <= THROW_WITHIN) {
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
                // He slides on for about twice as far as he steps.
                double room = getTarget() == null ? SLAP_STEP : (distanceTo(getTarget()) - SLAP_STOP) / 2;
                dash(Math.clamp(room, 0, SLAP_STEP));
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

    /** The third chain is on. */
    protected void rob(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS), this);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS, 1), this);
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return;
        }
        player.sendOverlayMessage(Component.translatable("spellbeasts.binder.snatched", held.getHoverName()));
        ItemEntity snatched = new ItemEntity(level(), getX(), getEyeY(), getZ(), held.copyAndClear());
        snatched.setDeltaMovement(position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(SNATCH_THROW).add(0, 0.3, 0));
        snatched.setPickUpDelay(20);
        // Nobody should lose their sword for good, to fire, time or somebody else.
        snatched.setTarget(player.getUUID());
        snatched.setUnlimitedLifetime();
        snatched.setPermanentlyInvulnerable(true);
        level().addFreshEntity(snatched);
        playSound(BinderSounds.THROW, 1, 0.8F);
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
        if ((dartOut > 0 || isTooHigh) && distance < THROW_FROM) {
            runFrom(target);
        } else {
            super.moveInFight(target, distance);
        }
    }

    /** His chain gets people down from where he can't go. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) <= THROW_WITHIN && hasLineOfSight(target) || super.canReach(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        untilThrow--;
        dartOut = currentAttack() == null ? dartOut - 1 : DART_OUT;
    }
}
