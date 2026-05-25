package ab.empik.coupon.config;

import com.maxmind.db.CHMCache;
import com.maxmind.geoip2.DatabaseReader;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.io.File;
import java.io.IOException;

@Configuration
@EnableConfigurationProperties(GeoIpProperties.class)
public class GeoIpConfig {

    @Bean
    @Profile("local")
    public DatabaseReader databaseReader(GeoIpProperties properties) throws IOException {
        var file = new File(properties.databasePath());
        if (!file.exists()) {
            throw new IllegalStateException("GeoIP database not found at: " + properties.databasePath());
        }
        return new DatabaseReader.Builder(file).withCache(new CHMCache()).build();
    }
}
