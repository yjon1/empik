package ab.empik.coupon.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest
@ActiveProfiles("test")
class RemoteGeoIpServiceTest {

    @Autowired
    private GeoIpService geoIpService;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private CacheManager cacheManager;

    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        mockServer = MockRestServiceServer.bindTo(restTemplate).build();

        // Clear caches to avoid test interference
        cacheManager.getCacheNames().forEach(cacheName -> {
            var cache = cacheManager.getCache(cacheName);
            if (cache != null) cache.clear();
        });
    }

    @Test
    void shouldLoadRemoteGeoIpServiceWhenProfileIsActive() {
        assertNotNull(geoIpService);
        assertInstanceOf(RemoteGeoIpService.class, geoIpService);
    }

    @Test
    void shouldResolveCountrySuccessfully() {
        mockServer.expect(requestTo("http://ip-api.com/json/8.8.8.8"))
                .andRespond(withSuccess("{\"status\":\"success\",\"countryCode\":\"US\"}", MediaType.APPLICATION_JSON));

        String country = geoIpService.resolveCountry("8.8.8.8");
        assertEquals("US", country);
        mockServer.verify();
    }

    @Test
    void shouldReturnUnknownOnFailedStatusInGeoIpResponse() {
        mockServer.expect(requestTo("http://ip-api.com/json/8.8.8.9"))
                .andRespond(withSuccess("{\"status\":\"fail\",\"message\":\"private range\"}", MediaType.APPLICATION_JSON));

        String country = geoIpService.resolveCountry("8.8.8.9");
        assertEquals("UNKNOWN", country);
        mockServer.verify();
    }

    @Test
    void shouldReturnPlForLocalhostImmediateCheck() {
        String countryLocal = geoIpService.resolveCountry("127.0.0.1");
        assertEquals("PL", countryLocal);
    }

    @Test
    void shouldReturnUnknownOnHttpErrorDueToFallback() {
        mockServer.expect(requestTo("http://ip-api.com/json/8.8.8.10"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        String country = geoIpService.resolveCountry("8.8.8.10");
        assertEquals("UNKNOWN", country);
        mockServer.verify();
    }
}
