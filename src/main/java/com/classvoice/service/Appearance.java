package com.classvoice.service;

import java.util.Set;

/**
 * The site look chosen by the main admin. Every field is checked against a fixed list (see {@link #isValid()}):
 * these values end up in HTML attributes, so nothing outside the lists may ever be stored or shown.
 * The getXxx methods exist so templates can write appearance.code, appearance.palette and so on.
 */
public record Appearance(int palette, String bg, String style, int glass, String corners, String buttons,
                         int textSize, int font, String hover, String layout) {

    public static final Appearance DEFAULTS =
            new Appearance(1, "cream", "glass", 60, "classic", "match", 110, 7, "sweep", "open");

    private static final Set<String> BG = Set.of("cream", "tint");
    private static final Set<String> STYLE = Set.of("solid", "glass");
    private static final Set<String> CORNERS = Set.of("sharp", "classic", "soft");
    private static final Set<String> BUTTONS = Set.of("match", "pill");
    private static final Set<String> HOVER = Set.of("sweep", "rise", "fade", "lift", "line", "pop");
    private static final Set<String> LAYOUT = Set.of("open", "boxed");

    /** palette|bg|style|glass|corners|buttons|textSize|font|hover|layout */
    public String code() {
        return palette + "|" + bg + "|" + style + "|" + glass + "|" + corners + "|" + buttons + "|"
                + textSize + "|" + font + "|" + hover + "|" + layout;
    }

    public boolean isValid() {
        return palette >= 1 && palette <= 20
                && in(BG, bg) && in(STYLE, style)
                && glass >= 0 && glass <= 100 && glass % 5 == 0
                && in(CORNERS, corners) && in(BUTTONS, buttons)
                && textSize >= 90 && textSize <= 135 && textSize % 5 == 0
                && font >= 1 && font <= 8
                && in(HOVER, hover) && in(LAYOUT, layout);
    }

    private static boolean in(Set<String> allowed, String value) {
        return value != null && allowed.contains(value);
    }

    public String getCode() { return code(); }
    public int getPalette() { return palette; }
    public String getBg() { return bg; }
    public String getStyle() { return style; }
    public int getGlass() { return glass; }
    public String getCorners() { return corners; }
    public String getButtons() { return buttons; }
    public int getTextSize() { return textSize; }
    public int getFont() { return font; }
    public String getHover() { return hover; }
    public String getLayout() { return layout; }
}
