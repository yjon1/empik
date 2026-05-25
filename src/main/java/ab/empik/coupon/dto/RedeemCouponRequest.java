package ab.empik.coupon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record RedeemCouponRequest(
        @NotBlank(message = "{coupon.code.blank}")
        String code,

        @NotBlank(message = "{redeem.userId.blank}")
        @Size(max = 100, message = "{redeem.userId.size}")
        String userId
) {
}
