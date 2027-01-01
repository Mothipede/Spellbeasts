package dev.spellbeasts;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.runesilver.LastLevel;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What Extended adds to {@code /spellbeasts}: a hunt, a kit and what The Founder gives. */
final class ExtendedCommand {
    private static final SimpleCommandExceptionType NOTHING_FITS = SpellbeastsCommand.error("nothing_fits");
    private static final SimpleCommandExceptionType HAS_LAST_LEVEL = SpellbeastsCommand.error("last_level.had");

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                Commands.literal(Spellbeasts.MOD_ID)
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("tracks").executes(context -> startHunt(context.getSource())))
                        .then(Commands.literal("last_level")
                                .executes(context -> lastLevel(context.getSource()))
                                .then(Commands.literal("take").executes(context -> takeLastLevel(context.getSource()))))
                        // Comes after the base mod's and takes its place.
                        .then(Commands.literal("kit").executes(context -> kit(context.getSource().getPlayerOrException())))));
    }

    /** What happens by itself at night, but now. */
    private static int startHunt(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        SpellbeastsCommand.refuseInPeaceful(player);
        BeastEntity beast = Hunts.start(player);
        if (beast == null) {
            throw NOTHING_FITS.create();
        }
        source.sendSuccess(() -> Component.translatable("commands.spellbeasts.tracks", beast.getDisplayName(),
                Math.round(beast.distanceTo(player))), false);
        return 1;
    }

    /** What the first win over the boss of the bosses will give. */
    private static int lastLevel(CommandSourceStack source) throws CommandSyntaxException {
        if (!LastLevel.give(source.getPlayerOrException())) {
            throw HAS_LAST_LEVEL.create();
        }
        return 1;
    }

    /** As if the player had never won, to try it again. The levels on the gear stay. */
    private static int takeLastLevel(CommandSourceStack source) throws CommandSyntaxException {
        LastLevel.take(source.getPlayerOrException());
        source.sendSuccess(() -> Component.translatable("commands.spellbeasts.last_level.taken"), false);
        return 1;
    }

    /** Everything needed to try a hunt: armour, weapons, food and arrows. */
    private static int kit(ServerPlayer player) {
        wear(player, EquipmentSlot.HEAD, Items.DIAMOND_HELMET);
        wear(player, EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE);
        wear(player, EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS);
        wear(player, EquipmentSlot.FEET, Items.DIAMOND_BOOTS);
        for (ItemStack stack : List.of(new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.NETHERITE_AXE),
                new ItemStack(Items.NETHERITE_PICKAXE), new ItemStack(Items.BOW), new ItemStack(Items.SHIELD),
                new ItemStack(Items.FISHING_ROD),
                new ItemStack(Items.GOLDEN_CARROT, 32), new ItemStack(Items.ARROW, 64))) {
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

    private ExtendedCommand() {
    }
}
