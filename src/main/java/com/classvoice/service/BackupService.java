package com.classvoice.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.rowset.SqlRowSetMetaData;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Full backup as one ZIP (a CSV file per table) and restore into a fresh database. The backup contains password
 * hashes and the identity mapping, so only the main admin may use it and the file must be kept private.
 */
@Service
public class BackupService {

    /** Parents before children. Roles and the schema history are not part of a backup. */
    public static final List<String> TABLES = List.of("departments", "academic_years", "semesters", "sections", "subjects",
            "users", "students", "teacher_assignments", "college_settings", "college_logo", "question_bank",
            "feedback_sessions", "session_questions", "feedback_participation", "feedback_submissions",
            "feedback_answers", "identity_mapping", "identity_lookups", "notifications", "audit_logs");

    /** Tables whose "id" column is an identity column that must be moved forward after a restore. */
    private static final Set<String> HAS_IDENTITY_ID = new HashSet<>(TABLES);

    private static final String NULL_TOKEN = "\\N";
    private static final String FORMAT = "1";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final AuditService audit;
    private final AppTime time;

    public BackupService(JdbcTemplate jdbc, TransactionTemplate tx, AuditService audit, AppTime time) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.audit = audit;
        this.time = time;
        HAS_IDENTITY_ID.remove("identity_mapping");
    }

    // ---------------------------------------------------------------- backup

    public byte[] createBackup(Long actor) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            put(zip, "manifest.txt", ("app=ClassVoice\nformat=" + FORMAT + "\ncreated=" + time.now()
                    + "\nmigrations=" + migrationCount() + "\n").getBytes(StandardCharsets.UTF_8));
            for (String table : TABLES) {
                put(zip, table + ".csv", dump(table).getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not create the backup", e);
        }
        audit.log(actor, "BACKUP_DOWNLOADED", "BACKUP", null, "tables=" + TABLES.size());
        return bytes.toByteArray();
    }

    private String dump(String table) {
        StringBuilder out = new StringBuilder();
        jdbc.query("select * from " + table + " order by 1", rs -> {
            ResultSetMetaData md = rs.getMetaData();
            int n = md.getColumnCount();
            if (out.length() == 0) {
                List<String> header = new ArrayList<>();
                for (int i = 1; i <= n; i++) {
                    header.add(md.getColumnLabel(i).toLowerCase(Locale.ROOT));
                }
                out.append(rawLine(header));
            }
            List<String> cells = new ArrayList<>();
            for (int i = 1; i <= n; i++) {
                cells.add(encode(rs.getObject(i)));
            }
            out.append(rawLine(cells));
        });
        if (out.length() == 0) {
            // an empty table still needs its header so the restore can check the columns
            SqlRowSetMetaData md = jdbc.queryForRowSet("select * from " + table + " where 1 = 0").getMetaData();
            List<String> header = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                header.add(md.getColumnLabel(i).toLowerCase(Locale.ROOT));
            }
            out.append(rawLine(header));
        }
        return out.toString();
    }

    private static String encode(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof byte[] b) {
            return "b64:" + Base64.getEncoder().encodeToString(b);
        }
        if (o instanceof Timestamp t) {
            return t.toInstant().toString();
        }
        if (o instanceof java.sql.Date d) {
            return d.toLocalDate().toString();
        }
        return o.toString();
    }

    /** Lossless CSV line: null is \N, and a real value that starts with a backslash gets one more. */
    private static String rawLine(List<String> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            String v = cells.get(i);
            if (v == null) {
                sb.append(NULL_TOKEN);
                continue;
            }
            if (v.startsWith("\\")) {
                v = "\\" + v;
            }
            if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
                v = "\"" + v.replace("\"", "\"\"") + "\"";
            }
            sb.append(v);
        }
        return sb.append('\n').toString();
    }

    private static String decode(String cell) {
        if (NULL_TOKEN.equals(cell)) {
            return null;
        }
        return cell.startsWith("\\\\") ? cell.substring(1) : cell;
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }

    // --------------------------------------------------------------- restore

    /** Restores into a database that holds no college data yet. Returns the number of rows restored. */
    public int restore(Long actor, byte[] zipBytes) {
        requireFreshDatabase();
        Map<String, byte[]> files = readZip(zipBytes);
        byte[] manifest = files.get("manifest.txt");
        if (manifest == null) {
            throw new FieldValidationException("file", "This is not a ClassVoice backup (no manifest)");
        }
        Map<String, String> info = new HashMap<>();
        for (String line : new String(manifest, StandardCharsets.UTF_8).split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                info.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }
        if (!"ClassVoice".equals(info.get("app")) || !FORMAT.equals(info.get("format"))) {
            throw new FieldValidationException("file", "This backup has an unknown format");
        }
        if (!String.valueOf(migrationCount()).equals(info.get("migrations"))) {
            throw new FieldValidationException("file",
                    "This backup was made by a different version of ClassVoice and cannot be restored here");
        }

        // read and check everything before touching the database
        Map<String, List<List<String>>> parsed = new HashMap<>();
        Map<String, List<String>> columns = new HashMap<>();
        Map<String, List<String>> typeNames = new HashMap<>();
        for (String table : TABLES) {
            byte[] csv = files.get(table + ".csv");
            if (csv == null) {
                throw new FieldValidationException("file", "The backup is missing " + table + ".csv");
            }
            List<List<String>> rows = CsvUtil.parse(new String(csv, StandardCharsets.UTF_8));
            if (rows.isEmpty()) {
                throw new FieldValidationException("file", table + ".csv is empty");
            }
            SqlRowSetMetaData md = jdbc.queryForRowSet("select * from " + table + " where 1 = 0").getMetaData();
            List<String> actual = new ArrayList<>();
            List<String> types = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                actual.add(md.getColumnLabel(i).toLowerCase(Locale.ROOT));
                types.add(md.getColumnTypeName(i).toLowerCase(Locale.ROOT));
            }
            List<String> header = new ArrayList<>();
            for (String h : rows.get(0)) {
                header.add(h.trim().toLowerCase(Locale.ROOT));
            }
            if (new HashSet<>(header).size() != header.size() || !new HashSet<>(header).equals(new HashSet<>(actual))) {
                throw new FieldValidationException("file", table + ".csv does not match this version of the database");
            }
            for (int r = 1; r < rows.size(); r++) {
                if (rows.get(r).size() != header.size()) {
                    throw new FieldValidationException("file", table + ".csv has a damaged row " + (r + 1));
                }
            }
            parsed.put(table, rows);
            columns.put(table, header);
            typeNames.put(table, types);
            // keep actual column order for typing
            Map<String, String> typeByName = new HashMap<>();
            for (int i = 0; i < actual.size(); i++) {
                typeByName.put(actual.get(i), types.get(i));
            }
            List<String> ordered = new ArrayList<>();
            for (String h : header) {
                ordered.add(typeByName.get(h));
            }
            typeNames.put(table, ordered);
        }

        int total = tx.execute(status -> {
            for (int i = TABLES.size() - 1; i >= 0; i--) {
                jdbc.update("delete from " + TABLES.get(i));
            }
            jdbc.update("delete from persistent_logins");
            int count = 0;
            for (String table : TABLES) {
                List<List<String>> rows = parsed.get(table);
                List<String> cols = columns.get(table);
                List<String> types = typeNames.get(table);
                String sql = "insert into " + table + " (" + String.join(", ", cols) + ") values ("
                        + String.join(", ", java.util.Collections.nCopies(cols.size(), "?")) + ")";
                for (int r = 1; r < rows.size(); r++) {
                    Object[] args = new Object[cols.size()];
                    for (int c = 0; c < cols.size(); c++) {
                        args[c] = convert(types.get(c), decode(rows.get(r).get(c)));
                    }
                    jdbc.update(sql, args);
                    count++;
                }
            }
            return count;
        });
        advanceSequences();
        audit.log(null, "BACKUP_RESTORED", "BACKUP", null, "rows=" + total + ";by=" + actor);
        return total;
    }

    private void requireFreshDatabase() {
        long departments = count("select count(*) from departments");
        long students = count("select count(*) from students");
        long sessions = count("select count(*) from feedback_sessions");
        long nonAdmins = count("select count(*) from users u join roles r on r.id = u.role_id where r.name <> 'COLLEGE_ADMIN'");
        if (departments > 0 || students > 0 || sessions > 0 || nonAdmins > 0) {
            throw new FieldValidationException("restore",
                    "Restore works only on a fresh database with no departments, students, teachers or sessions yet");
        }
    }

    private long count(String sql) {
        Long n = jdbc.queryForObject(sql, Long.class);
        return n == null ? 0 : n;
    }

    private long migrationCount() {
        return count("select count(*) from flyway_schema_history where success = true");
    }

    private Map<String, byte[]> readZip(byte[] zipBytes) {
        Map<String, byte[]> files = new HashMap<>();
        long total = 0;
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                if (entry.isDirectory() || entry.getName().contains("/") || entry.getName().contains("\\")) {
                    continue;
                }
                byte[] data = in.readAllBytes();
                total += data.length;
                if (total > 200L * 1024 * 1024) {
                    throw new FieldValidationException("file", "The backup is too large");
                }
                files.put(entry.getName(), data);
            }
        } catch (IOException e) {
            throw new FieldValidationException("file", "This file is not a valid backup ZIP");
        }
        if (files.isEmpty()) {
            throw new FieldValidationException("file", "This file is not a valid backup ZIP");
        }
        return files;
    }

    private static Object convert(String typeName, String text) {
        if (text == null) {
            return null;
        }
        String t = typeName == null ? "" : typeName;
        try {
            if (t.contains("time zone") || t.equals("timestamptz")) {
                return OffsetDateTime.parse(text);
            }
            if (t.startsWith("timestamp")) {
                return LocalDateTime.parse(text);
            }
            if (t.equals("date")) {
                return LocalDate.parse(text);
            }
            if (t.contains("bool")) {
                return Boolean.parseBoolean(text);
            }
            if (t.equals("bigint") || t.equals("int8") || t.equals("integer") || t.equals("int4") || t.equals("int")
                    || t.equals("smallint") || t.equals("int2")) {
                return Long.parseLong(text);
            }
            if (t.contains("binary") || t.contains("bytea") || t.contains("blob")) {
                return Base64.getDecoder().decode(text.startsWith("b64:") ? text.substring(4) : text);
            }
        } catch (RuntimeException e) {
            throw new FieldValidationException("file", "The backup contains a value that cannot be read: " + e.getClass().getSimpleName());
        }
        return text;
    }

    /** After inserting explicit ids, the identity counters must continue after the highest id. */
    private void advanceSequences() {
        String product = jdbc.execute((ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());
        boolean postgres = product != null && product.toLowerCase(Locale.ROOT).contains("postgres");
        for (String table : TABLES) {
            if (!HAS_IDENTITY_ID.contains(table)) {
                continue;
            }
            long next = count("select coalesce(max(id), 0) from " + table) + 1;
            if (postgres) {
                jdbc.queryForObject("select setval(pg_get_serial_sequence('" + table + "', 'id'), " + next + ", false)", Long.class);
            } else {
                jdbc.execute("alter table " + table + " alter column id restart with " + next);
            }
        }
    }
}
