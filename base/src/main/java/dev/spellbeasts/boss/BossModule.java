package dev.spellbeasts.boss;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** What the bosses share, and {@code /spellbeasts boss <id>}, which builds an arena to try one. */
public final class BossModule {
    /** The door of an arena shuts because its boss wakes. */
    static final SoundEvent DOOR_SHUT = ModSounds.register("arena.shut");
    /** The door of an arena opens because the fight is over. */
    static final SoundEvent DOOR_OPEN = ModSounds.register("arena.open");

    public static final EntityType<FloorLine> LINE = ArenaThing.register("floor_line", FloorLine::new, 0.1F);
    public static final EntityType<FloorRing> RING = ArenaThing.register("floor_ring", FloorRing::new, 0.1F);

    public static void register() {
        ArenaRules.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
            LiteralArgumentBuilder<CommandSourceStack> boss = Commands.literal("boss");
            for (BossType<?> type : BossType.all()) {
                boss.then(Commands.literal(type.id().getPath()).executes(context -> buildAround(context.getSource(), type)));
            }
            // The game adds this to the rest of the command, which has the same name.
            dispatcher.register(Commands.literal(Spellbeasts.MOD_ID)
                    .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(boss));
        });
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            if (SpellbeastsConfig.isExtended()) {
                keys().forEach(output::accept);
            }
        });
    }

    /** The keys of all Elders. */
    private static List<Item> keys() {
        return BossType.all().stream().<Item>map(BossType::key).filter(Objects::nonNull).toList();
    }

    /** What wakes this boss: its own key, or four glowing ones of other Elders. */
    static List<ItemStack> keysFor(BossType<?> type) {
        if (type.key() != null) {
            return List.of(new ItemStack(type.key()));
        }
        List<ItemStack> keys = keys().stream().limit(4).map(ItemStack::new).toList();
        keys.forEach(ArenaLecternBlockEntity::glow);
        return keys;
    }

    /** Builds an arena with the player inside, looking at the lectern, and hands over what wakes the boss. */
    private static int buildAround(CommandSourceStack source, BossType<?> type) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();
        Direction ahead = player.getDirection();
        Arena arena = new Arena(type, player.blockPosition().relative(ahead, 3), ahead.getOpposite());
        arena.build(level, arena.bounds());
        // In a fortress this is the end of the Key Hall: some room in front of the door, and a fire to heat a weapon.
        int wall = type.arena().radius + 1;
        for (int x = -3; x <= 3; x++) {
            for (int z = wall + 1; z <= wall + 4; z++) {
                level.setBlockAndUpdate(arena.at(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState());
                for (int y = 1; y <= ArenaPlan.DOOR_HEIGHT; y++) {
                    level.setBlockAndUpdate(arena.at(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        level.setBlockAndUpdate(arena.at(3, 1, wall + 2), Blocks.CAMPFIRE.defaultBlockState());
        keysFor(type).forEach(key -> player.getInventory().placeItemBackInInventory(key, Prediction.SERVER_ONLY));
        BlockPos lectern = arena.lectern();
        source.sendSuccess(() -> Component.translatable("commands.spellbeasts.boss", type.entity().getDescription(),
                lectern.getX(), lectern.getY(), lectern.getZ()), true);
        return 1;
    }

    private BossModule() {
    }
}
