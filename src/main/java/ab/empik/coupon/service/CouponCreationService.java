package ab.empik.coupon.service;
import ab.empik.coupon.dto.CreateCouponRequest;
import ab.empik.coupon.exception.CouponAlreadyExistsException;
import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.repository.CouponJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.UUID;
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponCreationService {
    private final CouponJpaRepository couponJpaRepository;
    private final CouponCodeNormalizer normalizer;
    private final Clock clock;
    private final CouponMetricsService couponMetricsService;
    @Transactional
    public Coupon create(CreateCouponRequest request) {
        String normalizedCode = normalizer.normalize(request.code());
        String countryCode = normalizer.normalize(request.countryCode());
        if (couponJpaRepository.existsByCode(normalizedCode)) {
            throw new CouponAlreadyExistsException(normalizedCode);
        }
        Coupon coupon = Coupon.builder()
                .id(UUID.randomUUID())
                .code(normalizedCode)
                .maxUses(request.maxUses())
                .countryCode(countryCode)
                .currentUses(0)
                .createdAt(clock.instant())
                .build();
        Coupon saved = couponJpaRepository.save(coupon);
        couponMetricsService.registerUsageRatioGauge(saved);
        log.info("Coupon created: {}", saved.getCode());
        return saved;
    }
}
