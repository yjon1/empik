package ab.empik.coupon.service;

import ab.empik.coupon.dto.RedeemCouponRequest;
import ab.empik.coupon.exception.CountryNotAllowedException;
import ab.empik.coupon.exception.CouponNotFoundException;
import ab.empik.coupon.exception.CouponUsageLimitReachedException;
import ab.empik.coupon.exception.UserAlreadyRedeemedException;
import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.model.CouponRedemption;
import ab.empik.coupon.repository.CouponJpaRepository;
import ab.empik.coupon.repository.CouponRedemptionJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CouponRedemptionServiceTest {

    @Mock private CouponJpaRepository couponJpaRepository;
    @Mock private CouponCodeNormalizer normalizer;
    @Mock private GeoIpService geoIpService;
    @Mock private Clock clock;
    @Mock private CouponRedemptionJpaRepository couponRedemptionJpaRepository;

    private CouponRedemptionService service;

    private static final String CODE = "SUMMER";
    private static final String USER_ID = "user-1";
    private static final String IP = "1.2.3.4";

    @BeforeEach
    void setUp() {
        service = new CouponRedemptionService(
                couponJpaRepository, normalizer, geoIpService, clock, couponRedemptionJpaRepository);
    }

    private Coupon buildCoupon() {
        return Coupon.builder()
                .id(UUID.randomUUID())
                .code(CODE)
                .maxUses(10)
                .currentUses(0)
                .countryCode("PL")
                .createdAt(Instant.now())
                .build();
    }

    private RedeemCouponRequest buildRequest() {
        return new RedeemCouponRequest(CODE, USER_ID);
    }

    private void setupHappyPath(Coupon coupon) {
        when(normalizer.normalize(CODE)).thenReturn(CODE);
        when(couponJpaRepository.findByCode(CODE)).thenReturn(Optional.of(coupon));
        when(geoIpService.resolveCountry(IP)).thenReturn("PL");
        when(couponJpaRepository.incrementUsageIfAvailable(coupon.getId())).thenReturn(1);
        when(clock.instant()).thenReturn(Instant.now());
    }

    @Test
    void shouldSuccessfullyRedeemCoupon() {
        Coupon coupon = buildCoupon();
        setupHappyPath(coupon);

        assertDoesNotThrow(() -> service.redeem(buildRequest(), IP));

        verify(couponRedemptionJpaRepository).saveAndFlush(any(CouponRedemption.class));
    }

    @Test
    void shouldThrowUserAlreadyRedeemedExceptionOnUniqueConstraintViolation() {
        Coupon coupon = buildCoupon();
        setupHappyPath(coupon);
        when(couponRedemptionJpaRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uq_coupon_redemption_coupon_user violation"));

        UserAlreadyRedeemedException ex = assertThrows(UserAlreadyRedeemedException.class,
                () -> service.redeem(buildRequest(), IP));

        assertEquals(USER_ID, ex.getUserId());
        assertEquals(CODE, ex.getCode());
    }

    @Test
    void shouldThrowCouponNotFoundExceptionWhenCouponDoesNotExist() {
        when(normalizer.normalize(CODE)).thenReturn(CODE);
        when(couponJpaRepository.findByCode(CODE)).thenReturn(Optional.empty());

        assertThrows(CouponNotFoundException.class,
                () -> service.redeem(buildRequest(), IP));
    }

    @Test
    void shouldThrowCountryNotAllowedExceptionWhenCountryDoesNotMatch() {
        Coupon coupon = buildCoupon(); // countryCode = "PL"
        when(normalizer.normalize(CODE)).thenReturn(CODE);
        when(couponJpaRepository.findByCode(CODE)).thenReturn(Optional.of(coupon));
        when(geoIpService.resolveCountry(IP)).thenReturn("DE");

        assertThrows(CountryNotAllowedException.class,
                () -> service.redeem(buildRequest(), IP));
    }

    @Test
    void shouldThrowCouponUsageLimitReachedExceptionWhenLimitExceeded() {
        Coupon coupon = buildCoupon();
        when(normalizer.normalize(CODE)).thenReturn(CODE);
        when(couponJpaRepository.findByCode(CODE)).thenReturn(Optional.of(coupon));
        when(geoIpService.resolveCountry(IP)).thenReturn("PL");
        when(couponJpaRepository.incrementUsageIfAvailable(coupon.getId())).thenReturn(0);

        assertThrows(CouponUsageLimitReachedException.class,
                () -> service.redeem(buildRequest(), IP));
    }
}
