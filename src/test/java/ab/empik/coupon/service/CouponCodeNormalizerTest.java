package ab.empik.coupon.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CouponCodeNormalizerTest {

    private final CouponCodeNormalizer normalizer = new CouponCodeNormalizer();

    @Test
    void shouldNormalizeCodeToUppercaseAndTrimmed() {
        assertEquals("WIOSNA", normalizer.normalize(" wiosna  "));
        assertEquals("ABC_123", normalizer.normalize("abc_123"));
        assertEquals("X", normalizer.normalize("x"));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenNullOrEmpty() {
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(null));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(""));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize("    "));
    }
}

