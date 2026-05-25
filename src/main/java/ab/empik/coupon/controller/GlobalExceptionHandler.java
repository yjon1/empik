package ab.empik.coupon.controller;

import ab.empik.coupon.dto.ApiErrorResponse;
import ab.empik.coupon.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final MessageSource messageSource;

    @ExceptionHandler(CouponAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleCouponAlreadyExists(CouponAlreadyExistsException ex, HttpServletRequest request) {
        log.warn("Business rule violation: {}", ex.getMessage());
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("coupon.already.exists", new Object[]{ex.getCode()}, locale);
        return build(HttpStatus.CONFLICT, translatedMessage, request.getRequestURI());
    }

    @ExceptionHandler(CouponNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCouponNotFound(CouponNotFoundException ex, HttpServletRequest request) {
        log.warn("Coupon not found: {}", ex.getMessage());
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("coupon.not.found", new Object[]{ex.getCode()}, locale);
        return build(HttpStatus.NOT_FOUND, translatedMessage, request.getRequestURI());
    }

    @ExceptionHandler(CountryNotAllowedException.class)
    public ResponseEntity<ApiErrorResponse> handleCountryNotAllowed(CountryNotAllowedException ex, HttpServletRequest request) {
        log.warn("Country not allowed: {}", ex.getMessage());
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("country.not.allowed", new Object[]{ex.getAllowedCountry(), ex.getActualCountry()}, locale);
        return build(HttpStatus.FORBIDDEN, translatedMessage, request.getRequestURI());
    }

    @ExceptionHandler(CouponUsageLimitReachedException.class)
    public ResponseEntity<ApiErrorResponse> handleCouponUsageLimit(CouponUsageLimitReachedException ex, HttpServletRequest request) {
        log.warn("Coupon usage limit reached: {}", ex.getMessage());
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("coupon.limit.reached", null, locale);
        return build(HttpStatus.CONFLICT, translatedMessage, request.getRequestURI());
    }

    @ExceptionHandler(UserAlreadyRedeemedException.class)
    public ResponseEntity<ApiErrorResponse> handleUserAlreadyRedeemed(UserAlreadyRedeemedException ex, HttpServletRequest request) {
        log.warn("User already redeemed coupon: {}", ex.getMessage());
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("user.already.redeemed", new Object[]{ex.getUserId(), ex.getCode()}, locale);
        return build(HttpStatus.CONFLICT, translatedMessage, request.getRequestURI());
    }

    @ExceptionHandler(CountryResolutionException.class)
    public ResponseEntity<ApiErrorResponse> handleCountryResolution(CountryResolutionException ex, HttpServletRequest request) {
        log.error("Internal country resolution error: {}", ex.getMessage(), ex);
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("country.resolution.error", null, locale);
        return build(HttpStatus.SERVICE_UNAVAILABLE, translatedMessage, request.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Locale locale = LocaleContextHolder.getLocale();
        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(org.springframework.validation.FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        String message = messageSource.getMessage("error.validation.prefix", new Object[]{errors}, locale);
        log.warn("Validation error: {}", message);
        return build(HttpStatus.BAD_REQUEST, message, request.getRequestURI());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("Validation error: {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected system error at endpoint {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        Locale locale = LocaleContextHolder.getLocale();
        String translatedMessage = messageSource.getMessage("error.unexpected", null, locale);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, translatedMessage, request.getRequestURI());
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message, String path) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path
        ));
    }
}
