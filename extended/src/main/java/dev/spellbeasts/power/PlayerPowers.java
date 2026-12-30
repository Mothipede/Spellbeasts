package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** What the powers remember about one player: pauses, counts and attribute changes. Not saved. */
public final class PlayerPowers {
    private static final AttachmentType<PlayerPowers> TYPE =
            AttachmentRegistry.createDefaulted(Spellbeasts.id("powers"), PlayerPowers::new);

    private final Map<String, Long> readyAt = new HashMap<>();
    private final Map<String, Integer> uses = new HashMap<>();
    private Map<Key, AttributeModifier> active = new HashMap<>();
    private Map<Key, AttributeModifier> asked = new HashMap<>();

    public static PlayerPowers of(ServerPlayer player) {
        return player.getAttachedOrCreate(TYPE);
    }

    /** Loads this class, which registers the attachment. */
    static void register() {
    }

    /** Starts a pause for this power. @return false, and nothing changes, while the last one still runs */
    public boolean tryUse(String power, long now, int pauseTicks) {
        if (readyAt.getOrDefault(power, 0L) > now) {
            return false;
        }
        pause(power, now, pauseTicks);
        return true;
    }

    void pause(String power, long now, int ticks) {
        readyAt.put(power, now + ticks);
    }

    int count(String power, int n) {
        return uses.merge(power, 1, (before, one) -> before % n + one);
    }

    void ask(Holder<Attribute> attribute, AttributeModifier modifier) {
        asked.merge(new Key(attribute, modifier.id()), modifier, (a, b) -> a.amount() >= b.amount() ? a : b);
    }

    /** Puts everything into effect that was asked for since the last call, and takes back the rest. */
    void applyAsked(ServerPlayer player) {
        active.forEach((key, modifier) -> {
            AttributeInstance attribute = player.getAttribute(key.attribute);
            if (attribute != null && !modifier.equals(asked.get(key))) {
                attribute.removeModifier(key.id);
            }
        });
        asked.forEach((key, modifier) -> {
            AttributeInstance attribute = player.getAttribute(key.attribute);
            // Asks the attribute itself, because a player who comes back from the End is a new one without the changes.
            if (attribute != null && !modifier.equals(attribute.getModifier(key.id))) {
                attribute.addOrUpdateTransientModifier(modifier);
            }
        });
        active = asked;
        asked = new HashMap<>();
    }

    private record Key(Holder<Attribute> attribute, Identifier id) {
    }
}
