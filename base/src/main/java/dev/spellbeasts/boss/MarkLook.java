package dev.spellbeasts.boss;


/** The colours in which a mark on the floor is drawn, as ARGB. Both edges stay visible on any floor: one is pale, one dark. */
public enum MarkLook {
    /** Lightning. A line crackles for as long as it hurts. */
    STORM(0xFFE4F6FF, 0xD0102A44, 0x906FC7F2),
    /** Old blades and torn-up earth. Redder than rust, so that it stands out from bare earth. */
    IRON(0xFFFFE9D6, 0xD02A160C, 0xA0E8452A),
    /** The way of something cold. A strong blue, because ice alone is lost on a grey floor. */
    FROST(0xFFF4FCFF, 0xD00E2A3C, 0xA03FA9E6),
    /** Whatever a super rare spell boss strikes with. */
    GOLD(0xFFFFFDF2, 0xE016121A, 0xB0F0AE2C),
    /** What grows out of the rock in the deep. */
    CRYSTAL(0xFFF3E9FF, 0xD01C1050, 0xA08A5CF0),
    /** What falls from the wings of a moth. */
    DUST(0xFFF6EEDC, 0xD0171225, 0xA0A294B8);

    public final int border;
    public final int edge;
    public final int fill;

    MarkLook(int border, int edge, int fill) {
        this.border = border;
        this.edge = edge;
        this.fill = fill;
    }
}
