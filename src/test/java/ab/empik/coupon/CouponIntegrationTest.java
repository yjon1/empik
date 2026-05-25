package ab.empik.coupon;

import ab.empik.coupon.dto.CouponResponse;
import ab.empik.coupon.dto.CreateCouponRequest;
import ab.empik.coupon.dto.RedeemCouponRequest;
import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.repository.CouponJpaRepository;
import ab.empik.coupon.repository.CouponRedemptionJpaRepository;
import ab.empik.coupon.service.GeoIpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Integration tests covering end-to-end HTTP flows using a full Spring context and an in-memory H2 database.
 * GeoIpService is mocked to avoid external HTTP calls.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CouponIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private CouponJpaRepository couponJpaRepository;
    @Autowired private CouponRedemptionJpaRepository couponRedemptionJpaRepository;

    @MockBean private GeoIpService geoIpService;

    private static final String CLIENT_IP = "1.2.3.4";
    private static final String COUNTRY    = "PL";

    @BeforeEach
    void cleanDatabase() {
        couponRedemptionJpaRepository.deleteAll();
        couponJpaRepository.deleteAll();
    }

    // ─────────────────── POST /api/v1/coupons ────────────────────────

    @Test
    void shouldCreateCouponAndReturn201() {
        CreateCouponRequest req = new CreateCouponRequest("INTTEST", 5, "PL");

        ResponseEntity<CouponResponse> response = restTemplate.postForEntity(
                "/api/v1/coupons", req, CouponResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("INTTEST");
        assertThat(response.getBody().maxUses()).isEqualTo(5);
        assertThat(response.getBody().currentUses()).isEqualTo(0);
        assertThat(couponJpaRepository.existsByCode("INTTEST")).isTrue();
    }

    @Test
    void shouldReturn409WhenCreatingDuplicateCoupon() {
        CreateCouponRequest req = new CreateCouponRequest("DUPLICATE", 3, "PL");
        restTemplate.postForEntity("/api/v1/coupons", req, Void.class);

        ResponseEntity<Void> second = restTemplate.postForEntity("/api/v1/coupons", req, Void.class);

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldReturn400WhenCreatingCouponWithInvalidData() {
        // Invalid: maxUses = -1, countryCode = "INVALID"
        CreateCouponRequest req = new CreateCouponRequest("OK", -1, "XX");

        ResponseEntity<Void> response = restTemplate.postForEntity("/api/v1/coupons", req, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ───────────────── POST /api/v1/coupons/redeem ───────────────────

    @Test
    void shouldRedeemCouponAndReturn200() {
        saveCoupon("REDEEM1", 3, COUNTRY);
        when(geoIpService.resolveCountry(CLIENT_IP)).thenReturn(COUNTRY);

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("X-Forwarded-For", CLIENT_IP);
        org.springframework.http.HttpEntity<RedeemCouponRequest> entity =
                new org.springframework.http.HttpEntity<>(new RedeemCouponRequest("REDEEM1", "user-1"), headers);

        ResponseEntity<Void> resp = restTemplate.postForEntity("/api/v1/coupons/redeem", entity, Void.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldReturn409WhenSameUserRedeemsTheSameCouponTwice() {
        saveCoupon("ONCE-ONLY", 5, COUNTRY);
        when(geoIpService.resolveCountry(CLIENT_IP)).thenReturn(COUNTRY);

        RedeemCouponRequest req = new RedeemCouponRequest("ONCE-ONLY", "user-dup");
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("X-Forwarded-For", CLIENT_IP);
        org.springframework.http.HttpEntity<RedeemCouponRequest> entity = new org.springframework.http.HttpEntity<>(req, headers);

        restTemplate.postForEntity("/api/v1/coupons/redeem", entity, Void.class); // first
        ResponseEntity<Void> second = restTemplate.postForEntity("/api/v1/coupons/redeem", entity, Void.class);

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldReturn409WhenUsageLimitIsExhausted() {
        saveCoupon("LIMITED", 1, COUNTRY); // maxUses = 1
        when(geoIpService.resolveCountry(CLIENT_IP)).thenReturn(COUNTRY);

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("X-Forwarded-For", CLIENT_IP);

        org.springframework.http.HttpEntity<RedeemCouponRequest> first =
                new org.springframework.http.HttpEntity<>(new RedeemCouponRequest("LIMITED", "user-A"), headers);
        org.springframework.http.HttpEntity<RedeemCouponRequest> second =
                new org.springframework.http.HttpEntity<>(new RedeemCouponRequest("LIMITED", "user-B"), headers);

        restTemplate.postForEntity("/api/v1/coupons/redeem", first, Void.class);
        ResponseEntity<Void> response = restTemplate.postForEntity("/api/v1/coupons/redeem", second, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldReturn403WhenCountryDoesNotMatchCoupon() {
        saveCoupon("PL-ONLY", 5, "PL");
        when(geoIpService.resolveCountry(CLIENT_IP)).thenReturn("DE"); // wrong country

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("X-Forwarded-For", CLIENT_IP);
        org.springframework.http.HttpEntity<RedeemCouponRequest> entity =
                new org.springframework.http.HttpEntity<>(new RedeemCouponRequest("PL-ONLY", "user-1"), headers);

        ResponseEntity<Void> response = restTemplate.postForEntity("/api/v1/coupons/redeem", entity, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldReturn404WhenRedeemingNonExistentCoupon() {
        when(geoIpService.resolveCountry(CLIENT_IP)).thenReturn(COUNTRY);

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("X-Forwarded-For", CLIENT_IP);
        org.springframework.http.HttpEntity<RedeemCouponRequest> entity =
                new org.springframework.http.HttpEntity<>(new RedeemCouponRequest("GHOST", "user-1"), headers);

        ResponseEntity<Void> response = restTemplate.postForEntity("/api/v1/coupons/redeem", entity, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ─────────────────────── full happy path ─────────────────────────

    @Test
    void fullFlow_createAndRedeemCoupon() {
        when(geoIpService.resolveCountry(CLIENT_IP)).thenReturn(COUNTRY);

        // 1. Create
        ResponseEntity<CouponResponse> created = restTemplate.postForEntity(
                "/api/v1/coupons", new CreateCouponRequest("FULLFLOW", 3, "PL"), CouponResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().code()).isEqualTo("FULLFLOW");

        // 2. Redeem
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("X-Forwarded-For", CLIENT_IP);
        org.springframework.http.HttpEntity<RedeemCouponRequest> redeemEntity =
                new org.springframework.http.HttpEntity<>(new RedeemCouponRequest("FULLFLOW", "user-flow"), headers);
        ResponseEntity<Void> redeemed = restTemplate.postForEntity("/api/v1/coupons/redeem", redeemEntity, Void.class);
        assertThat(redeemed.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 3. Verify currentUses incremented in DB
        Coupon coupon = couponJpaRepository.findByCode("FULLFLOW").orElseThrow();
        assertThat(coupon.getCurrentUses()).isEqualTo(1);
    }

    // ─────────────────────────── helpers ─────────────────────────────

    private void saveCoupon(String code, int maxUses, String countryCode) {
        couponJpaRepository.saveAndFlush(Coupon.builder()
                .id(UUID.randomUUID())
                .code(code)
                .maxUses(maxUses)
                .currentUses(0)
                .countryCode(countryCode)
                .createdAt(Instant.now())
                .build());
    }
}



