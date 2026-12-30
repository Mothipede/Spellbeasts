package dev.spellbeasts.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.spellbeasts.Spellbeasts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** {@code config/spellbeasts.json}, read once at start. Missing or broken values fall back to safe defaults. */
public final class SpellbeastsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final boolean FORCED = Boolean.getBoolean("spellbeasts.extended");
    private static SpellbeastsConfig instance = new SpellbeastsConfig();

    /** How long a heated item stays red hot, in seconds. */
    public int heatSeconds = 300;
    /** Whether the strongest beast in a dead player's gear breaks out. Never happens while keepInventory is on. */
    public boolean breakoutOnDeath = true;
    /** Multiplies the chance that a hunt starts. 0 turns natural spawns off. */
    public double spawnRate = 1.0;
    /** Blocks from the world spawn for each extra beast level (at most three levels). */
    public int blocksPerLevel = 1200;
    /** Highest level at which wild beasts appear, in every dimension (1 to 7). The night hunters have at least 3. */
    public int maxWildLevel = 5;
    /** Whether new players see a few lines above the hotbar that explain the basics, each once or a few times ever. */
    public boolean hints = true;
    /**
     * Whether enchanting tables offer nothing above level II until a hammer improves them. Books, loot and villagers are
     * never touched. Turn it off to keep vanilla enchanting, for example in an old world.
     */
    public boolean weakEnchantingTables = true;
    /** Whether the Clinger, the Gone Cat and the Glutton Hound come on rare nights. */
    public boolean nightHunters = true;

    /**
     * Turns on what is saved for the add-on: hunts at night and the night hunters, powers, heat, essence, beast books, the journal,
     * hammers, the big bosses and the Bookwild. The base mod has none of it. Best chosen before a world is made.
     */
    public boolean extended = false;

    // The base mod. Each of these turns one change off, for packs that want something else there.
    /** Whether a win over a beast raises an enchantment on items with a rune, and anvils put runes on items. */
    public boolean runes = true;
    /** Levels that putting a rune on an item costs. It never rises. */
    public int runeCost = 5;
    /** Whether enchanting tables make maps to lairs instead of enchanting. */
    public boolean beastMaps = true;
    /** Whether librarians sell rune fragments and no enchanted books. */
    public boolean librarianRunes = true;
    /** Of how many lairs one holds a rare beast. 0 for none. */
    public int rareLairOneIn = 20;
    /** Whether the walls of a lair can't be mined while its beast lives. */
    public boolean lairWallsHold = true;
    /** Whether a player who is killed by a beast or a Binder is cursed and their runes lose a use. */
    public boolean deathCurse = true;
    /** Whether the Keymaster and his hold can be found. */
    public boolean keymaster = true;
    /** The first win over each kind of beast, and over each rare one, leaves a small one for the shelf. */
    public boolean trophies = true;
    /** Whether the Ender Dragon and the Wither are stronger, fight in new ways and raise enchantments. */
    public boolean strongerDragon = true;
    public boolean strongerWither = true;

    public static SpellbeastsConfig get() {
        return instance;
    }

    /** Whether the parts for the add-on are on. The tests turn them on without a file. */
    public static boolean isExtended() {
        return FORCED || instance.extended;
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(Spellbeasts.MOD_ID + ".json");
        SpellbeastsConfig config = null;
        if (Files.exists(file)) {
            try {
                config = GSON.fromJson(Files.readString(file), SpellbeastsConfig.class);
            } catch (IOException | JsonParseException e) {
                // The broken file is left alone, so that the owner can repair it.
                Spellbeasts.LOGGER.error("Could not read {}, using the default settings", file, e);
                return;
            }
        }
        instance = config == null ? new SpellbeastsConfig() : config;
        instance.clamp();
        try {
            // Written back so that new settings show up in old files.
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(instance));
        } catch (IOException e) {
            Spellbeasts.LOGGER.warn("Could not write {}", file, e);
        }
    }

    private void clamp() {
        heatSeconds = Math.clamp(heatSeconds, 5, 86400);
        spawnRate = Double.isFinite(spawnRate) ? Math.clamp(spawnRate, 0.0, 20.0) : 1.0;
        blocksPerLevel = Math.max(blocksPerLevel, 1);
        maxWildLevel = Math.clamp(maxWildLevel, 1, 7);
        runeCost = Math.clamp(runeCost, 1, 39);
        rareLairOneIn = Math.max(rareLairOneIn, 0);
    }
}
