package ab.empik.coupon.exception;

/**
 * Exception representing a technical or logical failure during IP country resolution (e.g. issues with MaxMind database).
 */
public class CountryResolutionException extends RuntimeException {
    public CountryResolutionException(String message) {
        super(message);
    }

    public CountryResolutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
