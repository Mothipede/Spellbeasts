package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * No text ever comes up by itself: nothing in the chat, nothing above the hotbar, no title and no pop-up in the corner. No item
 * and no advancement explains itself either. What happens is seen and heard, and the captions of sounds are for those who turn
 * them on. Only a command that somebody typed may answer.
 */
public final class NoMessageTests {
    private static final Pattern SHOWS_TEXT = Pattern.compile("sendSystemMessage|sendOverlayMessage|setOverlayMessage|displayClientMessage"
            + "|broadcastSystemMessage|SystemChatPacket|ActionBarTextPacket|TitleTextPacket|[tT]oast(?!s?\")|hud\\.setTitle|hud\\.setSubtitle");
    /** Only answers commands. */
    private static final Set<String> COMMANDS = Set.of("BookwildTour.java");

    @GameTest
    public void noCodeShowsAText(GameTestHelper helper) throws IOException {
        List<String> found = new ArrayList<>();
        for (Path folder : sources()) {
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java") && !COMMANDS.contains(path.getFileName().toString())).toList()) {
                    List<String> lines = Files.readAllLines(file);
                    for (int i = 0; i < lines.size(); i++) {
                        if (SHOWS_TEXT.matcher(lines.get(i)).find()) {
                            found.add(file.getFileName() + ":" + (i + 1));
                        }
                    }
                }
            }
        }
        helper.assertTrue(found.isEmpty(), "Neither mod may show a text by itself: " + found);
        helper.succeed();
    }

    @GameTest
    public void noRecipeOrAdvancementPopsUp(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        List<String> found = new ArrayList<>();
        server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.id().identifier().getNamespace().equals(Spellbeasts.MOD_ID) && recipe.value().showNotification())
                .forEach(recipe -> found.add("recipe " + recipe.id().identifier()));
        server.getAdvancements().getAllAdvancements().stream().filter(advancement -> advancement.id().getNamespace().equals(Spellbeasts.MOD_ID))
                .filter(advancement -> advancement.value().display()
                        .filter(display -> display.showToast() || display.announceToChat() || !display.description().getString().isEmpty()).isPresent())
                .forEach(advancement -> found.add("advancement " + advancement.id()));
        helper.assertTrue(found.isEmpty(), "These pop up or explain themselves: " + found);
        helper.succeed();
    }

    /** Below its name an item only has what the game itself writes there. Only the tablets for the altar say what they are for. */
    @GameTest
    public void noItemExplainsItself(GameTestHelper helper) {
        List<String> found = new ArrayList<>();
        BuiltInRegistries.ITEM.stream().filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Spellbeasts.MOD_ID))
                .filter(item -> !BuiltInRegistries.ITEM.getKey(item).getPath().startsWith("altar_piece_")).forEach(item ->
                new ItemStack(item).getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL).stream().skip(1)
                        .filter(line -> line.toString().contains(Spellbeasts.MOD_ID)).forEach(line -> found.add(item + ": " + line.getString())));
        helper.assertTrue(found.isEmpty(), "These explain themselves: " + found);
        helper.succeed();
    }

    /** The code of both mods, from wherever in the project the tests run. */
    private static List<Path> sources() {
        Path root = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        Path project = root;
        return Stream.of("base/src/main/java", "base/src/client/java", "extended/src/main/java", "extended/src/client/java").map(project::resolve).toList();
    }
}
