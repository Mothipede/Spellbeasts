package dev.spellbeasts.beast.anvilback;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.ExtraBlocks;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Unbreaking: the item wears slowly and never breaks. Weapons get through armour, shields can't be shut, armour is
 * stronger while you stand still, on the chest it is a shell against explosions, and together with a Quarrymole a tool mines
 * 3x3.
 *
 * <p>The static methods answer questions of the mixins, for things the shared hooks don't cover.
 */
public final class AnvilbackPower extends BeastPower {
    /** The power at work. */
    static final SoundEvent POWER = ModSounds.register("power.anvilback");
    private static final double DRAWS_WITHIN = 8;
    /** Ticks. Longer than the pause between two pulls, and soon over once it is gone. */
    private static final long ANGRY_FOR = 40;

    // Ids instead of types: the game asks about items before any beast is registered.
    private static final Identifier ANVILBACK = Spellbeasts.id("anvilback");
    private static final Identifier QUARRYMOLE = Spellbeasts.id("quarrymole");
    private static final Identifier GOLDWING = Spellbeasts.id("goldwing");

    // All but CRACKS in percent, from docs/POWERS.md.
    private static final ByLevel SAVES = new ByLevel(40, 55, 70, 75, 80, 88, 95);
    private static final ByLevel PIERCES = new ByLevel(6, 10, 15, 20, 25, 32, 40);
    /** More damage to whatever wears armour, before the armour takes its share. */
    private static final ByLevel CRACKS = new ByLevel(0.5F, 1, 1.5F, 2, 2.5F, 3, 4);
    /** Less damage in the armour: always, and while standing still. */
    private static final ByLevel MOVES = new ByLevel(3, 4.5F, 6.5F, 8, 10, 12.5F, 16);
    private static final ByLevel STANDS = new ByLevel(6, 9, 13, 16, 20, 25, 32);
    /** On the chest: less damage from explosions, and less push. A level of Blast Protection takes off 8 and 15. */
    private static final ByLevel BLASTPROOF = new ByLevel(12, 16, 20, 25, 30, 38, 50);
    /**
     * Ticks since the player was last seen moving. Armour only looks every 10 ticks, so with 20 they have really stood
     * still for 10.
     */
    private static final int STILL_FOR = 20;

    /** Game time at which a player with this armour was last seen moving. */
    private static final AttachmentType<Long> MOVED_AT = AttachmentRegistry.create(Spellbeasts.id("anvilback_moved_at"));

    // In any item

    private static int levelIn(ItemStack stack) {
        return BeastItems.level(stack, ANVILBACK);
    }

    @Override
    public int onDurabilityLoss(ItemStack stack, int level, int amount) {
        return ThreadLocalRandom.current().nextFloat() * 100 < SAVES.at(level) ? 0 : amount;
    }

    /** The damage an item gets when something wants to set it to {@code value}: never so much that it breaks. */
    public static int limitWear(ItemStack stack, int value) {
        int most = stack.getMaxDamage() - 1;
        return value > most && levelIn(stack) > 0 ? most : value;
    }

    /**
     * Whether the item is down to its last durability. Until it is repaired it then does nothing: no damage, no armour, no
     * enchantments and no powers. {@code PowerEvents} and the mixins ask this.
     */
    public static boolean isWornOut(ItemStack stack) {
        return stack.nextDamageWillBreak() && levelIn(stack) > 0;
    }

    /** Whether right-clicking with the item does nothing. Worn out armour can still be put on. */
    public static boolean refusesUse(ItemStack stack) {
        return isWornOut(stack) && !Family.of(stack).contains(Family.ARMOUR);
    }

    /** Called when an item is about to be worn to this damage. Tells the player once if that wears it out, armour included. */
    public static void onWear(ServerPlayer player, ItemStack stack, int damage) {
        if (damage < stack.getMaxDamage() - 1 || levelIn(stack) == 0 || isWornOut(stack)) {
            return;
        }
        if (player.getUseItem() == stack) {
            // A raised shield.
            player.stopUsingItem();
        }
        player.sendOverlayMessage(Component.translatable("spellbeasts.anvilback.worn_out", stack.getHoverName()));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    // Weapons

    @Override
    public void onHit(PowerUse use, Hit hit) {
        crack(use, hit);
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        crack(use, hit);
    }

    private static void crack(PowerUse use, Hit hit) {
        if (hit.target().getArmorValue() > 0) {
            hit.add(use.at(CRACKS));
            hit.afterwards(() -> show(use.world(), hit.target()));
        }
    }

    /**
     * How much of the victim's armour works against this damage.
     *
     * @param armour the part of the damage it would stop, 0 to 1
     */
    public static float armourAgainst(DamageSource source, LivingEntity victim, float armour) {
        Weapon weapon = source.is(PowerDamage.BEAST_POWER) ? null : Weapon.of(source);
        int level = weapon == null ? 0 : levelIn(weapon.stack());
        if (level == 0 || !Family.of(weapon.stack()).contains(weapon.projectile() == null ? Family.MELEE : Family.RANGED)) {
            return armour;
        }
        float pierced = PIERCES.at(level) / 100;
        return armour * (1 - (victim instanceof Player ? pierced / 2 : pierced));
    }

    // Shield

    /** Whether the shield stays up although something is about to shut it. Shows it if so. */
    public static boolean keepsShieldUp(ServerLevel level, LivingEntity user, ItemStack shield) {
        if (levelIn(shield) == 0 || !(user instanceof Player)) {
            return false;
        }
        show(level, user);
        return true;
    }

    // Armour

    @Override
    public void armourTick(PowerUse use) {
        if (isMoving(use.player()) || !use.player().hasAttached(MOVED_AT)) {
            use.player().setAttached(MOVED_AT, use.world().getGameTime());
        }
        int chest = use.levelIn(EquipmentSlot.CHEST);
        if (chest > 0) {
            // The attribute that Blast Protection raises.
            use.modify(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, BLASTPROOF.at(chest) / 100, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    /** Asks for the keys and not for the position, so that being knocked about doesn't count. Falling and riding do. */
    private static boolean isMoving(ServerPlayer player) {
        Input keys = player.getLastClientInput();
        return keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump()
                || player.fallDistance > 1 || player.isFallFlying() || player.isPassenger();
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        // Hunger isn't a blow, and no shell keeps it out. The game's own Protection doesn't either.
        if (hurt.source().is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return;
        }
        ServerPlayer player = use.player();
        long movedAt = player.getAttachedOrElse(MOVED_AT, Long.MAX_VALUE);
        if (!isMoving(player) && use.world().getGameTime() - STILL_FOR >= movedAt) {
            hurt.multiply(1 - use.at(STANDS) / 100);
            show(use.world(), player);
        } else {
            // Without a sign, because in a fight on the move this is every blow.
            hurt.multiply(1 - use.at(MOVES) / 100);
        }
        int chest = use.levelIn(EquipmentSlot.CHEST);
        if (chest > 0 && hurt.source().is(DamageTypeTags.IS_EXPLOSION)) {
            hurt.multiply(1 - BLASTPROOF.at(chest) / 100);
        }
    }

    // Wide Bore: with a Quarrymole in the same pickaxe or shovel

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        ItemStack tool = use.stack();
        // With a Goldwing as well, an ore belongs to Motherlode.
        boolean motherlode = BeastItems.level(tool, GOLDWING) > 0 && state.is(ConventionalBlockTags.ORES);
        if (!isWideBore(tool) || motherlode) {
            return;
        }
        float hardness = state.getDestroySpeed(use.world(), pos);
        List<BlockPos> around = new ArrayList<>();
        for (BlockPos other : square(pos, minedFace(use.player(), pos))) {
            BlockState there = use.world().getBlockState(other);
            // Only what this tool is made for. That also leaves out torches, chests and the like.
            if (there.getDestroySpeed(use.world(), other) <= hardness && tool.getDestroySpeed(there) > 1 && !there.hasBlockEntity()) {
                around.add(other.immutable());
            }
        }
        ExtraBlocks.mine(use, around);
    }

    private static boolean isWideBore(ItemStack stack) {
        return BeastItems.level(stack, QUARRYMOLE) > 0 && (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS));
    }

    @Override
    public @Nullable Component describePair(ItemStack stack, Family family, int level) {
        return family == Family.TOOLS && isWideBore(stack)
                ? Component.translatable("power.spellbeasts.pair.wide_bore").withStyle(ChatFormatting.GOLD) : null;
    }

    private static Iterable<BlockPos> square(BlockPos middle, Direction.Axis face) {
        int x = face == Direction.Axis.X ? 0 : 1;
        int y = face == Direction.Axis.Y ? 0 : 1;
        int z = face == Direction.Axis.Z ? 0 : 1;
        return BlockPos.betweenClosed(middle.offset(-x, -y, -z), middle.offset(x, y, z));
    }

    /** Which way the side points that the player mined. The game doesn't pass it on, so look again. */
    private static Direction.Axis minedFace(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = AABB.clip(List.of(new AABB(BlockPos.ZERO)), eye, eye.add(look.scale(player.blockInteractionRange() + 1)), pos);
        return (hit == null ? Direction.getApproximateNearest(look) : hit.getDirection()).getAxis();
    }

    // Showing it

    private static void show(ServerLevel level, LivingEntity at) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()),
                at.getX(), at.getY(0.6), at.getZ(), 8, at.getBbWidth() / 3, 0.2, at.getBbWidth() / 3, 0.05);
        level.playSound(null, at.getX(), at.getY(), at.getZ(), AnvilbackPower.POWER, SoundSource.PLAYERS, 1, 1);
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        int saves = (int) SAVES.at(level);
        return switch (family) {
            case MELEE, RANGED -> new Object[] {CRACKS.text(level), (int) PIERCES.at(level), saves};
            case TOOLS, GUARD -> new Object[] {saves};
            case ARMOUR -> new Object[] {MOVES.text(level), STANDS.text(level), saves};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return slot == EquipmentSlot.CHEST ? new Object[] {BLASTPROOF.text(level)} : null;
    }

    @Override
    public void tickHelping(BeastEntity tortoise, ServerLevel level, ServerPlayer owner) {
        if (tortoise.tickCount % 10 != 0) {
            return;
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class, tortoise.getBoundingBox().inflate(DRAWS_WITHIN), mob -> mob.getTarget() == owner)) {
            mob.setTarget(tortoise);
            // Piglins and others like them keep their target somewhere else.
            Brain<?> brain = mob.getBrain();
            if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
                brain.setMemory(MemoryModuleType.ATTACK_TARGET, tortoise);
            }
            // Piglins forget a target at once if they aren't angry at it.
            if (brain.checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.REGISTERED)) {
                brain.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, tortoise.getUUID(), ANGRY_FOR);
            }
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY(1.1), mob.getZ(), 1, 0, 0, 0, 0);
        }
    }
}
