package dev.spellbeasts.boss;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A boss with two feeble attacks in a small stone room, to test what all bosses share. */
public final class TestBoss extends Boss {
    static final Attack POKE = new Attack("poke", 12, 2, 6, 20, 1);
    static final Attack NUDGE = new Attack("nudge", 12, 2, 6, 20, 1);
    static final int RADIUS = 6;
    static final int HEIGHT = 5;

    public static final BossType<TestBoss> TYPE = BossType.register("test_boss", TestBoss::new, 1.8F, 2, attributes(90, 4),
            List.of(PHASE_CHANGE, POKE, NUDGE), EmberwolfModule.TYPE, new Room(), SoundEvents.MUSIC_DRAGON,
            FighterSounds.VANILLA, BossEvent.BossBarColor.RED);

    /** What it attacked with, in order. */
    final List<Attack> done = new ArrayList<>();
    /** The phases that began. */
    final List<Integer> phases = new ArrayList<>();
    /** Everything it could do is what is in here. */
    List<Attack> options = List.of(POKE, NUDGE);

    private TestBoss(EntityType<? extends TestBoss> entityType, Level level) {
        super(entityType, level);
    }

    /** Loads this class, which registers the boss. */
    public static void register() {
    }

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        return options;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (attack != PHASE_CHANGE && tick == attack.windUp()) {
            done.add(attack);
            strikeInFront(attack, 360);
        }
    }

    @Override
    protected void onPhase(ServerLevel level, int phase) {
        phases.add(phase);
    }

    @Override
    protected float share(DamageSource source) {
        return isOpen() ? 1.5F : 1;
    }

    private static final class Room extends ArenaPlan {
        private Room() {
            super(RADIUS, HEIGHT);
        }

        @Override
        protected BlockState blockAt(int x, int y, int z) {
            boolean isInside = Math.max(Math.abs(x), Math.abs(z)) <= RADIUS && y >= 1 && y <= HEIGHT;
            return (isInside ? Blocks.AIR : Blocks.STONE).defaultBlockState();
        }
    }
}
