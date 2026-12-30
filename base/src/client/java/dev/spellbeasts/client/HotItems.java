package dev.spellbeasts.client;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

/** What the two item mixins share: whether the item being drawn is red hot. */
public final class HotItems {
    public static final RenderStateDataKey<Boolean> HOT = RenderStateDataKey.create(() -> "spellbeasts:hot");

    private HotItems() {
    }
}
