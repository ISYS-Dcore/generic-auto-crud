package io.github.isysdcore.genericAutoCrud.utils;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Unit tests for pagination clamping in {@link DefaultSearchParameters}.
 */
class DefaultSearchParametersTest {

    @Test
    void clampsNegativePageAndSize() {
        Pageable pageable = DefaultSearchParameters.preparePages(-5, -10, 1);

        assertEquals(0, pageable.getPageNumber());
        assertEquals(1, pageable.getPageSize());
    }

    @Test
    void capsPageSizeAtMaximum() {
        Pageable pageable = DefaultSearchParameters.preparePages(0, 1_000_000, 1);

        assertEquals(1000, pageable.getPageSize());
    }

    @Test
    void keepsValidValuesAndSort() {
        Pageable pageable = DefaultSearchParameters.preparePages(2, 50, -1);

        assertEquals(2, pageable.getPageNumber());
        assertEquals(50, pageable.getPageSize());
        assertFalse(pageable.getSort().isEmpty());
    }
}
