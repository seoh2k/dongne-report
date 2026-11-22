package io.github.seoh2k.dongnereport;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DongneReportApplicationTests {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads() {
    }

    @Test
    void postgisIsEnabledByMigration() {
        String version = jdbcTemplate.queryForObject(
                "select extversion from pg_extension where extname = 'postgis'", String.class);

        assertThat(version).isNotBlank();
    }
}
