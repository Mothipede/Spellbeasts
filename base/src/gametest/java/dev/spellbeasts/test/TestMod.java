package dev.spellbeasts.test;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.places.TestLair;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Keeps the time and the weather of the test world still, sets it to Hard, which all numbers are for, and remembers what the
 * tests ask about later.
 */
public final class TestMod implements ModInitializer {
    /** The fighters against whom the trick has worked. */
    static final Set<Fighter> TRICKED = Collections.newSetFromMap(new WeakHashMap<>());

    /** "-Pdifficulty=easy" measures the fights on that one. */
    private static final String DIFFICULTY = System.getProperty("spellbeasts.difficulty", "hard");

    @Override
    public void onInitialize() {
        TestLair.register();
        Fighter.TRICK_WORKED.register(TRICKED::add);
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER) {
            // The test world is kept between runs. Without this, noon, when beasts leave, or rain could come in the middle of any.
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                for (String command : List.of("difficulty " + DIFFICULTY, "gamerule advance_time false", "time set day", "gamerule advance_weather false", "weather clear")) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
                }
            });
        }
    }
}
