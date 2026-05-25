package ab.empik.coupon.repository;

import ab.empik.coupon.model.CouponRedemption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CouponRedemptionJpaRepository extends JpaRepository<CouponRedemption, UUID> {
}
