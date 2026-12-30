package dev.spellbeasts.client.hammer;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.hammer.BlockTiers;
import dev.spellbeasts.hammer.TieredBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Two small hammers in the corner of a screen, one lit for each tier. The tooltip tells what the tiers do. */
final class TierMarker extends AbstractWidget {
    private static final Identifier HAMMER = Spellbeasts.id("textures/item/old_cinder_hammer.png");
    private static final int TEXTURE_SIZE = 16;
    private static final int SIZE = 8;
    private static final int LIT = 0xFFFFFFFF;
    private static final int DARK = 0xFF505050;

    private final TieredBlock kind;
    /** The tier that the tooltip was written for. It can change while the screen is open. */
    private int shownTier = -1;

    TierMarker(TieredBlock kind, int left, int top) {
        super(left + HammersClientModule.SCREEN_WIDTH - 7 - TieredBlock.MAX_TIER * SIZE, top + 4, TieredBlock.MAX_TIER * SIZE, SIZE, Component.empty());
        this.kind = kind;
        // Only for looking at: clicks and the tab key go past it.
        this.active = false;
    }

    /** Untouched blocks look like vanilla. Only the enchanting table shows itself, because it is weaker than in vanilla. */
    @Override
    public boolean isVisible() {
        return super.isVisible() && (kind.tier() > 0 || kind == TieredBlock.ENCHANTING_TABLE && BlockTiers.isKnown());
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        int tier = kind.tier();
        if (tier != shownTier) {
            shownTier = tier;
            setMessage(kind.title(tier));
            setTooltip(Tooltip.create(describe(tier)));
        }
        for (int i = 0; i < TieredBlock.MAX_TIER; i++) {
            graphics.blit(GuiPipeline.TEXTURED, HAMMER, getX() + i * SIZE, getY(), 0, 0, SIZE, SIZE,
                    TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, i < tier ? LIT : DARK);
        }
    }

    private Component describe(int tier) {
        List<Component> lines = new ArrayList<>();
        lines.add(getMessage());
        if (tier == 0) {
            lines.add(Component.translatable("spellbeasts.tier.enchanting_table.weak"));
        }
        for (int reached = 1; reached <= tier; reached++) {
            lines.add(kind.effect(reached));
        }
        return CommonComponents.joinLines(lines);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
