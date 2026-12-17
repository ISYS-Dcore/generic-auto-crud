package io.github.isysdcore.genericAutoCrud.utils;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for {@link DateUtils} parsing helpers.
 */
class DateUtilsTest {

    @Test
    void strToDateParsesIsoDate() {
        Date date = DateUtils.strToDate("2024-01-15");

        assertNotNull(date);
    }

    @Test
    void strToInstantParsesIsoDateTime() {
        Instant instant = DateUtils.strToInstant("2024-01-15T10:15:30");

        assertNotNull(instant);
    }

    @Test
    void strToInstantReturnsNullForGarbage() {
        assertNull(DateUtils.strToInstant("not-a-date"));
    }
}
