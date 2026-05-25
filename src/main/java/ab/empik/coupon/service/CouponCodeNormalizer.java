package ab.empik.coupon.service;
import org.springframework.stereotype.Component;
import java.util.Locale;
@Component
public class CouponCodeNormalizer {
    public String normalize(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Code cannot be empty");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
