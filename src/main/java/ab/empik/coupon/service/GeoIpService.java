package ab.empik.coupon.service;

public interface GeoIpService {
    /**
     * Resolves the country code based on the provided IP address.
     *
     * @param ipAddress the IP address to verify
     * @return a 2-character country code (e.g., PL, DE)
     */
    String resolveCountry(String ipAddress);
}
