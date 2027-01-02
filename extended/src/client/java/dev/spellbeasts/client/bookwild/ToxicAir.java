package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.CaveSpores;
import java.util.List;
import java.util.stream.IntStream;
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

/** What a player sees of the toxic air in the caves: a meter like the one for air under water, and a view that goes green and black from the edges. */
final class ToxicAir {
    private static final Identifier METER = Spellbeasts.id("toxic_air"), TINT = Spellbeasts.id("toxic_tint");
    private static final Identifier FULL = Spellbeasts.id("hud/toxic"), HALF = Spellbeasts.id("hud/toxic_half"), EMPTY = Spellbeasts.id("hud/toxic_empty");
    private static final int SYMBOLS = 10, SIZE = 9, SPACING = 8, ROW = 10;
    /** Mould that grows in from the edges, one picture for each second, so that it creeps. */
    private static final List<Identifier> EDGES = IntStream.rangeClosed(1, CaveSpores.HARMLESS).mapToObj(step -> Spellbeasts.id("textures/gui/toxic_edge/" + step + ".png")).toList();
    /** How dark the whole view is with an empty meter, out of 255. */
    private static final int DARKEST = 90;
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
        int step = Mth.ceil(strength * EDGES.size());
        if (step > 0) {
            int width = graphics.guiWidth(), height = graphics.guiHeight();
            // Hardly anything at first, and like fainting at the end.
            graphics.fill(0, 0, width, height, ARGB.color((int) (DARKEST * strength * strength), 0, 0, 0));
            graphics.blit(GuiPipeline.TEXTURED, EDGES.get(Math.min(step, EDGES.size()) - 1), 0, 0, 0, 0, width, height, width, height);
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
