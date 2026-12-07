package com.classvoice.service;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * The site look chosen by the main admin. Every field is checked against a fixed list (see {@link #isValid()}):
 * these values end up in HTML attributes, so nothing outside the lists may ever be stored or shown.
 * Palettes 1 to 20 are built in. Palettes 21 to 40 mean custom slot (palette minus 20); then the five colour
 * fields carry that slot's colours (read from the database by AppearanceService, never typed by the page).
 * The getXxx methods exist so templates can write appearance.code, appearance.palette and so on.
 */
public record Appearance(int palette, String bg, String style, int glass, String corners, String buttons,
                         int textSize, int font, String hover, String layout,
                         String main, String accent, String deep, String soft, String tint) {

    public static final int FONT_MAX = 24;
    public static final int TEXT_MIN = 90;
    public static final int TEXT_MAX = 180;

    public static final Appearance DEFAULTS =
            new Appearance(1, "cream", "glass", 60, "classic", "match", 110, 7, "sweep", "open");

    private static final Set<String> BG = Set.of("cream", "tint");
    private static final Set<String> STYLE = Set.of("solid", "glass");
    private static final Set<String> CORNERS = Set.of("sharp", "classic", "soft");
    private static final Set<String> BUTTONS = Set.of("match", "pill");
    private static final Set<String> HOVER = Set.of("sweep", "rise", "fade", "lift", "line", "pop");
    private static final Set<String> LAYOUT = Set.of("open", "boxed");
    private static final Pattern HEX = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    /** The ten settings without colours: the page form and the built-in palettes use this. */
    public Appearance(int palette, String bg, String style, int glass, String corners, String buttons,
                      int textSize, int font, String hover, String layout) {
        this(palette, bg, style, glass, corners, buttons, textSize, font, hover, layout, null, null, null, null, null);
    }

    /** palette|bg|style|glass|corners|buttons|textSize|font|hover|layout|main|accent|deep|soft|tint (always 15 segments) */
    public String code() {
        return palette + "|" + bg + "|" + style + "|" + glass + "|" + corners + "|" + buttons + "|"
                + textSize + "|" + font + "|" + hover + "|" + layout + "|"
                + n(main) + "|" + n(accent) + "|" + n(deep) + "|" + n(soft) + "|" + n(tint);
    }

    public boolean isValid() {
        boolean base = palette >= 1 && palette <= 40
                && in(BG, bg) && in(STYLE, style)
                && glass >= 0 && glass <= 100 && glass % 5 == 0
                && in(CORNERS, corners) && in(BUTTONS, buttons)
                && textSize >= TEXT_MIN && textSize <= TEXT_MAX && textSize % 5 == 0
                && font >= 1 && font <= FONT_MAX
                && in(HOVER, hover) && in(LAYOUT, layout);
        if (!base) {
            return false;
        }
        if (palette <= 20) {
            return main == null && accent == null && deep == null && soft == null && tint == null;
        }
        // custom palette: colours may be absent while the request is still being checked, but never malformed
        return hexOrNull(main) && hexOrNull(accent) && hexOrNull(deep) && hexOrNull(soft) && hexOrNull(tint);
    }

    public boolean isCustom() {
        return palette > 20;
    }

    private static String n(String s) {
        return s == null ? "" : s;
    }

    private static boolean hexOrNull(String s) {
        return s == null || HEX.matcher(s).matches();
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
    public String getMain() { return main; }
    public String getAccent() { return accent; }
    public String getDeep() { return deep; }
    public String getSoft() { return soft; }
    public String getTint() { return tint; }
}
