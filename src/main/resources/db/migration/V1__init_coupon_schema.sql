CREATE TABLE coupons (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    max_uses INTEGER NOT NULL CHECK (max_uses > 0),
    current_uses INTEGER NOT NULL DEFAULT 0 CHECK (current_uses >= 0),
    country_code VARCHAR(2) NOT NULL
);

CREATE UNIQUE INDEX uq_coupons_code ON coupons (code);

CREATE TABLE coupon_redemptions (
    id UUID PRIMARY KEY,
    coupon_id UUID NOT NULL REFERENCES coupons(id) ON DELETE CASCADE,
    user_id VARCHAR(128) NOT NULL,
    redeemed_at TIMESTAMP NOT NULL
);

-- Uniqueness per user (a user can redeem a coupon only once)
CREATE UNIQUE INDEX uq_coupon_redemption_coupon_user ON coupon_redemptions (coupon_id, user_id);
CREATE INDEX idx_coupon_redemption_coupon_id ON coupon_redemptions (coupon_id);
