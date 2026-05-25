package ab.empik.coupon.exception;

import lombok.Getter;

/**
 * Single-use rule violation exception - thrown when it is detected that the specified user has already redeemed the given coupon.
 */
@Getter
public class UserAlreadyRedeemedException extends CouponBusinessException {
    private final String userId;
    private final String code;

    public UserAlreadyRedeemedException(String userId, String code) {
        super("User " + userId + " already redeemed coupon " + code);
        this.userId = userId;
        this.code = code;
    }
}
