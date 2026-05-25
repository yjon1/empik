package ab.empik.coupon.mapper;

import ab.empik.coupon.dto.CouponResponse;
import ab.empik.coupon.model.Coupon;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CouponMapper {

    CouponResponse mapToResponse(Coupon coupon);
}
