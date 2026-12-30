package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.ExtraBlocks;
import dev.spellbeasts.power.PowerTargets;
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
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Fortune: more from every block and creature, everything comes to you, and the bird often brings an arrow for your bow. */
public final class GoldwingPower extends BeastPower {
    static final SoundEvent SOUND = ModSounds.register("power.goldwing");
    /** On a helper: the game time from which it may rob the next mob. */
    private static final AttachmentType<Long> NEXT_ROBBERY = AttachmentRegistry.create(Spellbeasts.id("next_robbery"));

    /**
     * Ores and crops. With a Hushmoth in the same tool, the pair Light Fingers, they get Fortune and all other blocks Silk
     * Touch; the Hushmoth sees to that by leaving these alone.
     */
    private static final TagKey<Block> LOVES_FORTUNE = TagKey.create(Registries.BLOCK, Spellbeasts.id("loves_fortune"));
    private static final Identifier HUSHMOTH = Spellbeasts.id("hushmoth");
    /** With this one in the same pickaxe it makes the pair Motherlode. */
    private static final Identifier QUARRYMOLE = Spellbeasts.id("quarrymole");
    private static final int VEIN = 32;
    private static final String ROBBED = "spellbeasts.robbed";

    /** Levels of Fortune or Looting. The half is a chance of one level more, rolled for each block and creature. */
    private static final ByLevel LUCK = new ByLevel(1, 2, 2.5F, 3, 4, 5, 6);
    /** Percent. Never all of them, because this also saves tipped arrows, which Infinity doesn't. */
    private static final ByLevel ARROW_CHANCE = new ByLevel(15, 22, 30, 38, 46, 58, 75);
    private static final ByLevel RIP_CHANCE = new ByLevel(15, 25, 35, 50, 65, 80, 100);
    private static final ByLevel DRIFT_RANGE = new ByLevel(2, 2.5F, 3, 3.5F, 4, 5, 6);

    @Override
    public int dropEnchantment(PowerUse use, ResourceKey<Enchantment> enchantment, @Nullable BlockState block) {
        ResourceKey<Enchantment> mine = use.family() == Family.TOOLS ? Enchantments.FORTUNE : Enchantments.LOOTING;
        return enchantment == mine ? Mth.floor(use.at(LUCK) + use.world().getRandom().nextFloat()) : 0;
    }

    @Override
    public void onKill(PowerUse use, LivingEntity victim) {
        show(use.world(), victim.position().add(0, victim.getBbHeight() / 2, 0));
        // A dead player's things stay with the dead player.
        if (use.family() == Family.RANGED && !(victim instanceof Player)) {
            use.world().getEntitiesOfClass(ItemEntity.class, victim.getBoundingBox().inflate(1), item -> item.tickCount == 0)
                    .forEach(item -> Fetch.bring(item, use.player()));
        }
    }

    @Override
    public boolean savesArrow(PowerUse use) {
        if (WeaponKind.of(use.stack()) != WeaponKind.BOW || use.world().getRandom().nextFloat() * 100 >= use.at(ARROW_CHANCE)) {
            return false;
        }
        show(use.world(), use.player().getEyePosition());
        return true;
    }

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        if (state.is(LOVES_FORTUNE)) {
            show(use.world(), Vec3.atCenterOf(pos));
        }
        if (state.is(ConventionalBlockTags.ORES) && isMotherlode(use.stack())) {
            ExtraBlocks.mine(use, vein(use.world(), pos, state));
        }
    }

    /** Whether this is a pickaxe with both beasts of the pair. */
    private static boolean isMotherlode(ItemStack tool) {
        return tool.is(ItemTags.PICKAXES) && BeastItems.level(tool, QUARRYMOLE) > 0;
    }

    /** The rest of an ore vein, nearest first: blocks of the same ore that touch, also at a corner. */
    private static List<BlockPos> vein(ServerLevel level, BlockPos start, BlockState ore) {
        List<BlockPos> vein = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        Queue<BlockPos> open = new ArrayDeque<>(List.of(start));
        while (!open.isEmpty()) {
            BlockPos middle = open.remove();
            for (BlockPos next : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
                if (seen.add(next.immutable()) && level.isLoaded(next) && isSameOre(ore, level.getBlockState(next))) {
                    vein.add(next.immutable());
                    open.add(next.immutable());
                    // The first block is broken already and counts too.
                    if (vein.size() == VEIN - 1) {
                        return vein;
                    }
                }
            }
        }
        return vein;
    }

    /** Also true for the same ore in another stone: a vein often runs from stone into deepslate. */
    private static boolean isSameOre(BlockState ore, BlockState other) {
        return other.is(ore.getBlock()) || other.is(ConventionalBlockTags.ORES)
                && ore.tags().anyMatch(tag -> tag.location().getPath().startsWith("ores/") && other.is(tag));
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (canDisarm(creature) && use.world().getRandom().nextFloat() * 100 < use.at(RIP_CHANCE)) {
            disarm(use.player(), creature);
        }
    }

    @Override
    public void armourTick(PowerUse use) {
        ServerPlayer player = use.player();
        if (player.isShiftKeyDown()) {
            return;
        }
        double range = use.at(DRIFT_RANGE);
        // Experience isn't pulled here, because in the game it already comes from further away than this.
        for (ItemEntity item : use.world().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(range),
                item -> item.distanceTo(player) <= range && Fetch.isFree(item, player))) {
            Fetch.nudge(item, player);
            Goldwing.glitter(use.world(), item.position().add(0, 0.2, 0), 1, 0.1);
        }
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED, TOOLS -> new Object[] {LUCK.text(level)};
            case GUARD -> new Object[] {RIP_CHANCE.text(level)};
            case ARMOUR -> new Object[] {DRIFT_RANGE.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] weaponNumbers(WeaponKind kind, int level) {
        return kind == WeaponKind.BOW ? new Object[] {ARROW_CHANCE.text(level)} : null;
    }

    @Override
    public @Nullable Component describePair(ItemStack stack, Family family, int level) {
        List<Component> pairs = new ArrayList<>();
        if (family == Family.TOOLS && isMotherlode(stack)) {
            pairs.add(Component.translatable("power.spellbeasts.pair.motherlode", VEIN));
        }
        if (family == Family.TOOLS && BeastItems.level(stack, HUSHMOTH) > 0) {
            pairs.add(Component.translatable("power.spellbeasts.pair.light_fingers"));
        }
        return pairs.isEmpty() ? null : ComponentUtils.formatList(pairs, Component.literal(". ")).copy().withStyle(ChatFormatting.GOLD);
    }

    // Shared with the bird

    /** The nearest hostile mob around the owner that a helper can rob, or null. */
    static @Nullable LivingEntity armedNear(ServerLevel level, ServerPlayer owner, double range) {
        return PowerTargets.hostilesNear(level, owner.position(), range).stream().filter(GoldwingPower::canDisarm).findFirst().orElse(null);
    }

    /** Mobs that a power may push around, that hold something, and that were not robbed before. */
    private static boolean canDisarm(LivingEntity creature) {
        return creature instanceof Mob mob && mob.isAlive() && Targets.canControl(mob) && !mob.entityTags().contains(ROBBED)
                && slotToRob(mob) != null;
    }

    /** The hand with something to take. What a mob would never drop isn't really there, like the goods a villager shows. */
    private static @Nullable EquipmentSlot slotToRob(Mob mob) {
        for (EquipmentSlot slot : List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)) {
            if (!mob.getItemBySlot(slot).isEmpty() && mob.getDropChances().byEquipment(slot) > 0) {
                return slot;
            }
        }
        return null;
    }

    /** Takes the item out of the creature's hand and lets it fly to the player. Works once for each creature. */
    static void disarm(ServerPlayer player, LivingEntity creature) {
        Mob mob = (Mob) creature;
        EquipmentSlot slot = slotToRob(mob);
        ItemStack stack = mob.getItemBySlot(slot);
        if (!mob.getDropChances().isPreserved(slot) && stack.isDamageableItem()) {
            // As worn as when a dead mob drops it. Something it picked up from a player stays as it is.
            int max = stack.getMaxDamage();
            stack.setDamageValue(max - mob.getRandom().nextInt(1 + mob.getRandom().nextInt(Math.max(max - 3, 1))));
        }
        mob.setItemSlot(slot, ItemStack.EMPTY);
        mob.addTag(ROBBED);
        ItemEntity item = new ItemEntity(player.level(), mob.getX(), mob.getY(0.7), mob.getZ(), stack);
        player.level().addFreshEntity(item);
        Fetch.bring(item, player);
        show(player.level(), mob.getEyePosition());
    }

    /** Gold and a jingle, wherever the power did something. */
    private static void show(ServerLevel level, Vec3 at) {
        Goldwing.glitter(level, at, 8, 0.3);
        level.playSound(null, at.x, at.y, at.z, SOUND, SoundSource.PLAYERS, 0.4F, 1.2F);
    }

    @Override
    public void tickHelping(BeastEntity bird, ServerLevel level, ServerPlayer owner) {
        if (bird.tickCount % 10 != 0) {
            return;
        }
        LivingEntity armed = level.getGameTime() < bird.getAttachedOrElse(NEXT_ROBBERY, 0L) ? null : armedNear(level, owner, 12);
        if (armed != null) {
            bird.getNavigation().moveTo(armed, 1.4);
            if (bird.distanceTo(armed) < 2.5) {
                disarm(owner, armed);
                bird.setAttached(NEXT_ROBBERY, level.getGameTime() + 100);
            }
            return;
        }
        ItemEntity drop = level.getNearestEntity(level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(12),
                item -> item.distanceTo(owner) > 2 && Fetch.isFree(item, owner)), bird.getX(), bird.getY(), bird.getZ());
        if (drop != null) {
            bird.getNavigation().moveTo(drop, 1.6);
            if (bird.distanceTo(drop) < 3) {
                level.getEntitiesOfClass(ItemEntity.class, bird.getBoundingBox().inflate(3), item -> Fetch.isFree(item, owner))
                        .forEach(item -> Fetch.bring(item, owner));
            }
        }
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> Fetch.reserveDrops(dead));
    }
}
