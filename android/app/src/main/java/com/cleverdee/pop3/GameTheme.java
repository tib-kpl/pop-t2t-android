package com.cleverdee.pop3;

/* The colours of the in-game menu (GameMenu), in one place: Prince of Persia: The Two Thrones, a dark charcoal red
   with bronze and ember accents. Another game's port changes only this file. */
final class GameTheme {
    static final String TITLE = "The Two Thrones";
    static final int SCRIM = 0x99000000;        /* over the paused game */
    static final int PANEL = 0xEB17100F;        /* #17100F at about 92% */
    static final int PANEL_EDGE = 0xFFC8742E;   /* bronze outline */
    static final int ACCENT = 0xFFC8742E;       /* bronze */
    static final int ACCENT_LIGHT = 0xFFE39A55; /* ember */
    static final int TEXT = 0xFFF2E4D3;
    static final int TEXT_MUTED = 0xFFA8917B;
    static final int ROW = 0x1FE39A55;          /* an idle row */
    static final int FOCUS_FILL = 0xFF4A2412;   /* the focused row: dark ember ... */
    static final int FOCUS_EDGE = 0xFFE39A55;   /* ... with an ember edge */

    private GameTheme() { }
}
