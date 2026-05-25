package ab.empik.coupon.dto;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record CouponResponse(
        UUID id,
        String code,
        Instant createdAt,
        int maxUses,
        int currentUses,
        String countryCode
) {
}
