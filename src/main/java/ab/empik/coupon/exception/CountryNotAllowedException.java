package ab.empik.coupon.exception;

import lombok.Getter;

/**
 * Exception representing an attempt to use a coupon from an unallowed country.
 */
@Getter
public class CountryNotAllowedException extends CouponBusinessException {
    private final String allowedCountry;
    private final String actualCountry;

    public CountryNotAllowedException(String allowedCountry, String actualCountry) {
        super("Coupon is allowed for country " + allowedCountry + " but request country is " + actualCountry);
        this.allowedCountry = allowedCountry;
        this.actualCountry = actualCountry;
    }
}
