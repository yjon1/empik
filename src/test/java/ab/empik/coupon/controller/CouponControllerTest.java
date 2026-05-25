package ab.empik.coupon.controller;

import ab.empik.coupon.config.LocaleConfig;
import ab.empik.coupon.dto.CreateCouponRequest;
import ab.empik.coupon.dto.RedeemCouponRequest;
import ab.empik.coupon.exception.CouponAlreadyExistsException;
import ab.empik.coupon.mapper.CouponMapperImpl;
import ab.empik.coupon.model.Coupon;
import ab.empik.coupon.service.CouponCreationService;
import ab.empik.coupon.service.CouponRedemptionService;
import ab.empik.coupon.service.GeoIpService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CouponController.class)
@Import({ClientIpResolver.class, CouponMapperImpl.class, LocaleConfig.class})
class CouponControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CouponCreationService couponCreationService;

    @MockBean
    private CouponRedemptionService couponRedemptionService;


    @MockBean
    private GeoIpService geoIpService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldReturnPolishValidationMessageWhenCountryIsPl() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("WIOSNA")
                .maxUses(-5)
                .countryCode("PL")
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("PL");

        mockMvc.perform(post("/api/v1/coupons")
                        .header("X-Forwarded-For", "8.8.8.8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Błąd walidacji: Maksymalna liczba użyć musi być większa niż 0"));
    }

    @Test
    void shouldReturnItalianValidationMessageWhenCountryIsIt() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("WIOSNA")
                .maxUses(-5)
                .countryCode("PL")
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("IT");

        mockMvc.perform(post("/api/v1/coupons")
                        .header("X-Forwarded-For", "8.8.8.8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validazione fallita: Il limite massimo di utilizzi deve essere maggiore di 0"));
    }

    @Test
    void shouldReturnEnglishValidationMessageWhenCountryIsEn() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("VALID_CODE") // Corrected: valid code length
                .maxUses(-5) // Invalid value to be tested
                .countryCode("PL")
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("US");

        mockMvc.perform(post("/api/v1/coupons")
                        .header("X-Forwarded-For", "8.8.8.8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed: Max usage must be greater than 0"));
    }

    @Test
    void shouldReturnDefaultValidationMessageWhenCountryIsUnknown() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("WIOSNA")
                .maxUses(-1) // Invalid value to trigger validation
                .countryCode("PL")
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("FR"); // FR not supported, should use default messages

        mockMvc.perform(post("/api/v1/coupons")
                        .header("X-Forwarded-For", "8.8.8.8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed: Max usage must be greater than 0"));
    }

    @Test
    void shouldReturnLocalizedBusinessExceptionForItalian() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("WIOSNA")
                .maxUses(10)
                .countryCode("PL")
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("IT");
        when(couponCreationService.create(req)).thenThrow(new CouponAlreadyExistsException("WIOSNA"));

        mockMvc.perform(post("/api/v1/coupons")
                        .header("X-Forwarded-For", "8.8.8.8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Il coupon esiste già per il codice: WIOSNA"));
    }

    @Test
    void shouldReturnCreatedWhenCouponIsCreated() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("WIOSNA")
                .maxUses(10)
                .countryCode("PL")
                .build();

        var couponId = UUID.randomUUID();
        var coupon = Coupon.builder()
                .id(couponId)
                .code("WIOSNA")
                .maxUses(10)
                .countryCode("PL")
                .createdAt(Instant.now())
                .build();

        when(couponCreationService.create(req)).thenReturn(coupon);

        mockMvc.perform(post("/api/v1/coupons")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("WIOSNA"));
    }

    @Test
    void shouldRedeemCouponSuccessfully() throws Exception {
        var req = RedeemCouponRequest.builder()
                .code("WIOSNA")
                .userId("user-1")
                .build();

        mockMvc.perform(post("/api/v1/coupons/redeem")
                .header("X-Forwarded-For", "8.8.8.8")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        verify(couponRedemptionService).redeem(eq(req), anyString());
    }

    @Test
    void shouldReturnBadRequestWhenCodeIsMissing() throws Exception {
        var req = CreateCouponRequest.builder()
                .maxUses(10)
                .countryCode("PL")
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("PL");

        mockMvc.perform(post("/api/v1/coupons")
                .header("X-Forwarded-For", "8.8.8.8")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Błąd walidacji: Kod kuponu nie może być pusty"));
    }

    @Test
    void shouldReturnConflictWhenCouponAlreadyExists() throws Exception {
        var req = CreateCouponRequest.builder()
                .code("WIOSNA")
                .maxUses(10)
                .countryCode("PL")
                .build();

        when(couponCreationService.create(any(CreateCouponRequest.class))).thenThrow(new CouponAlreadyExistsException("WIOSNA"));

        mockMvc.perform(post("/api/v1/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldReturnBadRequestWhenRedeemingWithMissingData() throws Exception {
        var req = RedeemCouponRequest.builder()
                .code("WIOSNA") // Add code to pass its validation
                // userId is missing to be tested
                .build();

        when(geoIpService.resolveCountry("8.8.8.8")).thenReturn("IT");

        mockMvc.perform(post("/api/v1/coupons/redeem")
                .header("X-Forwarded-For", "8.8.8.8")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validazione fallita: L'ID utente non può essere vuoto"));
    }
}
