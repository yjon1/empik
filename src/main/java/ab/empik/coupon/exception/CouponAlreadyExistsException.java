package ab.empik.coupon.exception;

import lombok.Getter;

/**
 * Exception thrown when attempting to create a coupon with a code that already exists in the system.
 */
@Getter
public class CouponAlreadyExistsException extends CouponBusinessException {
    private final String code;

    public CouponAlreadyExistsException(String code) {
        super("Coupon already exists for code: " + code);
        this.code = code;
    }
}
