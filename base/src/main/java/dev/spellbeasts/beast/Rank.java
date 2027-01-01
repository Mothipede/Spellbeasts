package dev.spellbeasts.beast;

import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent.BossBarColor;

/** How rare something is that one fights. Each rank has a colour of its own, which the bar over the fight and the name on it show. */
public enum Rank {
    ORDINARY(BossBarColor.GREEN, 0x55FF55),
    RARE(BossBarColor.BLUE, 0x55CCFF),
    BOSS(BossBarColor.PURPLE, 0xB36BFF),
    SUPER_RARE(BossBarColor.YELLOW, 0xFFD23F),
    SHAPESHIFTER(BossBarColor.WHITE, 0xFFFFFF),
    KEYMASTER(BossBarColor.RED, 0xFF5555);

    private final BossBarColor bar;
    private final int text;

    Rank(BossBarColor bar, int text) {
        this.bar = bar;
        this.text = text;
    }

    public BossBarColor bar() {
        return bar;
    }

    public Component paint(Component name) {
        return name.copy().withColor(text);
    }
}
