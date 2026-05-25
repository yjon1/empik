package ab.empik.coupon.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.geoip")
public record GeoIpProperties(String databasePath) {
}
