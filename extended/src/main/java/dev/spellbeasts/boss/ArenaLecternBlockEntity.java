package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.journal.Deed;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Runs the fight in one arena, and is the only thing that remembers how it stands. It saves whether its key was ever used,
 * whether the boss was beaten, and whether it has shut the door. A fight itself is never saved: whenever something ends it
 * (everyone dead or gone, the chunk unloaded, a restart, Peaceful), the boss is gone, sleeps again at full health, and the
 * door is open.
 */
public final class ArenaLecternBlockEntity extends BlockEntity {
    static final BlockEntityType<ArenaLecternBlockEntity> TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Spellbeasts.id("arena_lectern"), new BlockEntityType<>(ArenaLecternBlockEntity::new, Set.of()));

    /** Essence that wakes a beaten boss once more. */
    static final int ESSENCE_TO_WAKE = 8;
    /** How long nobody alive may be inside before the boss goes back to sleep. */
    static final int RESET_AFTER = 10 * 20;

    /** The arenas where a boss is awake. Server thread only; {@link ArenaRules} protects their blocks. */
    static final Set<ArenaLecternBlockEntity> AWAKE = new HashSet<>();

    /** Whether a key has woken the boss before. Then nobody needs one here again: whoever dies in the fight may lose theirs. */
    private boolean isUnlocked;
    private boolean beaten;
    private @Nullable Boss boss;
    private int emptyTicks;
    /** Whether the bars in the doorway are its own. Saved, because the game may stop in the middle of a fight. */
    private boolean isShut;

    ArenaLecternBlockEntity(BlockPos pos, BlockState state) {
        super(TYPE, pos, state);
    }

    public Arena arena() {
        return new Arena(BossType.of(getBlockState().getBlock()), getBlockPos(), getBlockState().getValue(LecternBlock.FACING));
    }

    /** The boss while it is awake, or null. */
    public @Nullable Boss boss() {
        return boss;
    }

    /** A player uses something, or an empty hand, on the lectern. */
    void use(ServerPlayer player, ItemStack stack) {
        if (boss != null) {
            return;
        }
        BossType<?> type = arena().boss();
        if (type.key() == null) {
            // Something around the lectern takes the keys, and calls wakeBy.
            player.sendOverlayMessage(Component.translatable("spellbeasts.arena.needs_keys"));
            return;
        }
        boolean isKey = stack.is(type.key());
        boolean isEssence = Essence.isOf(stack, type.beast()) && stack.getCount() >= ESSENCE_TO_WAKE;
        if (beaten && isKey) {
            // For a key that wasn't there when the boss fell.
            glow(stack);
        }
        if (beaten && !isEssence) {
            player.sendOverlayMessage(Component.translatable("spellbeasts.arena.needs_essence", ESSENCE_TO_WAKE, type.beast().displayName()));
        } else if (!beaten && !isUnlocked && !isKey) {
            player.sendOverlayMessage(Component.translatable("spellbeasts.arena.needs_key", new ItemStack(type.key()).getHoverName()));
        } else if (wakeBy(player) && beaten) {
            stack.consume(ESSENCE_TO_WAKE, player);
        }
    }

    /** Wakes the boss for this player, who has brought what it takes. @return whether that worked */
    public boolean wakeBy(ServerPlayer player) {
        if (boss != null) {
            return false;
        }
        if (player.level().getDifficulty() == Difficulty.PEACEFUL) {
            player.sendOverlayMessage(Component.translatable("spellbeasts.arena.peaceful"));
            return false;
        }
        return wake(player.level());
    }

    /** Makes the arena whole, shuts the door and brings the boss. @return whether that worked */
    private boolean wake(ServerLevel level) {
        Arena arena = arena();
        arena.mend(level);
        arena.setDoor(level, true);
        isShut = true;
        isUnlocked = true;
        setChanged();
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, AABB.of(arena.bounds()))) {
            if (!player.isSpectator() && !arena.contains(player.position()) && arena.owns(player.blockPosition())) {
                // They stood in the doorway, or in a hole in the wall that is closed now.
                Vec3 inside = arena.standAt(0, 1, 2);
                player.teleportTo(inside.x, inside.y, inside.z);
            }
        }
        boss = arena.boss().entity().create(level, EntitySpawnReason.TRIGGERED);
        boss.wakeIn(this);
        emptyTicks = 0;
        AWAKE.add(this);
        play(level, BossModule.DOOR_SHUT);
        if (!level.addFreshEntity(boss)) {
            endFight(level);
            return false;
        }
        return true;
    }

    static void serverTick(Level world, BlockPos pos, BlockState state, ArenaLecternBlockEntity lectern) {
        ServerLevel level = (ServerLevel) world;
        if (lectern.boss == null) {
            if (lectern.isShut) {
                // The game stopped, or the chunk was unloaded, in the middle of a fight.
                lectern.openDoor(level);
            }
            return;
        }
        Arena arena = lectern.arena();
        boolean isEmpty = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && arena.contains(player.position())).isEmpty();
        lectern.emptyTicks = isEmpty ? lectern.emptyTicks + 1 : 0;
        if (lectern.boss.isRemoved() || lectern.emptyTicks >= RESET_AFTER || level.getDifficulty() == Difficulty.PEACEFUL) {
            lectern.endFight(level);
        }
    }

    /** The boss has lost its last health. */
    void onBeaten(ServerLevel level) {
        beaten = true;
        setChanged();
        Arena arena = arena();
        for (ServerPlayer player : level.getPlayers(player -> arena.contains(player.position()))) {
            Deed.ELDER_BEATEN.done(player);
            if (arena.boss().key() == null) {
                continue;
            }
            for (ItemStack stack : player.getInventory()) {
                if (stack.is(arena.boss().key())) {
                    glow(stack);
                }
            }
        }
        // Let go of it first, so that it stays for its death animation.
        boss = null;
        endFight(level);
    }

    /** The keys of all Elders wake Hundredhide, but only once they glow. A line on them says where they belong. */
    static void glow(ItemStack key) {
        key.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        key.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("spellbeasts.key.glows"))));
    }

    /** Whether the Elder of this key has been beaten. */
    public static boolean isGlowing(ItemStack key) {
        return key.getOrDefault(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
    }

    private void endFight(ServerLevel level) {
        if (boss != null) {
            boss.discard();
            boss = null;
        }
        AWAKE.remove(this);
        openDoor(level);
        play(level, BossModule.DOOR_OPEN);
    }

    private void openDoor(ServerLevel level) {
        arena().setDoor(level, false);
        isShut = false;
        setChanged();
    }

    private void play(ServerLevel level, SoundEvent sound) {
        level.playSound(null, getBlockPos(), sound, SoundSource.BLOCKS, 2, 1);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel) {
            // Its boss notices by itself, see Boss.
            AWAKE.remove(this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("Unlocked", isUnlocked);
        output.putBoolean("Beaten", beaten);
        output.putBoolean("Shut", isShut);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        isUnlocked = input.getBooleanOr("Unlocked", false);
        beaten = input.getBooleanOr("Beaten", false);
        isShut = input.getBooleanOr("Shut", false);
    }
}
