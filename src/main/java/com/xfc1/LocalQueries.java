package com.xfc1;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@Profile("local")
@RestController
@RequestMapping("/api/v1")
class LocalQueries {
    enum Pair { EURUSD, GBPUSD, USDJPY }
    record Query(Pair pair, int sessions) {}
    record Point(LocalDate date, BigDecimal spot, int revision) {}
    record Result(Pair pair, LocalDate asOf, String unit, String source,
                  BigDecimal change, List<Point> points) {}
    record Problem(String code, String message, String requestId, boolean retryable) {}

    private final HikariDataSource pool = new HikariDataSource();
    private final JdbcTemplate fx = new JdbcTemplate(pool);

    LocalQueries(@Value("${oracle.url}") String url, @Value("${oracle.password}") String password) {
        pool.setJdbcUrl(url);
        pool.setUsername("xfc_reader");
        pool.setPassword(password);
        pool.setMaximumPoolSize(3);
        pool.setConnectionTimeout(5000);
        fx.setQueryTimeout(5);
    }

    @PreDestroy
    void close() { pool.close(); }

    @PostMapping("/queries")
    ResponseEntity<?> query(@RequestBody Query q) {
        if (q.pair() == null || q.sessions() < 2 || q.sessions() > 60) return invalid();
        String pair = q.pair().name();
        var points = fx.query("""
            select business_day, spot, revision from (
                select business_day, spot, revision from xfc_data.fx_spot
                where pair = ? order by business_day desc
            ) where rownum <= ? order by business_day
            """, (rs, i) -> new Point(rs.getDate(1).toLocalDate(), rs.getBigDecimal(2),
                rs.getInt(3)), pair, q.sessions());
        if (points.size() < 2) return error(404, "NO_DATA", "Insufficient observations.");
        var last = points.getLast();
        return ResponseEntity.ok(new Result(q.pair(), last.date(),
            pair.substring(3) + " per " + pair.substring(0,3), "Oracle · XFC_DATA.FX_SPOT (synthetic)",
            last.spot().subtract(points.getFirst().spot()), points));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Problem> invalid() {
        return error(400, "INVALID_QUERY", "Select a supported currency pair and 2–60 sessions.");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Problem> unavailable() {
        return error(503, "SOURCE_UNAVAILABLE", "Oracle unavailable.");
    }

    private ResponseEntity<Problem> error(int status, String code, String message) {
        return ResponseEntity.status(status).body(new Problem(code, message,
            UUID.randomUUID().toString(), status == 503));
    }
}
