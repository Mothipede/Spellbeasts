package dev.spellbeasts.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.spellbeasts.Spellbeasts;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Everything the mod registers has a name and a picture. The game itself only shows a raw key or a purple square. */
public final class AssetTests {
    @GameTest
    public void everythingHasANameAndAPicture(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        JsonObject lang = json("lang/en_us.json").orElseThrow().getAsJsonObject();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (isOurs(BuiltInRegistries.ITEM.getKey(item))) {
                checkName(stack.getItemName(), lang, missing);
                checkModels("items/" + stack.get(DataComponents.ITEM_MODEL).getPath() + ".json", missing);
            }
        }
        BuiltInRegistries.BLOCK.keySet().stream().filter(AssetTests::isOurs)
                .forEach(id -> checkModels("blockstates/" + id.getPath() + ".json", missing));
        BuiltInRegistries.ENTITY_TYPE.stream().filter(type -> isOurs(BuiltInRegistries.ENTITY_TYPE.getKey(type)))
                .forEach(type -> checkName(type.getDescription(), lang, missing));
        helper.assertTrue(missing.isEmpty(), "Missing: " + missing.stream().distinct().toList());
        helper.succeed();
    }

    /** Every sound the mod registers is described, every file it names is there, and no file lies there unused. */
    @GameTest
    public void everySoundHasItsFiles(GameTestHelper helper) throws IOException {
        JsonObject sounds = json("sounds.json").orElseThrow().getAsJsonObject();
        List<String> wrong = new ArrayList<>();
        BuiltInRegistries.SOUND_EVENT.keySet().stream().filter(id -> isOurs(id) && !sounds.has(id.getPath())).forEach(id -> wrong.add(id.getPath()));
        Set<String> named = new HashSet<>();
        for (Map.Entry<String, JsonElement> event : sounds.entrySet()) {
            JsonArray list = event.getValue().getAsJsonObject().getAsJsonArray("sounds");
            if (list.isEmpty()) {
                wrong.add(event.getKey());
            }
            for (JsonElement sound : list) {
                String name = sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString() : sound.getAsString();
                if (name.startsWith(Spellbeasts.MOD_ID + ":")) {
                    named.add(name.substring(Spellbeasts.MOD_ID.length() + 1) + ".ogg");
                }
            }
        }
        Path folder = find("sounds").orElseThrow();
        try (Stream<Path> files = Files.walk(folder)) {
            Set<String> there = files.filter(Files::isRegularFile).map(file -> folder.relativize(file).toString().replace('\\', '/')).collect(Collectors.toSet());
            named.stream().filter(name -> !there.contains(name)).forEach(name -> wrong.add("no file " + name));
            there.stream().filter(name -> !named.contains(name)).forEach(name -> wrong.add("unused " + name));
        }
        helper.assertTrue(wrong.isEmpty(), "Wrong: " + wrong);
        helper.succeed();
    }

    private static boolean isOurs(Identifier id) {
        // The two beasts that exist only for the tests are registered under the mod's name as well.
        return id.getNamespace().equals(Spellbeasts.MOD_ID) && !id.getPath().startsWith("test_");
    }

    /** Also looks at the names inside it, such as the beast's in that of its spawn egg. */
    private static void checkName(Component name, JsonObject lang, List<String> missing) {
        if (name.getContents() instanceof TranslatableContents text) {
            if (!lang.has(text.getKey())) {
                missing.add(text.getKey());
            }
            for (Object part : text.getArgs()) {
                if (part instanceof Component inner) {
                    checkName(inner, lang, missing);
                }
            }
        }
    }

    /** Looks at this file and at every model and texture of ours that it leads to. */
    private static void checkModels(String file, List<String> missing) {
        json(file).ifPresentOrElse(json -> follow(json, missing), () -> missing.add(file));
    }

    private static void follow(JsonElement json, List<String> missing) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(part -> follow(part, missing));
        } else if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                boolean leadsOn = entry.getValue().isJsonPrimitive() && entry.getValue().getAsString().startsWith(Spellbeasts.MOD_ID + ":");
                String path = leadsOn ? entry.getValue().getAsString().substring(Spellbeasts.MOD_ID.length() + 1) : "";
                if (leadsOn && (entry.getKey().equals("model") || entry.getKey().equals("parent"))) {
                    checkModels("models/" + path + ".json", missing);
                } else if (entry.getKey().equals("textures")) {
                    entry.getValue().getAsJsonObject().asMap().values().forEach(texture -> checkTexture(texture, missing));
                } else {
                    follow(entry.getValue(), missing);
                }
            }
        }
    }

    private static void checkTexture(JsonElement texture, List<String> missing) {
        String name = texture.isJsonPrimitive() ? texture.getAsString() : "";
        String file = "textures/" + name.substring(name.indexOf(':') + 1) + ".png";
        if (name.startsWith(Spellbeasts.MOD_ID + ":") && find(file).isEmpty()) {
            missing.add(file);
        }
    }

    private static Optional<JsonElement> json(String file) {
        return find(file).map(path -> {
            try {
                return JsonParser.parseString(Files.readString(path));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** @param file inside the mod's assets */
    private static Optional<Path> find(String file) {
        return FabricLoader.getInstance().getModContainer(Spellbeasts.MOD_ID).orElseThrow().findPath("assets/" + Spellbeasts.MOD_ID + "/" + file);
    }
}
