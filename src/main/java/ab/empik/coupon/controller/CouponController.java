package ab.empik.coupon.controller;

import ab.empik.coupon.dto.ApiErrorResponse;
import ab.empik.coupon.dto.CouponResponse;
import ab.empik.coupon.dto.CreateCouponRequest;
import ab.empik.coupon.dto.RedeemCouponRequest;
import ab.empik.coupon.mapper.CouponMapper;
import ab.empik.coupon.service.CouponCreationService;
import ab.empik.coupon.service.CouponRedemptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/coupons")
@RequiredArgsConstructor
@Tag(name = "Coupons", description = "Discount coupon management")
public class CouponController {

    private final CouponRedemptionService couponRedemptionService;
    private final CouponCreationService couponCreationService;
    private final ClientIpResolver clientIpResolver;
    private final CouponMapper couponMapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new coupon", description = "Saves a new coupon with its usage limit and designated country.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Coupon created successfully",
                    content = @Content(schema = @Schema(implementation = CouponResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input data (e.g., negative usage limit, incorrect country code)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "A coupon with the given code already exists",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public CouponResponse createCoupon(@Validated @RequestBody CreateCouponRequest request) {
        return couponMapper.mapToResponse(couponCreationService.create(request));
    }

    @PostMapping("/redeem")
    @Operation(summary = "Redeem a coupon", description = "Redeems the given coupon for the specified user, limited by country of origin (IP) and usage limits.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Coupon redeemed successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request data or an error with IP geolocation",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "The coupon's country does not match the request's IP location",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "A coupon with the given code does not exist",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "The coupon's usage limit has been reached OR the user has already redeemed this coupon",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public void redeemCoupon(@Validated @RequestBody RedeemCouponRequest request, HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolve(httpRequest);
        couponRedemptionService.redeem(request, clientIp);
    }
}
