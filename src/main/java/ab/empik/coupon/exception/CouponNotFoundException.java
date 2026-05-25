package ab.empik.coupon.exception;

import lombok.Getter;

/**
 * Exception thrown when a coupon with the specified code cannot be found in the database.
 */
@Getter
public class CouponNotFoundException extends CouponBusinessException {
    private final String code;

    public CouponNotFoundException(String code) {
        super("Coupon not found for code: " + code);
        this.code = code;
    }
}
