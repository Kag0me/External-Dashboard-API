package com.xfc1;

import com.xfc1.OracleCatalog.Entity;
import com.xfc1.OracleCatalog.Scan;
import com.xfc1.OracleCatalog.Source;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
@Profile("local")
class ScanHistory {
    record Entry(long id, Instant scannedAt, String status, int objectCount, int fieldCount) {}
    record Payload(List<Entity> entities, List<String> missing) {}

    private final JdbcTemplate db;
    private final JsonMapper json;

    ScanHistory(JdbcTemplate db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    // Scope every read to the current YAML allowlist, including direct lookups by ID.
    long save(Source source, Scan scan) {
        String status = scan == null ? "FAILED" : scan.missing().isEmpty() ? "COMPLETE" : "PARTIAL";
        int fields = scan == null ? 0 : scan.entities().stream().mapToInt(e -> e.fields().size()).sum();
        return db.queryForObject("""
            insert into catalog_scan(scope, scanned_at, status, object_count, field_count, snapshot)
            values (?::jsonb, ?, ?, ?, ?, ?::jsonb) returning id
            """, Long.class, json.writeValueAsString(source),
            Timestamp.from(scan == null ? Instant.now() : scan.scannedAt()), status,
            scan == null ? 0 : scan.entities().size(), fields,
            scan == null ? null : json.writeValueAsString(new Payload(scan.entities(), scan.missing())));
    }

    List<Entry> list(Source source) {
        return db.query("""
            select id, scanned_at, status, object_count, field_count
            from catalog_scan where scope = ?::jsonb order by id desc
            """, (rs, i) -> new Entry(rs.getLong(1), rs.getTimestamp(2).toInstant(),
                rs.getString(3), rs.getInt(4), rs.getInt(5)), json.writeValueAsString(source));
    }

    Optional<Scan> read(Source source, long id) {
        return db.query("""
            select scanned_at, snapshot from catalog_scan
            where scope = ?::jsonb and id = ? and snapshot is not null
            """, (rs, i) -> {
                var data = json.readValue(rs.getString(2), Payload.class);
                return new Scan(id, rs.getTimestamp(1).toInstant(), source.schema(),
                    data.entities(), data.missing());
            }, json.writeValueAsString(source), id).stream().findFirst();
    }
}
