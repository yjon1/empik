package ab.empik.coupon.service;

import ab.empik.coupon.exception.CountryResolutionException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Profile("!local")
public class RemoteGeoIpService implements GeoIpService {

    private final RestTemplate restTemplate;

    @Value("${app.geoip.remote.url:http://ip-api.com/json/{ip}}")
    private String remoteUrl;

    @Override
    @Cacheable("geoip")
    @CircuitBreaker(name = "geoipService", fallbackMethod = "fallbackResolveCountry")
    @Retry(name = "geoipService")
    public String resolveCountry(String ipAddress) {
        if ("127.0.0.1".equals(ipAddress) || "0:0:0:0:0:0:0:1".equals(ipAddress) || "localhost".equalsIgnoreCase(ipAddress)) {
            return "PL";
        }

        log.info("Calling remote GeoIP service for IP: {}", ipAddress);
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(remoteUrl, Map.class, ipAddress);
            if (response != null && "fail".equals(response.get("status"))) {
                return "UNKNOWN";
            }
            if (response != null && response.containsKey("countryCode")) {
                String countryCode = (String) response.get("countryCode");
                if (countryCode != null && !countryCode.isBlank()) {
                    return countryCode;
                }
            }
            throw new CountryResolutionException("Invalid response from remote GeoIP service for IP: " + ipAddress);
        } catch (CountryResolutionException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to resolve country remotely for IP: {}", ipAddress, e);
            throw new CountryResolutionException("Error calling remote GeoIP service for IP: " + ipAddress, e);
        }
    }

    public String fallbackResolveCountry(String ipAddress, Throwable throwable) {
        log.warn("Fallback triggered for IP {} due to: {}", ipAddress, throwable.getMessage());
        return "UNKNOWN";
    }
}


