package ab.empik.coupon.repository;

import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.model.CouponRedemption;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class CouponJpaRepositoryTest {

    @Autowired private CouponJpaRepository couponJpaRepository;
    @Autowired private CouponRedemptionJpaRepository couponRedemptionJpaRepository;
    @Autowired private TestEntityManager entityManager;

    // ──────────────────────────── helpers ────────────────────────────

    private Coupon saveCoupon(String code) {
        return couponJpaRepository.saveAndFlush(Coupon.builder()
                .id(UUID.randomUUID())
                .code(code)
                .maxUses(5)
                .currentUses(0)
                .countryCode("PL")
                .createdAt(Instant.now())
                .build());
    }

    private void saveRedemption(UUID couponId, String userId) {
        couponRedemptionJpaRepository.saveAndFlush(CouponRedemption.builder()
                .id(UUID.randomUUID())
                .couponId(couponId)
                .userId(userId)
                .redeemedAt(Instant.now())
                .build());
    }

    // ──���───────────────────── findByCode ─────────────────────────────

    @Test
    void shouldFindCouponByExistingCode() {
        saveCoupon("SUMMER");
        Optional<Coupon> result = couponJpaRepository.findByCode("SUMMER");
        assertTrue(result.isPresent());
        assertEquals("SUMMER", result.get().getCode());
    }

    @Test
    void shouldReturnEmptyWhenCodeDoesNotExist() {
        Optional<Coupon> result = couponJpaRepository.findByCode("NOTEXIST");
        assertTrue(result.isEmpty());
    }

    // ──────────────────────── existsByCode ───────────────────────────

    @Test
    void shouldReturnTrueForExistingCode() {
        saveCoupon("PROMO");
        assertTrue(couponJpaRepository.existsByCode("PROMO"));
    }

    @Test
    void shouldReturnFalseForNonExistingCode() {
        assertFalse(couponJpaRepository.existsByCode("GHOST"));
    }

    // ────────────────── incrementUsageIfAvailable ────────────────────

    @Test
    void shouldIncrementCurrentUsesWhenBelowMaxLimit() {
        Coupon coupon = saveCoupon("WINTER"); // maxUses=5, currentUses=0
        // Flush & clear to ensure the INSERT is committed to DB
        // and the first-level cache is clean before the @Modifying query runs
        entityManager.flush();
        entityManager.clear();

        int updated = couponJpaRepository.incrementUsageIfAvailable(coupon.getId());

        assertEquals(1, updated);
        entityManager.flush();
        entityManager.clear();
        Coupon refreshed = couponJpaRepository.findById(coupon.getId()).orElseThrow();
        assertEquals(1, refreshed.getCurrentUses());
    }

    @Test
    void shouldNotIncrementCurrentUsesWhenAtMaxLimit() {
        Coupon coupon = Coupon.builder()
                .id(UUID.randomUUID())
                .code("FULL")
                .maxUses(3)
                .currentUses(3) // already at max
                .countryCode("PL")
                .createdAt(Instant.now())
                .build();
        couponJpaRepository.saveAndFlush(coupon);
        entityManager.flush();
        entityManager.clear();

        int updated = couponJpaRepository.incrementUsageIfAvailable(coupon.getId());

        assertEquals(0, updated);
    }

    @Test
    void shouldHandleConcurrentIncrementCorrectly() {
        Coupon coupon = Coupon.builder()
                .id(UUID.randomUUID())
                .code("LIMITED")
                .maxUses(2)
                .currentUses(1)
                .countryCode("PL")
                .createdAt(Instant.now())
                .build();
        couponJpaRepository.saveAndFlush(coupon);
        entityManager.flush();
        entityManager.clear();

        int first = couponJpaRepository.incrementUsageIfAvailable(coupon.getId());
        entityManager.flush();
        entityManager.clear();
        int second = couponJpaRepository.incrementUsageIfAvailable(coupon.getId());

        assertEquals(1, first);   // first increment succeeds
        assertEquals(0, second);  // second increment fails — limit reached
    }

    // ────────────────── unique constraints ───────────────────────────

    @Test
    void shouldEnforceUniqueCodeConstraint() {
        saveCoupon("UNIQUE");
        assertThrows(DataIntegrityViolationException.class,
                () -> saveCoupon("UNIQUE"));
    }

    @Test
    void shouldEnforceUniqueRedemptionPerUserAndCoupon() {
        Coupon coupon = saveCoupon("ONCE");
        saveRedemption(coupon.getId(), "user-1");

        assertThrows(DataIntegrityViolationException.class,
                () -> saveRedemption(coupon.getId(), "user-1"));
    }

    @Test
    void shouldAllowSameUserToRedeemDifferentCoupons() {
        Coupon coupon1 = saveCoupon("COUP1");
        Coupon coupon2 = saveCoupon("COUP2");

        assertDoesNotThrow(() -> {
            saveRedemption(coupon1.getId(), "user-1");
            saveRedemption(coupon2.getId(), "user-1");
        });
    }

    @Test
    void shouldAllowDifferentUsersToRedeemSameCoupon() {
        Coupon coupon = saveCoupon("SHARED");

        assertDoesNotThrow(() -> {
            saveRedemption(coupon.getId(), "user-A");
            saveRedemption(coupon.getId(), "user-B");
        });
    }
}


