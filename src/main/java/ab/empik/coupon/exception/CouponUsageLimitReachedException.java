package ab.empik.coupon.exception;

import lombok.Getter;

/**
 * Business exception indicating that the allowed usage limit for a given coupon has been exhausted.
 */
@Getter
public class CouponUsageLimitReachedException extends CouponBusinessException {
    private final String code;

    public CouponUsageLimitReachedException(String code) {
        super("Coupon usage limit reached for code: " + code);
        this.code = code;
    }
}
