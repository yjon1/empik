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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouponRedemptionService {

    private final CouponJpaRepository couponJpaRepository;
    private final CouponCodeNormalizer normalizer;
    private final GeoIpService geoIpService;
    private final Clock clock;
    private final CouponRedemptionJpaRepository couponRedemptionJpaRepository;

    @Transactional
    public void redeem(RedeemCouponRequest request, String ipAddress) {
        String normalizedCode = normalizer.normalize(request.code());

        Coupon coupon = couponJpaRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new CouponNotFoundException(normalizedCode));

        String actualCountry = geoIpService.resolveCountry(ipAddress);
        if (!coupon.getCountryCode().equalsIgnoreCase(actualCountry)) {
            throw new CountryNotAllowedException(coupon.getCountryCode(), actualCountry);
        }

        if (couponJpaRepository.incrementUsageIfAvailable(coupon.getId()) == 0) {
            throw new CouponUsageLimitReachedException(normalizedCode);
        }

        try {
            CouponRedemption redemption = CouponRedemption.builder()
                    .id(UUID.randomUUID())
                    .couponId(coupon.getId())
                    .userId(request.userId())
                    .redeemedAt(clock.instant())
                    .build();
            couponRedemptionJpaRepository.saveAndFlush(redemption);
        } catch (DataIntegrityViolationException e) {
            log.warn("User {} already redeemed coupon {}", request.userId(), normalizedCode);
            throw new UserAlreadyRedeemedException(request.userId(), normalizedCode);
        }

        log.info("Coupon {} redeemed for user {}", normalizedCode, request.userId());
    }

}
