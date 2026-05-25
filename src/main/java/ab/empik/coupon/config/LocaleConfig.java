package ab.empik.coupon.config;

import ab.empik.coupon.controller.ClientIpResolver;
import ab.empik.coupon.service.GeoIpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;

import java.util.Locale;

@Slf4j
@Configuration
public class LocaleConfig {

    @Bean
    public LocaleResolver localeResolver(ClientIpResolver clientIpResolver, GeoIpService geoIpService) {
        return new LocaleResolver() {
            @Override
            public Locale resolveLocale(HttpServletRequest request) {
                try {
                    String ip = clientIpResolver.resolve(request);
                    String country = geoIpService.resolveCountry(ip);
                    if (country != null) {
                        String countryUpper = country.toUpperCase(Locale.ROOT);
                        if ("PL".equals(countryUpper)) {
                            return Locale.forLanguageTag("pl");
                        } else if ("IT".equals(countryUpper)) {
                            return Locale.forLanguageTag("it");
                        }
                    }
                } catch (Exception e) {
                    log.warn("Failed to resolve country for locale, falling back to English: {}", e.getMessage());
                }
                return Locale.ENGLISH;
            }

            @Override
            public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
                throw new UnsupportedOperationException("Cannot change GeoIP-based locale");
            }
        };
    }
}



