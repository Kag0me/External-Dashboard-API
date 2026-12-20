package com.xfc1;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;

@Profile("local")
@RestController
@RequestMapping("/api/v1/admin")
class OracleCatalog {
    record Source(String schema, List<String> objects) {}
    record Field(String name, String type, boolean nullable, String description) {}
    record Constraint(String name, String kind, String field, String target, String targetField) {}
    record Entity(String name, String kind, String description, List<Field> fields,
                  List<Constraint> constraints) {}
    record Scan(long id, Instant scannedAt, String schema, List<Entity> entities, List<String> missing) {}

    private final NamedParameterJdbcTemplate oracle;
    private final Source source;
    private final ScanHistory history;

    OracleCatalog(OracleReader reader, ScanHistory history, @Value("${oracle.catalog.schema}") String schema,
                  @Value("${oracle.catalog.objects}") List<String> objects) {
        oracle = new NamedParameterJdbcTemplate(reader.jdbc());
        this.history = history;
        source = new Source(schema, objects.stream().map(String::trim).distinct().sorted().toList());
    }

    @GetMapping("/sources/oracle")
    Source check() {
        oracle.queryForObject("select 1 from dual", Map.of(), Integer.class);
        return source;
    }

    @PostMapping("/catalog/scans")
    synchronized Scan scan() {
        Scan result;
        try {
            result = inspect();
        } catch (DataAccessException e) {
            history.save(source, null);
            throw e;
        }
        long id = history.save(source, result);
        return new Scan(id, result.scannedAt(), source.schema(), result.entities(), result.missing());
    }

    @GetMapping("/catalog/scans")
    List<ScanHistory.Entry> scans() {
        return history.list(source);
    }

    @GetMapping("/catalog/scans/{id}")
    ResponseEntity<?> snapshot(@PathVariable long id) {
        var result = history.read(source, id);
        if (result.isEmpty()) {
            return ResponseEntity.status(404).body(new LocalQueries.Problem("NO_SNAPSHOT",
                "Snapshot unavailable in this scope.", UUID.randomUUID().toString(), false));
        }
        return ResponseEntity.ok(result.get());
    }

    private Scan inspect() {
        var scope = Map.of("owner", source.schema(), "names", source.objects());
        var entities = oracle.query("""
            select table_name, table_type, comments from all_tab_comments
            where owner = :owner and table_name in (:names) and table_type in ('TABLE','VIEW')
            order by table_name
            """, scope, (rs, i) -> new Entity(rs.getString(1), rs.getString(2), rs.getString(3),
                new java.util.ArrayList<>(), new java.util.ArrayList<>()));
        var index = new java.util.HashMap<String,Entity>();
        entities.forEach(e -> index.put(e.name(), e));
        oracle.query("""
            select f.table_name, f.column_name, case
                     when f.data_type in ('VARCHAR2','CHAR','NVARCHAR2','NCHAR')
                       then f.data_type || '(' || f.char_length || case f.char_used when 'C' then ' CHAR' else ' BYTE' end || ')'
                     when f.data_type = 'NUMBER' and f.data_precision is not null
                       then 'NUMBER(' || f.data_precision || ',' || f.data_scale || ')'
                     else f.data_type end, f.nullable, c.comments
            from all_tab_columns f left join all_col_comments c
              on c.owner=f.owner and c.table_name=f.table_name and c.column_name=f.column_name
            where f.owner=:owner and f.table_name in (:names)
            order by f.table_name, f.column_id
            """, scope, rs -> {
                var entity = index.get(rs.getString(1));
                if (entity != null) entity.fields().add(new Field(rs.getString(2),rs.getString(3),
                    "Y".equals(rs.getString(4)),rs.getString(5)));
            });
        oracle.query("""
            select k.table_name, k.constraint_name, k.constraint_type, f.column_name,
                   t.table_name, t.column_name
            from all_constraints k
            join all_cons_columns f on f.owner=k.owner and f.constraint_name=k.constraint_name
            left join all_cons_columns t on t.owner=k.r_owner and t.constraint_name=k.r_constraint_name
              and t.position=f.position and t.owner=:owner and t.table_name in (:names)
            where k.owner=:owner and k.table_name in (:names) and k.constraint_type in ('P','R','U','C')
            order by k.table_name, k.constraint_name, f.position
            """, scope, rs -> {
                var entity = index.get(rs.getString(1));
                if (entity != null) entity.constraints().add(new Constraint(rs.getString(2),
                    rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)));
            });
        var missing = source.objects().stream().filter(name -> !index.containsKey(name)).toList();
        return new Scan(0, Instant.now(), source.schema(), entities, missing);
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<LocalQueries.Problem> unavailable() {
        return ResponseEntity.status(503).body(new LocalQueries.Problem("SOURCE_UNAVAILABLE",
            "Catalog or metadata storage unavailable.", UUID.randomUUID().toString(), true));
    }
}
