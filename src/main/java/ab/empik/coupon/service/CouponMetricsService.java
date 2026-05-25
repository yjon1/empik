package ab.empik.coupon.service;
import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.repository.CouponJpaRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
/**
 * Registers and maintains Prometheus metrics for coupon monitoring.
 *
 * <p>Exposed metrics:
 * <ul>
 *   <li>{@code coupon_total{status="active"}}    — coupons with remaining uses</li>
 *   <li>{@code coupon_total{status="exhausted"}} — coupons with no remaining uses</li>
 *   <li>{@code coupon_usage_ratio{code="..."}}   — currentUses / maxUses per coupon (0.0–1.0)</li>
 * </ul>
 *
 * <p>All gauge values are evaluated lazily on each Prometheus scrape — no caching, always fresh.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponMetricsService {
    private final MeterRegistry meterRegistry;
    private final CouponJpaRepository couponJpaRepository;
    private final Set<String> registeredCodes = ConcurrentHashMap.newKeySet();
    @PostConstruct
    public void initGlobalGauges() {
        Gauge.builder("coupon_total", couponJpaRepository, CouponJpaRepository::countActive)
                .tag("status", "active")
                .description("Number of coupons with remaining uses available")
                .register(meterRegistry);
        Gauge.builder("coupon_total", couponJpaRepository, CouponJpaRepository::countExhausted)
                .tag("status", "exhausted")
                .description("Number of coupons whose usage limit has been fully reached")
                .register(meterRegistry);
        long count = couponJpaRepository.findAll().stream()
                .peek(this::registerUsageRatioGauge)
                .count();
        log.info("Prometheus: initialized usage ratio gauges for {} existing coupons", count);
    }
    /**
     * Registers a per-coupon usage ratio gauge.
     * Safe to call multiple times for the same coupon — subsequent calls are no-ops.
     *
     * @param coupon the newly created or existing coupon to track
     */
    public void registerUsageRatioGauge(Coupon coupon) {
        String code = coupon.getCode();
        if (!registeredCodes.add(code)) {
            return;
        }
        Gauge.builder("coupon_usage_ratio", couponJpaRepository,
                        repo -> repo.findByCode(code)
                                .map(c -> c.getMaxUses() == 0
                                        ? 0.0
                                        : (double) c.getCurrentUses() / c.getMaxUses())
                                .orElse(0.0))
                .tag("code", code)
                .description("Ratio of current uses to max uses for a coupon (0.0 = unused, 1.0 = exhausted)")
                .register(meterRegistry);
        log.debug("Prometheus: registered usage ratio gauge for coupon '{}'", code);
    }
}
