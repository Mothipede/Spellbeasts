package dev.spellbeasts.bestiary;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.binder.BinderCommands;
import dev.spellbeasts.test.Sheet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The bestiary, empty, with a few finds and with everything, opened with the real button, and a lore page in a camp. Written to
 * {@code build/pictures/bestiary.png} and {@code lore_page.png}.
 */
public final class BestiaryPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("bestiary")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> player(server.getPlayerList().getPlayers()).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BestiaryItem.ITEM)));
            context.waitTicks(10);
            // A screen has no less room than this, whatever the size of the window.
            context.getInput().resizeWindow(1280, 960);
            Sheet sheet = new Sheet(context, "bestiary", 1280, 960);
            open(context);
            chapters(context, sheet, "nothing found: ");
            // While the book is open.
            world.getServer().runOnServer(server -> Bestiary.note(player(server.getPlayerList().getPlayers()), Set.of(
                    Bestiary.met(RazorbackModule.TYPE), Bestiary.livesIn(RazorbackModule.TYPE, BeastGroup.PLAINS), Bestiary.gives(RazorbackModule.TYPE, Enchantments.SHARPNESS),
                    Bestiary.metRare(RazorbackModule.TYPE), Bestiary.met(RiptailModule.TYPE),
                    Bestiary.met(GravemareModule.TYPE), Bestiary.gives(GravemareModule.TYPE, Enchantments.SMITE), Bestiary.livesIn(GravemareModule.TYPE, BeastGroup.NETHER),
                    Bestiary.met(StormheronModule.TYPE), Bestiary.livesIn(StormheronModule.TYPE, BeastGroup.WATER), Bestiary.gives(StormheronModule.TYPE, Enchantments.FORTUNE),
                    Bestiary.met(OwlModule.TYPE), Bestiary.mapItem(BeastGroup.PLAINS), Bestiary.mapItem(BeastGroup.WATER), Bestiary.lorePage(1))));
            context.waitTicks(10);
            chapters(context, sheet, "");
            click(context, sheet, "entity.spellbeasts.stormheron");
            click(context, sheet, "spellbeasts.bestiary.chapter.beasts");
            click(context, sheet, "entity.spellbeasts.riptail");
            click(context, sheet, "entity.spellbeasts.razorback");
            ticked(context, "Show the rare one");
            sheet.shoot("the rare one");
            world.getServer().runOnServer(server -> Bestiary.note(player(server.getPlayerList().getPlayers()), everything()));
            context.waitTicks(10);
            chapters(context, sheet, "all found: ");
            for (BeastType<?> type : BeastTypes.all()) {
                if (type.hasLairs()) {
                    context.clickScreenButton("spellbeasts.bestiary.chapter." + (type.isBoss() ? "legends" : "beasts"));
                    click(context, sheet, type.entity().getDescriptionId());
                }
            }
            context.clickScreenButton("spellbeasts.bestiary.chapter.lore");
            for (int page = 1; page <= LorePageItem.PAGES; page++) {
                ticked(context, Language.getInstance().getOrDefault("spellbeasts.lore." + page + ".title"));
                sheet.shoot("lore page " + page);
            }
            context.setScreen(() -> null);
            sheet.save();
            desk(context, world);
            context.getInput().resizeWindow(854, 480);
        }
    }

    /** A camp with a page on its desk, and what one sees after taking it. */
    private static void desk(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server.getPlayerList().getPlayers());
            player.setAttached(Bestiary.TYPE, null);
            player.getInventory().clearContent();
            ServerLevel level = server.overworld();
            for (int i = 0; i < 20; i++) {
                BlockPos corner = new BlockPos(60 * (i % 2) - 60, -60, 50);
                BinderCommands.buildCamp(level, corner.offset(0, 0, i), Direction.SOUTH, i % 4, false);
                List<ItemFrame> pages = level.getEntitiesOfClass(ItemFrame.class, new AABB(corner).inflate(70));
                if (!pages.isEmpty()) {
                    Vec3 page = pages.getFirst().position();
                    player.teleportTo(page.x + 1.3, page.y - 1, page.z + 1.3);
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, page);
                    return;
                }
            }
            throw new AssertionError("None of the camps had a page");
        });
        // Until the messages about what was found before are gone.
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(260);
        Sheet sheet = new Sheet(context, "lore_page", 1920, 1080);
        sheet.shoot("on the desk");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
        sheet.shoot("taken");
        sheet.save();
    }

    private static Set<String> everything() {
        Set<String> all = new HashSet<>();
        for (BeastType<?> type : BeastTypes.all()) {
            if (type.hasLairs()) {
                all.add(Bestiary.met(type));
                all.add(Bestiary.metRare(type));
                Bestiary.landsOf(type).forEach(land -> all.add(Bestiary.livesIn(type, land)));
                Stream.concat(type.gives().stream(), type.givesInNether().stream()).forEach(gift -> all.add(Bestiary.gives(type, gift)));
            }
        }
        for (BeastGroup land : BeastGroup.values()) {
            all.add(Bestiary.mapItem(land));
        }
        for (int page = 1; page <= LorePageItem.PAGES; page++) {
            all.add(Bestiary.lorePage(page));
        }
        return all;
    }

    private static void chapters(ClientGameTestContext context, Sheet sheet, String when) {
        for (String chapter : List.of("beasts", "legends", "enchantments", "places", "lore", "guide")) {
            context.clickScreenButton("spellbeasts.bestiary.chapter." + chapter);
            context.waitTicks(3);
            sheet.shoot(when + chapter);
        }
        context.clickScreenButton("spellbeasts.bestiary.chapter.legends");
    }

    private static void click(ClientGameTestContext context, Sheet sheet, String button) {
        context.clickScreenButton(button);
        context.waitTicks(3);
        sheet.shoot(button.substring(button.lastIndexOf('.') + 1));
    }

    private static ServerPlayer player(List<ServerPlayer> players) {
        return players.getFirst();
    }

    private static void open(ClientGameTestContext context) {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
        if (!context.computeOnClient(client -> client.gui.screen() != null)) {
            throw new AssertionError("The book didn't open");
        }
    }

    /** Presses a line that has a ticked box in front of it. */
    private static void ticked(ClientGameTestContext context, String line) {
        context.runOnClient(client -> client.gui.screen().children().stream().filter(child -> child instanceof AbstractButton button
                && button.getMessage().getString().equals("☑ " + line)).map(AbstractButton.class::cast).findFirst().orElseThrow()
                .onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false)));
        context.waitTicks(3);
    }
}
