package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.ExtraBlocks;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Efficiency: quick blows, quick digging, a crossbow that is quick to load, roots that hold what you hit, eyes for the dark, and
 * an axe that fells trees.
 */
public final class QuarrymolePower extends BeastPower {
    /** Its power holds a creature, or fells a tree. */
    static final SoundEvent POWER = ModSounds.register("power.quarrymole");
    private static final ByLevel ATTACK_SPEED = new ByLevel(4, 7, 10, 13, 17, 22, 30);
    /** Percent less time to load a crossbow. A level of Quick Charge saves a quarter of a second of 1.25. */
    private static final ByLevel QUICK_CHARGE = new ByLevel(12, 18, 24, 30, 38, 48, 60);
    private static final ByLevel HOLD_SECONDS = new ByLevel(0.5F, 0.7F, 0.9F, 1.1F, 1.4F, 1.7F, 2.2F);
    private static final ByLevel MINING_SPEED = new ByLevel(3, 6, 12, 19, 28, 38, 50);
    private static final ByLevel LOGS = new ByLevel(4, 8, 12, 16, 24, 32, 48);
    private static final ByLevel SEES_AFTER_SECONDS = new ByLevel(10, 8, 6, 5, 4, 2, 1);

    private static final int HOLD_PAUSE = 100;
    /** A tree is looked over up to this many logs for its leaves. Enough for the bare trunk of a giant spruce. */
    private static final int LARGEST_TREE = 128;

    /** Below this light it counts as dark, and below this light from the sky as being under a roof. */
    private static final int DARK = 8;
    /** The screen flickers in the last 200 ticks of night vision, so it is renewed before that. */
    private static final int VISION_TICKS = 260;
    private static final int RENEW_BELOW = 220;
    /** How long the player has been in the dark, in ticks. */
    private static final AttachmentType<Integer> IN_THE_DARK = AttachmentRegistry.create(Spellbeasts.id("in_the_dark"));

    @Override
    public void wornTick(PowerUse use) {
        // A tool in the other hand doesn't dig, and a sword there doesn't strike.
        if (use.stack() != use.player().getMainHandItem()) {
            return;
        }
        // An axe is asked only once, although it is in both families.
        Set<Family> families = Family.of(use.stack());
        if (families.contains(Family.MELEE)) {
            // Of the total: a share of the bare hand's speed would be far more than it says on a slow weapon.
            use.modify(Attributes.ATTACK_SPEED, use.at(ATTACK_SPEED) / 100, Operation.ADD_MULTIPLIED_TOTAL);
        }
        if (families.contains(Family.TOOLS)) {
            // The attribute that Efficiency raises. It only counts for blocks the tool is made for.
            use.modify(Attributes.MINING_EFFICIENCY, use.at(MINING_SPEED), Operation.ADD_VALUE);
        }
    }

    /**
     * How long a crossbow takes to load, in seconds, after Quick Charge has had its say. A share of what is left, so that both
     * together never load in no time. The client asks too, to draw it.
     */
    public static float chargeTime(ItemStack crossbow, float seconds) {
        int level = BeastItems.level(crossbow, QuarrymoleModule.TYPE.id());
        return level == 0 ? seconds : seconds * (1 - QUICK_CHARGE.at(level) / 100);
    }

    // Holding

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        hit.afterwards(() -> hold(use, hit.target()));
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        hold(use, creature);
    }

    /** Roots hold a creature that can be held. The pause only starts when they do. */
    private static void hold(PowerUse use, LivingEntity creature) {
        if (creature.isAlive() && Targets.canControl(creature) && use.tryUse(HOLD_PAUSE)) {
            Targets.hold(creature, Math.round(use.at(HOLD_SECONDS) * 20));
            showAt(use, creature.getOnPos(), creature.getX(), creature.getY(), creature.getZ());
        }
    }

    /** Crumbs of this block fly up, with the sound of breaking roots. */
    private static void showAt(PowerUse use, BlockPos block, double x, double y, double z) {
        BlockState state = use.world().getBlockState(block);
        if (!state.isAir()) {
            use.world().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x, y + 0.1, z, 12, 0.3, 0.1, 0.3, 0.1);
        }
        use.world().playSound(null, x, y, z, QuarrymolePower.POWER, SoundSource.PLAYERS, 0.8F, 1);
    }

    // Felling

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        if (use.stack().is(ItemTags.AXES) && state.is(BlockTags.LOGS)) {
            List<BlockPos> tree = treeAround(use.world(), pos, state);
            if (!tree.isEmpty()) {
                ExtraBlocks.mine(use, tree.subList(0, Math.min(tree.size(), (int) use.at(LOGS))));
                // The first ones break at once, unless the player sneaks or something forbids it.
                if (use.world().getBlockState(tree.getFirst()).isAir()) {
                    use.world().playSound(null, pos, QuarrymolePower.POWER, SoundSource.PLAYERS, 0.8F, 1);
                }
            }
        }
    }

    /**
     * The logs of the same kind joined to this one, at its height or above, nearest first, or nothing if no natural leaves
     * touch any of them. Leaves that a player has placed don't count, so a log house alone stays standing. One that touches
     * a tree of the same wood can still lose logs.
     */
    static List<BlockPos> treeAround(ServerLevel level, BlockPos cut, BlockState log) {
        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(cut));
        Queue<BlockPos> open = new ArrayDeque<>(List.of(cut));
        boolean hasLeaves = false;
        while (!open.isEmpty() && logs.size() < LARGEST_TREE) {
            BlockPos at = open.remove();
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                BlockPos next = near.immutable();
                if (next.getY() < cut.getY() || !seen.add(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (state.is(log.getBlock())) {
                    logs.add(next);
                    open.add(next);
                } else if (state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)) {
                    hasLeaves = true;
                }
            }
        }
        return hasLeaves ? logs : List.of();
    }

    // Seeing

    @Override
    public void armourTick(PowerUse use) {
        ServerPlayer player = use.player();
        ServerLevel level = use.world();
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
        // Potions show particles or an icon, so this one is ours.
        boolean ours = vision != null && vision.isAmbient() && !vision.isVisible() && !vision.showIcon();
        // Not canSeeSky, or every gap between the leaves of a forest would switch it off.
        if (level.getBrightness(LightLayer.SKY, eyes) >= DARK) {
            player.removeAttached(IN_THE_DARK);
            if (ours) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
            return;
        }
        int dark = level.getMaxLocalRawBrightness(eyes) < DARK ? player.getAttachedOrElse(IN_THE_DARK, 0) + 10 : 0;
        player.setAttached(IN_THE_DARK, dark);
        // Once it has begun it stays on under the roof, or every torch would switch it off.
        boolean wanted = ours ? vision.getDuration() < RENEW_BELOW : vision == null && dark >= use.at(SEES_AFTER_SECONDS) * 20;
        if (wanted) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, VISION_TICKS, 0, true, false, false));
        }
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {ATTACK_SPEED.text(level)};
            case RANGED, GUARD -> new Object[] {HOLD_SECONDS.text(level)};
            case TOOLS -> new Object[] {MINING_SPEED.text(level), LOGS.text(level)};
            case ARMOUR -> new Object[] {SEES_AFTER_SECONDS.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] weaponNumbers(WeaponKind kind, int level) {
        return kind == WeaponKind.CROSSBOW ? new Object[] {QUICK_CHARGE.text(level)} : null;
    }
}
