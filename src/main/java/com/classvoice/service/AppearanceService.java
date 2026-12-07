package com.classvoice.service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads and saves the one-row appearance setting and the 20 custom colour slots.
 * get() runs on every page, so it is cached and never throws.
 */
@Service
public class AppearanceService {

    private static final Logger log = LoggerFactory.getLogger(AppearanceService.class);

    private static final String SELECT = "select a.palette, a.bg, a.style, a.glass, a.corners, a.buttons, a.text_size, "
            + "a.font, a.hover, a.layout, c.main, c.accent, c.deep, c.soft, c.tint "
            + "from appearance_settings a left join custom_palettes c on c.slot = a.palette - 20 where a.id = 1";
    private static final String UPDATE = "update appearance_settings set palette = ?, bg = ?, style = ?, glass = ?, "
            + "corners = ?, buttons = ?, text_size = ?, font = ?, hover = ?, layout = ?, updated_at = ?, updated_by = ? "
            + "where id = 1";
    private static final String INSERT = "insert into appearance_settings (id, palette, bg, style, glass, corners, "
            + "buttons, text_size, font, hover, layout, updated_at, updated_by) values (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SELECT_SLOT = "select slot, name, main, accent, deep, soft, tint from custom_palettes "
            + "where slot = ?";
    private static final String UPDATE_SLOT = "update custom_palettes set name = ?, main = ?, accent = ?, deep = ?, "
            + "soft = ?, tint = ?, updated_at = ?, updated_by = ? where slot = ?";
    private static final String INSERT_SLOT = "insert into custom_palettes (slot, name, main, accent, deep, soft, tint, "
            + "updated_at, updated_by) values (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final Pattern HEX = Pattern.compile("^#[0-9A-F]{6}$");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9 .-]{1,24}$");
    /** Small tolerance so rounding differences do not reject colours the front end accepted. */
    private static final double TOLERANCE = 0.05;

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AppTime time;

    private volatile Appearance cached;

    public AppearanceService(JdbcTemplate jdbc, AuditService audit, AppTime time) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.time = time;
    }

    /**
     * The saved look. Falls back to the defaults when the row is missing, unreadable or holds a value outside the
     * lists. If the chosen custom slot is empty (for example emptied behind our back) the palette falls back to 1
     * and the other settings are kept, so a page never breaks.
     */
    public Appearance get() {
        Appearance current = cached;
        if (current != null) {
            return current;
        }
        try {
            List<Appearance> rows = jdbc.query(SELECT, (rs, i) -> new Appearance(
                    rs.getInt("palette"), rs.getString("bg"), rs.getString("style"), rs.getInt("glass"),
                    rs.getString("corners"), rs.getString("buttons"), rs.getInt("text_size"), rs.getInt("font"),
                    rs.getString("hover"), rs.getString("layout"),
                    rs.getString("main"), rs.getString("accent"), rs.getString("deep"),
                    rs.getString("soft"), rs.getString("tint")));
            Appearance loaded = rows.isEmpty() ? Appearance.DEFAULTS : settle(rows.get(0));
            cached = loaded;
            return loaded;
        } catch (RuntimeException e) {
            log.warn("Could not read appearance settings, using defaults: {}", e.toString());
            return Appearance.DEFAULTS;
        }
    }

    private static Appearance settle(Appearance row) {
        if (row.palette() > 20 && (row.main() == null || row.accent() == null)) {
            row = new Appearance(1, row.bg(), row.style(), row.glass(), row.corners(), row.buttons(),
                    row.textSize(), row.font(), row.hover(), row.layout());
        }
        if (row.palette() <= 20 && (row.main() != null || row.accent() != null)) {
            return Appearance.DEFAULTS;
        }
        return row.isValid() ? row : Appearance.DEFAULTS;
    }

    /** Saves after checking EVERY field against the allowed lists. Throws IllegalArgumentException, saves nothing. */
    @Transactional
    public Appearance save(Appearance wanted, Long adminId) {
        if (wanted == null) {
            throw new IllegalArgumentException("Appearance value is not allowed");
        }
        // The page form never carries colours: only the ten settings are taken from the request.
        Appearance base = new Appearance(wanted.palette(), wanted.bg(), wanted.style(), wanted.glass(),
                wanted.corners(), wanted.buttons(), wanted.textSize(), wanted.font(), wanted.hover(), wanted.layout());
        if (!base.isValid()) {
            throw new IllegalArgumentException("Appearance value is not allowed");
        }
        CustomPalette slot = null;
        if (base.palette() > 20) {
            slot = loadSlot(base.palette() - 20);
            if (slot == null || !slot.isFilled()) {
                throw new IllegalArgumentException("That custom colour slot is empty");
            }
        }
        write(base, adminId);
        Appearance saved = slot == null ? base : new Appearance(base.palette(), base.bg(), base.style(), base.glass(),
                base.corners(), base.buttons(), base.textSize(), base.font(), base.hover(), base.layout(),
                slot.main(), slot.accent(), slot.deep(), slot.soft(), slot.tint());
        audit.log(adminId, "APPEARANCE_CHANGED", "SETTING", "appearance", saved.code());
        return saved;
    }

    @Transactional
    public Appearance reset(Long adminId) {
        write(Appearance.DEFAULTS, adminId);
        audit.log(adminId, "APPEARANCE_RESET", "SETTING", "appearance", Appearance.DEFAULTS.code());
        return Appearance.DEFAULTS;
    }

    public void clearCache() {
        cached = null;
    }

    // ---------- custom colour slots ----------

    /** Exactly 20 items, slot 1 to 20 in order, empty slots included. */
    public List<CustomPalette> customPalettes() {
        List<CustomPalette> out = new ArrayList<>(20);
        for (int slot = 1; slot <= 20; slot++) {
            CustomPalette p = loadSlot(slot);
            out.add(p == null ? CustomPalette.empty(slot) : p);
        }
        return out;
    }

    /**
     * Validates and saves one slot. Everything is checked before anything is written; any problem throws
     * IllegalArgumentException and saves nothing. deep, soft and tint are optional (null or empty).
     */
    @Transactional
    public CustomPalette saveCustom(int slot, String name, String main, String accent, String deep, String soft,
                                    String tint, Long adminId) {
        if (slot < 1 || slot > 20) {
            throw new IllegalArgumentException("Slot must be 1 to 20");
        }
        String cleanName = name == null ? null : name.trim();
        if (cleanName != null && cleanName.isEmpty()) {
            cleanName = null;
        }
        if (cleanName != null && !NAME.matcher(cleanName).matches()) {
            throw new IllegalArgumentException("Name not allowed");
        }
        String m = colour(main, true);
        String a = colour(accent, true);
        String d = colour(deep, false);
        String s = colour(soft, false);
        String t = colour(tint, false);

        String deepEffective = d != null ? d : Contrast.mix(m, "#000000", 0.38);
        if (Contrast.ratio("#FFFFFF", m) < 4.5 - TOLERANCE
                || Contrast.ratio("#231F20", a) < 4.5 - TOLERANCE
                || Contrast.ratio(a, deepEffective) < 3.0 - TOLERANCE) {
            throw new IllegalArgumentException("Colours are not readable enough");
        }

        Timestamp now = Timestamp.from(time.now());
        int changed = jdbc.update(UPDATE_SLOT, cleanName, m, a, d, s, t, now, adminId, slot);
        if (changed == 0) {
            jdbc.update(INSERT_SLOT, slot, cleanName, m, a, d, s, t, now, adminId);
        }
        clearCache();
        audit.log(adminId, "CUSTOM_PALETTE_SAVED", "SETTING", "custom-" + slot, colourDetail(m, a, d, s, t));
        return new CustomPalette(slot, cleanName, m, a, d, s, t);
    }

    /** Empties a slot. If that slot is the palette in use, the palette goes back to the default (1). */
    @Transactional
    public void deleteCustom(int slot, Long adminId) {
        if (slot < 1 || slot > 20) {
            throw new IllegalArgumentException("Slot must be 1 to 20");
        }
        Timestamp now = Timestamp.from(time.now());
        int changed = jdbc.update(UPDATE_SLOT, null, null, null, null, null, null, now, adminId, slot);
        if (changed == 0) {
            jdbc.update(INSERT_SLOT, slot, null, null, null, null, null, null, now, adminId);
        }
        jdbc.update("update appearance_settings set palette = 1, updated_at = ?, updated_by = ? "
                + "where id = 1 and palette = ?", now, adminId, 20 + slot);
        clearCache();
        audit.log(adminId, "CUSTOM_PALETTE_DELETED", "SETTING", "custom-" + slot, "slot emptied");
    }

    private CustomPalette loadSlot(int slot) {
        List<CustomPalette> rows = jdbc.query(SELECT_SLOT, (rs, i) -> new CustomPalette(rs.getInt("slot"),
                rs.getString("name"), rs.getString("main"), rs.getString("accent"), rs.getString("deep"),
                rs.getString("soft"), rs.getString("tint")), slot);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Trims, upper-cases and checks #RRGGBB. Empty means "not given": allowed only when not required. */
    private static String colour(String value, boolean required) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            if (required) {
                throw new IllegalArgumentException("Colour required");
            }
            return null;
        }
        v = v.toUpperCase();
        if (!HEX.matcher(v).matches()) {
            throw new IllegalArgumentException("Colour must look like #RRGGBB");
        }
        return v;
    }

    private static String colourDetail(String m, String a, String d, String s, String t) {
        return m + "|" + a + "|" + (d == null ? "" : d) + "|" + (s == null ? "" : s) + "|" + (t == null ? "" : t);
    }

    private void write(Appearance a, Long adminId) {
        Timestamp now = Timestamp.from(time.now());
        int changed = jdbc.update(UPDATE, a.palette(), a.bg(), a.style(), a.glass(), a.corners(), a.buttons(),
                a.textSize(), a.font(), a.hover(), a.layout(), now, adminId);
        if (changed == 0) {
            jdbc.update(INSERT, a.palette(), a.bg(), a.style(), a.glass(), a.corners(), a.buttons(),
                    a.textSize(), a.font(), a.hover(), a.layout(), now, adminId);
        }
        clearCache();
    }
}
