package com.xfc1;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
class OracleReader {
    private final HikariDataSource pool = new HikariDataSource();
    private final JdbcTemplate jdbc = new JdbcTemplate(pool);

    OracleReader(@Value("${oracle.url}") String url, @Value("${oracle.username}") String username,
                 @Value("${oracle.password}") String password) {
        pool.setJdbcUrl(url);
        pool.setUsername(username);
        pool.setPassword(password);
        pool.setMaximumPoolSize(3);
        pool.setConnectionTimeout(5000);
        jdbc.setQueryTimeout(5);
    }

    JdbcTemplate jdbc() { return jdbc; }

    @PreDestroy
    void close() { pool.close(); }
}
