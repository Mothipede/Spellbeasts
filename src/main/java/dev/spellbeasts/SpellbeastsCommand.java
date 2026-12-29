package dev.spellbeasts;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@code /spellbeasts}, for trying things out. A module adds a part of its own by registering the same word with the same
 * {@code requires} and only its own branch below it: the game joins the two.
 */
final class SpellbeastsCommand {
    private static final int DEFAULT_LEVEL = 3;
    private static final SimpleCommandExceptionType CANT_HEAT = error("cant_heat");
    private static final SimpleCommandExceptionType NOTHING_FITS = error("nothing_fits");
    private static final SimpleCommandExceptionType PEACEFUL = error("peaceful");

    /** Something to do with a beast of a level. */
    private interface Action {
        int run(ServerPlayer player, BeastType<?> type, int level) throws CommandSyntaxException;
    }

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                Commands.literal(Spellbeasts.MOD_ID)
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(forEachBeast("summon", SpellbeastsCommand::summon))
                        .then(forEachBeast("rare", SpellbeastsCommand::summonRare))
                        .then(forEachBeast("give", SpellbeastsCommand::give))
                        .then(Commands.literal("heat").executes(context -> heat(context.getSource())))
                        .then(Commands.literal("tracks").executes(context -> startHunt(context.getSource())))
                        .then(Commands.literal("kit").executes(context -> kit(context.getSource().getPlayerOrException())))));
    }

    /** {@code <name> <beast> [level]}. One word for each beast, so that the game completes them by itself. */
    private static LiteralArgumentBuilder<CommandSourceStack> forEachBeast(String name, Action action) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(name);
        for (BeastType<?> type : BeastTypes.all()) {
            command.then(Commands.literal(type.id().getPath())
                    .executes(context -> action.run(context.getSource().getPlayerOrException(), type, DEFAULT_LEVEL))
                    .then(Commands.argument("level", IntegerArgument.integer(BoundBeast.MIN_LEVEL, BoundBeast.MAX_LEVEL))
                            .executes(context -> action.run(context.getSource().getPlayerOrException(), type,
                                    IntegerArgument.getInteger(context, "level")))));
        }
        return command;
    }

    /** Six blocks ahead, so that it isn't on top of the player. */
    private static int summon(ServerPlayer player, BeastType<?> type, int level) throws CommandSyntaxException {
        return summon(player, type, level, false);
    }

    private static int summonRare(ServerPlayer player, BeastType<?> type, int level) throws CommandSyntaxException {
        return summon(player, type, level, true);
    }

    private static int summon(ServerPlayer player, BeastType<?> type, int level, boolean rare) throws CommandSyntaxException {
        refuseInPeaceful(player);
        BlockPos pos = BlockPos.containing(player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(6)));
        BeastEntity beast = type.entity().spawn(player.level(), pos, EntitySpawnReason.COMMAND);
        if (beast == null) {
            return 0;
        }
        beast.setBeastLevel(level);
        beast.setRare(rare);
        return 1;
    }

    /** The beast would be gone a tick later, without a word. */
    private static void refuseInPeaceful(ServerPlayer player) throws CommandSyntaxException {
        if (player.level().getDifficulty() == Difficulty.PEACEFUL) {
            throw PEACEFUL.create();
        }
    }

    /** Into the item in the hand, or as a book if that can't hold beasts. */
    private static int give(ServerPlayer player, BeastType<?> type, int level) {
        BoundBeast beast = new BoundBeast(type, level);
        ItemStack held = player.getMainHandItem();
        if (BeastItems.canHold(held)) {
            BeastItems.put(held, beast);
        } else {
            player.getInventory().placeItemBackInInventory(BeastBook.of(beast), Prediction.SERVER_ONLY);
        }
        return 1;
    }

    private static int heat(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!BeastItems.heat(player.getMainHandItem(), player.level())) {
            throw CANT_HEAT.create();
        }
        return 1;
    }

    /** What happens by itself at night, but now. */
    private static int startHunt(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        refuseInPeaceful(player);
        BeastEntity beast = Hunts.start(player);
        if (beast == null) {
            throw NOTHING_FITS.create();
        }
        source.sendSuccess(() -> Component.translatable("commands.spellbeasts.tracks", beast.getDisplayName(),
                Math.round(beast.distanceTo(player))), false);
        return 1;
    }

    /** Everything needed to try a hunt: armour, one item of each family, a fire to heat them and water to cool them. */
    private static int kit(ServerPlayer player) {
        wear(player, EquipmentSlot.HEAD, Items.DIAMOND_HELMET);
        wear(player, EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE);
        wear(player, EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS);
        wear(player, EquipmentSlot.FEET, Items.DIAMOND_BOOTS);
        for (ItemStack stack : List.of(new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.NETHERITE_AXE),
                new ItemStack(Items.NETHERITE_PICKAXE), new ItemStack(Items.BOW), new ItemStack(Items.SHIELD),
                new ItemStack(Items.FISHING_ROD), new ItemStack(Items.CAMPFIRE, 4), new ItemStack(Items.WATER_BUCKET),
                new ItemStack(ModItems.CHAINED_BOOK, 8), new ItemStack(Items.GOLDEN_CARROT, 32), new ItemStack(Items.ARROW, 64))) {
            player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        }
        return 1;
    }

    /** Never replaces what the player is wearing. */
    private static void wear(ServerPlayer player, EquipmentSlot slot, Item item) {
        if (player.getItemBySlot(slot).isEmpty()) {
            player.setItemSlot(slot, new ItemStack(item));
        } else {
            player.getInventory().placeItemBackInInventory(new ItemStack(item), Prediction.SERVER_ONLY);
        }
    }

    private static SimpleCommandExceptionType error(String name) {
        return new SimpleCommandExceptionType(Component.translatable("commands.spellbeasts." + name));
    }

    private SpellbeastsCommand() {
    }
}
