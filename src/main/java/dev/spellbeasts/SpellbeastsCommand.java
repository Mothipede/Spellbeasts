package dev.spellbeasts;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.rune.Runes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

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
                        .then(forEachBeast("compare", SpellbeastsCommand::compare))
                        .then(forEachBeast("give", SpellbeastsCommand::give))
                        .then(Commands.literal("heat").executes(context -> heat(context.getSource())))
                        .then(Commands.literal("tracks").executes(context -> startHunt(context.getSource())))
                        .then(Commands.literal("kit").executes(context -> kit(context.getSource().getPlayerOrException())))));
    }

    /** {@code <name> <beast> [level]}. One word for each beast, so that the game completes them by itself. */
    private static LiteralArgumentBuilder<CommandSourceStack> forEachBeast(String name, Action action) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(name);
        for (BeastType<?> type : BeastTypes.inPlay()) {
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

    /** Both skins side by side, ordinary in front and rare behind, standing still and without a fight. */
    private static int compare(ServerPlayer player, BeastType<?> type, int level) throws CommandSyntaxException {
        refuseInPeaceful(player);
        Vec3 ahead = player.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 right = ahead.cross(new Vec3(0, 1, 0));
        for (int i = 0; i < 4; i++) {
            Vec3 at = player.position().add(ahead.scale(i < 2 ? 5 : 9)).add(right.scale(i % 2 == 0 ? -2 : 2));
            BeastEntity beast = type.entity().create(player.level(), EntitySpawnReason.COMMAND);
            if (beast == null) {
                return 0;
            }
            float back = player.getYRot() + 180;
            beast.snapTo(at.x, player.getY(), at.z, back, 0);
            beast.setYBodyRot(back);
            beast.setYHeadRot(back);
            beast.setBeastLevel(level);
            beast.setRare(i >= 2);
            beast.setNoAi(true);
            beast.setPersistenceRequired();
            beast.setSecondSkin(i % 2 == 1);
            beast.setCustomName(Component.literal(i % 2 == 0 ? "A" : "B"));
            beast.setCustomNameVisible(true);
            player.level().addFreshEntity(beast);
        }
        return 1;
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
        if (!SpellbeastsConfig.isExtended()) {
            return baseKit(player);
        }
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

    /** Diamond gear with runes, and what it takes to make a map to each kind of land. */
    private static int baseKit(ServerPlayer player) {
        for (Item item : List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)) {
            ItemStack armour = runed(item);
            EquipmentSlot slot = armour.get(DataComponents.EQUIPPABLE).slot();
            if (player.getItemBySlot(slot).isEmpty()) {
                player.setItemSlot(slot, armour);
            }
        }
        List<ItemStack> stacks = new ArrayList<>(List.of(runed(Items.DIAMOND_SWORD), runed(Items.BOW), new ItemStack(Items.SHIELD),
                new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.GOLDEN_CARROT, 32), new ItemStack(Items.ARROW, 64),
                new ItemStack(RuneItems.RUNE, 8), new ItemStack(Items.BOOK, 4), new ItemStack(Items.ENCHANTING_TABLE), new ItemStack(Items.ANVIL),
                new ItemStack(Items.MAP, 16), new ItemStack(Items.LAPIS_LAZULI, 64), new ItemStack(Items.EXPERIENCE_BOTTLE, 64)));
        for (BeastGroup group : BeastGroup.values()) {
            stacks.add(new ItemStack(group.mapItem(), 2));
        }
        stacks.forEach(stack -> player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY));
        return 1;
    }

    private static ItemStack runed(Item item) {
        ItemStack stack = new ItemStack(item);
        Runes.apply(stack);
        return stack;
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
