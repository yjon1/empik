package ab.empik.coupon.exception;

/**
 * Base class for all domain business exceptions within the coupon management system.
 */
public class CouponBusinessException extends RuntimeException {
    protected CouponBusinessException(String message) {
        super(message);
    }

    protected CouponBusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
