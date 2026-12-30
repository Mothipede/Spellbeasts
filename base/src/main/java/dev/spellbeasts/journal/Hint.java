package dev.spellbeasts.journal;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;

/**
 * A line above the hotbar that tells a new player what nobody would guess. Each player sees it once or a few times ever, and
 * the config can turn them all off. The names are saved with the player; the texts are {@code spellbeasts.hint.<name>}.
 */
public enum Hint implements StringRepresentable {
    /** What the journal is, at the first quiet moment after the player got it. */
    JOURNAL("journal", 1),
    /** At a blow with a cold weapon: it won't catch the beast. */
    COLD("cold", 1),
    /** At the sight of a fire, with a weapon in hand: how to heat it. Three times, because it is easily missed. */
    HEAT("heat", 3),
    /** At a cold kill: what would have saved the beast's power. */
    LOST("lost", 1);

    /** How often each hint has been shown. */
    private static final AttachmentType<Map<Hint, Integer>> SHOWN = AttachmentRegistry.create(Spellbeasts.id("hints_shown"),
            builder -> builder.persistent(Codec.unboundedMap(StringRepresentable.fromEnum(Hint::values), Codec.INT)).copyOnDeath());

    private final String name;
    private final int times;

    Hint(String name, int times) {
        this.name = name;
        this.times = times;
    }

    /** Loads this class, which registers the attachment. */
    static void register() {
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** Whether the player may still see it. */
    boolean isDue(ServerPlayer player) {
        return SpellbeastsConfig.isExtended() && SpellbeastsConfig.get().hints && player.getAttachedOrElse(SHOWN, Map.of()).getOrDefault(this, 0) < times;
    }

    void show(ServerPlayer player) {
        if (isDue(player)) {
            count(player, 1);
            player.sendOverlayMessage(Component.translatable("spellbeasts.hint." + name,
                    Component.keybind("key.sneak"), Component.keybind("key.use")));
        }
    }

    /** The player knows this by now and never needs to see it again. */
    void drop(ServerPlayer player) {
        if (isDue(player)) {
            count(player, times);
        }
    }

    private void count(ServerPlayer player, int more) {
        Map<Hint, Integer> shown = new EnumMap<>(Hint.class);
        shown.putAll(player.getAttachedOrElse(SHOWN, Map.of()));
        shown.merge(this, more, Integer::sum);
        player.setAttached(SHOWN, shown);
    }
}
