package dev.spellbeasts.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.spellbeasts.Spellbeasts;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.GsonHelper;

/**
 * Our sounds are made of the game's own, by their names. The game says nothing about a wrong name: that part just stays silent. So
 * this asks for each of them. {@code gradlew runClientGameTest -Pbeast=sounds} runs only this.
 */
public final class SoundFilesTest implements FabricClientGameTest {
    /** The game multiplies the pitches and then goes no lower and no higher than this. */
    private static final float LOWEST = 0.45F;
    private static final float HIGHEST = 2;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (only.isEmpty() || only.equals("sounds")) {
            context.runOnClient(SoundFilesTest::checkAll);
        }
    }

    private static void checkAll(Minecraft client) {
        List<String> wrong = new ArrayList<>();
        int parts = 0;
        for (Resource resource : client.getResourceManager().getResourceStack(Spellbeasts.id("sounds.json"))) {
            try (Reader reader = resource.openAsReader()) {
                for (Map.Entry<String, JsonElement> event : GsonHelper.parse(reader).entrySet()) {
                    JsonObject json = event.getValue().getAsJsonObject();
                    for (String list : List.of("sounds", "layers")) {
                        for (JsonElement part : json.has(list) ? json.getAsJsonArray(list) : List.<JsonElement>of()) {
                            parts++;
                            if (part.isJsonObject()) {
                                String problem = problem(client, part.getAsJsonObject(), list.equals("layers"));
                                if (!problem.isEmpty()) {
                                    wrong.add(event.getKey() + ": " + problem);
                                }
                            }
                        }
                    }
                }
            } catch (IOException e) {
                wrong.add(resource.sourcePackId() + ": " + e);
            }
        }
        if (parts < 1000 || !wrong.isEmpty()) {
            throw new AssertionError(parts + " parts of sounds, wrong: " + wrong);
        }
        Spellbeasts.LOGGER.info("The game knows all {} parts of the sounds", parts);
    }

    private static String problem(Minecraft client, JsonObject part, boolean isLayer) {
        String name = GsonHelper.getAsString(part, "name");
        float pitch = GsonHelper.getAsFloat(part, "pitch", 1);
        if (pitch < LOWEST || pitch > HIGHEST) {
            return name + " at pitch " + pitch;
        }
        if (isLayer ? name.equals("ground") : !GsonHelper.getAsString(part, "type", "file").equals("event")) {
            return "";
        }
        return client.getSoundManager().getSoundEvent(Identifier.parse(name)) == null ? "the game has no " + name : "";
    }
}
