package com.talkfolio;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The most basic safety net: the app starts and Flyway created our schema. */
class ApplicationStartupTest extends IntegrationTest {

    @Test
    void flywayCreatesTheSchema() {
        Integer applied = jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE success", Integer.class);
        assertThat(applied).isGreaterThanOrEqualTo(1);

        Integer tables = jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name IN ('users', 'entries')""", Integer.class);
        assertThat(tables).isEqualTo(2);
    }
}
