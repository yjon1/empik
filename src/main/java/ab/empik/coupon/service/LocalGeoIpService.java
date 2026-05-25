package ab.empik.coupon.service;

import ab.empik.coupon.exception.CountryResolutionException;
import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.exception.AddressNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.net.InetAddress;

@Service
@RequiredArgsConstructor
@Profile("local")
public class LocalGeoIpService implements GeoIpService {

    private final DatabaseReader databaseReader;

    /**
     * Resolves the country code based on the provided IP address.
     * Uses @Cacheable, so queries for the same IP address do not repeatedly hit the MaxMind database
     * during the application's lifecycle.
     * Automatically handles local addresses (127.0.0.1) by assigning "PL" to facilitate local testing
     * (bypasses querying the GeoIP database).
     *
     * @param ipAddress the IP address to verify
     * @return a 2-character country code (e.g., PL, DE)
     */
    @Override
    @Cacheable("geoip")
    public String resolveCountry(String ipAddress) {
        if ("127.0.0.1".equals(ipAddress) || "0:0:0:0:0:0:0:1".equals(ipAddress) || "localhost".equalsIgnoreCase(ipAddress)) {
            return "PL";
        }

        try {
            var response = databaseReader.country(InetAddress.getByName(ipAddress));
            var iso = response.getCountry().getIsoCode();
            if (iso == null || iso.isBlank()) {
                throw new CountryResolutionException("Cannot resolve country for IP: " + ipAddress);
            }
            return iso;
        } catch (AddressNotFoundException ex) {
            return "UNKNOWN";
        } catch (Exception ex) {
            throw new CountryResolutionException("Cannot resolve country for IP: " + ipAddress, ex);
        }
    }
}


