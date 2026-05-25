package ab.empik.coupon.repository;
import ab.empik.coupon.model.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;
public interface CouponJpaRepository extends JpaRepository<Coupon, UUID> {
    boolean existsByCode(String code);
    Optional<Coupon> findByCode(String code);
    @Modifying
    @Query("UPDATE Coupon c SET c.currentUses = c.currentUses + 1 WHERE c.id = :id AND c.currentUses < c.maxUses")
    int incrementUsageIfAvailable(@Param("id") UUID id);
    /** Used by Prometheus metrics: counts coupons with at least one use still available. */
    @Query("SELECT COUNT(c) FROM Coupon c WHERE c.currentUses < c.maxUses")
    long countActive();
    /** Used by Prometheus metrics: counts coupons whose usage limit has been fully reached. */
    @Query("SELECT COUNT(c) FROM Coupon c WHERE c.currentUses >= c.maxUses")
    long countExhausted();
}
