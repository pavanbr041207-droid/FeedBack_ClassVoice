package com.classvoice.service;

import java.sql.Timestamp;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and saves the one-row appearance setting. get() runs on every page, so it is cached and never throws. */
@Service
public class AppearanceService {

    private static final Logger log = LoggerFactory.getLogger(AppearanceService.class);

    private static final String SELECT = "select palette, bg, style, glass, corners, buttons, text_size, font, hover, layout "
            + "from appearance_settings where id = 1";
    private static final String UPDATE = "update appearance_settings set palette = ?, bg = ?, style = ?, glass = ?, "
            + "corners = ?, buttons = ?, text_size = ?, font = ?, hover = ?, layout = ?, updated_at = ?, updated_by = ? "
            + "where id = 1";
    private static final String INSERT = "insert into appearance_settings (id, palette, bg, style, glass, corners, "
            + "buttons, text_size, font, hover, layout, updated_at, updated_by) values (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AppTime time;

    private volatile Appearance cached;

    public AppearanceService(JdbcTemplate jdbc, AuditService audit, AppTime time) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.time = time;
    }

    /** The saved look, or the defaults when the row is missing, unreadable or holds a value outside the lists. */
    public Appearance get() {
        Appearance current = cached;
        if (current != null) {
            return current;
        }
        try {
            List<Appearance> rows = jdbc.query(SELECT, (rs, i) -> new Appearance(
                    rs.getInt("palette"), rs.getString("bg"), rs.getString("style"), rs.getInt("glass"),
                    rs.getString("corners"), rs.getString("buttons"), rs.getInt("text_size"), rs.getInt("font"),
                    rs.getString("hover"), rs.getString("layout")));
            Appearance loaded = rows.isEmpty() || !rows.get(0).isValid() ? Appearance.DEFAULTS : rows.get(0);
            cached = loaded;
            return loaded;
        } catch (RuntimeException e) {
            log.warn("Could not read appearance settings, using defaults: {}", e.toString());
            return Appearance.DEFAULTS;
        }
    }

    /** Saves after checking EVERY field against the allowed lists. Throws IllegalArgumentException, saves nothing. */
    @Transactional
    public Appearance save(Appearance value, Long adminId) {
        if (value == null || !value.isValid()) {
            throw new IllegalArgumentException("Appearance value is not allowed");
        }
        write(value, adminId);
        audit.log(adminId, "APPEARANCE_CHANGED", "SETTING", "appearance", value.code());
        return value;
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
