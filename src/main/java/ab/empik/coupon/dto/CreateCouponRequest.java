package ab.empik.coupon.dto;

import jakarta.validation.constraints.*;
import lombok.Builder;

@Builder
public record CreateCouponRequest(
        @NotBlank(message = "{coupon.code.blank}")
        @Size(min = 3, max = 50, message = "{coupon.code.size}")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "{coupon.code.pattern}")
        String code,

        @NotNull(message = "{coupon.maxUses.notNull}")
        @Positive(message = "{coupon.maxUses.positive}")
        Integer maxUses,

        @NotBlank(message = "{coupon.countryCode.blank}")
        @Size(min = 2, max = 2, message = "{coupon.countryCode.size}")
        @Pattern(regexp = "^[A-Z]{2}$", message = "{coupon.countryCode.pattern}")
        String countryCode
) {
}
