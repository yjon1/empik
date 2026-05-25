package ab.empik.coupon.service;
import ab.empik.coupon.dto.CreateCouponRequest;
import ab.empik.coupon.exception.CouponAlreadyExistsException;
import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.repository.CouponJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.Clock;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;
@ExtendWith(MockitoExtension.class)
class CouponCreationServiceTest {
    @Mock private CouponJpaRepository couponJpaRepository;
    @Mock private CouponCodeNormalizer normalizer;
    @Mock private Clock clock;
    @Mock private CouponMetricsService couponMetricsService;
    private CouponCreationService service;
    @BeforeEach
    void setUp() {
        service = new CouponCreationService(couponJpaRepository, normalizer, clock, couponMetricsService);
    }
    @Test
    void shouldCreateCouponSuccessfully() {
        when(normalizer.normalize("SUMMER")).thenReturn("SUMMER");
        when(normalizer.normalize("PL")).thenReturn("PL");
        when(couponJpaRepository.existsByCode("SUMMER")).thenReturn(false);
        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T00:00:00Z"));
        when(couponJpaRepository.save(any(Coupon.class))).thenAnswer(inv -> inv.getArgument(0));
        Coupon result = service.create(new CreateCouponRequest("SUMMER", 10, "PL"));
        assertNotNull(result.getId());
        assertEquals("SUMMER", result.getCode());
        assertEquals(10, result.getMaxUses());
        assertEquals("PL", result.getCountryCode());
        assertEquals(0, result.getCurrentUses());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), result.getCreatedAt());
        verify(couponMetricsService).registerUsageRatioGauge(result);
    }
    @Test
    void shouldThrowCouponAlreadyExistsExceptionWhenCodeAlreadyExists() {
        when(normalizer.normalize("SUMMER")).thenReturn("SUMMER");
        when(normalizer.normalize("PL")).thenReturn("PL");
        when(couponJpaRepository.existsByCode("SUMMER")).thenReturn(true);
        CouponAlreadyExistsException ex = assertThrows(CouponAlreadyExistsException.class,
                () -> service.create(new CreateCouponRequest("SUMMER", 10, "PL")));
        assertEquals("SUMMER", ex.getCode());
        verify(couponJpaRepository, never()).save(any());
        verifyNoInteractions(couponMetricsService);
    }
    @Test
    void shouldNormalizeCodeAndCountryCodeBeforeSaving() {
        when(normalizer.normalize("summer")).thenReturn("SUMMER");
        when(normalizer.normalize("pl")).thenReturn("PL");
        when(couponJpaRepository.existsByCode("SUMMER")).thenReturn(false);
        when(clock.instant()).thenReturn(Instant.now());
        when(couponJpaRepository.save(any(Coupon.class))).thenAnswer(inv -> inv.getArgument(0));
        service.create(new CreateCouponRequest("summer", 5, "pl"));
        verify(couponJpaRepository).save(argThat(c ->
                "SUMMER".equals(c.getCode()) && "PL".equals(c.getCountryCode())));
    }
    @Test
    void shouldAssignRandomUuidOnCreation() {
        when(normalizer.normalize(any())).thenReturn("CODE");
        when(couponJpaRepository.existsByCode(any())).thenReturn(false);
        when(clock.instant()).thenReturn(Instant.now());
        when(couponJpaRepository.save(any(Coupon.class))).thenAnswer(inv -> inv.getArgument(0));
        Coupon first = service.create(new CreateCouponRequest("CODE", 1, "CODE"));
        Coupon second = service.create(new CreateCouponRequest("CODE", 1, "CODE"));
        assertNotEquals(first.getId(), second.getId());
    }
    @Test
    void shouldSetCurrentUsesToZeroOnCreation() {
        when(normalizer.normalize(any())).thenReturn("CODE");
        when(couponJpaRepository.existsByCode(any())).thenReturn(false);
        when(clock.instant()).thenReturn(Instant.now());
        when(couponJpaRepository.save(any(Coupon.class))).thenAnswer(inv -> inv.getArgument(0));
        Coupon result = service.create(new CreateCouponRequest("CODE", 10, "PL"));
        assertEquals(0, result.getCurrentUses());
    }
}
