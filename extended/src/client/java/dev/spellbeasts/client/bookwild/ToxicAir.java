package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.CaveSpores;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** What a player sees of the toxic air in the caves: a meter like the one for air under water, and a view that turns green. */
final class ToxicAir {
    private static final Identifier METER = Spellbeasts.id("toxic_air"), TINT = Spellbeasts.id("toxic_tint");
    private static final Identifier FULL = Spellbeasts.id("hud/toxic"), HALF = Spellbeasts.id("hud/toxic_half"), EMPTY = Spellbeasts.id("hud/toxic_empty");
    private static final Identifier EDGE = Spellbeasts.id("textures/gui/toxic_edge.png");
    private static final int SYMBOLS = 10, SIZE = 9, SPACING = 8, ROW = 10;
    /** The server tells a new number each second. The tint goes there in small steps. */
    private static final float STEP = 0.01F;

    private static float tint, lastTint;

    private ToxicAir() {
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ToxicAir::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, TINT, ToxicAir::drawTint);
        HudElementRegistry.attachElementAfter(VanillaHudElements.AIR_BAR, METER, ToxicAir::drawMeter);
        // Over the food, and over the bubbles of someone who is in the oil too.
        HudStatusBarHeightRegistry.addRight(METER, player -> isShown(player) ? ROW : 0);
    }

    private static boolean isShown(Player player) {
        return !player.isCreative() && !player.isSpectator() && CaveSpores.breathed(player) > 0;
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        lastTint = tint;
        tint = player == null || !isShown(player) && tint < STEP ? 0 : Mth.approach(tint, isShown(player) ? CaveSpores.toxicity(player) : 0, STEP);
    }

    private static void drawTint(GuiGraphicsExtractor graphics) {
        float strength = Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), lastTint, tint);
        if (strength > 0.01F) {
            int width = graphics.guiWidth(), height = graphics.guiHeight();
            graphics.fill(0, 0, width, height, ARGB.color((int) (36 * strength), 0x6F, 0x8F, 0x2A));
            graphics.blit(GuiPipeline.TEXTURED, EDGE, 0, 0, 0, 0, width, height, width, height, ARGB.white(strength));
        }
    }

    private static void drawMeter(GuiGraphicsExtractor graphics) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !isShown(player)) {
            return;
        }
        int halves = Mth.ceil((1 - CaveSpores.toxicity(player)) * SYMBOLS * 2);
        int right = graphics.guiWidth() / 2 + 91 - SIZE, y = graphics.guiHeight() - HudStatusBarHeightRegistry.getHeight(METER);
        for (int i = 0; i < SYMBOLS; i++) {
            graphics.blitSprite(GuiPipeline.TEXTURED, halves > 2 * i + 1 ? FULL : halves > 2 * i ? HALF : EMPTY, right - i * SPACING, y, SIZE, SIZE);
        }
    }
}
