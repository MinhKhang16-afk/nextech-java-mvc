package vn.nextech.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.PromotionCampaign;
import vn.nextech.model.PromotionDiscount;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class PromotionService {
    private final JdbcTemplate jdbc;

    public PromotionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<PromotionCampaign> all() {
        return jdbc.query("""
            SELECT * FROM ma_khuyen_mai
            ORDER BY created_at DESC, ma_khuyen_mai_id DESC
            """, (rs, row) -> new PromotionCampaign(
                rs.getLong("ma_khuyen_mai_id"), rs.getString("ma_code"),
                rs.getString("ten_chien_dich"), rs.getString("loai_giam"),
                rs.getLong("gia_tri_giam"), rs.getLong("don_hang_toi_thieu"),
                rs.getLong("giam_toi_da"), rs.getTimestamp("bat_dau").toLocalDateTime(),
                rs.getTimestamp("ket_thuc").toLocalDateTime(),
                (Integer) rs.getObject("gioi_han_su_dung"),
                rs.getInt("so_lan_da_dung"), rs.getInt("gioi_han_moi_khach"),
                rs.getBoolean("trang_thai")
            ));
    }

    public void create(String rawCode, String rawName, String discountType,
                       long discountValue, long minimumOrder, long maximumDiscount,
                       LocalDateTime startsAt, LocalDateTime endsAt,
                       Integer usageLimit, int perCustomerLimit) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(java.util.Locale.ROOT);
        String name = rawName == null ? "" : rawName.trim();
        if (!code.matches("[A-Z0-9_-]{3,40}"))
            throw new IllegalArgumentException("Mã khuyến mãi phải có 3–40 ký tự chữ in hoa, số, gạch ngang hoặc gạch dưới.");
        if (name.isBlank() || name.length() > 120)
            throw new IllegalArgumentException("Tên chiến dịch không hợp lệ.");
        if (!"FIXED".equals(discountType) && !"PERCENT".equals(discountType))
            throw new IllegalArgumentException("Loại giảm giá không hợp lệ.");
        if (discountValue <= 0 || ("PERCENT".equals(discountType) && discountValue > 90))
            throw new IllegalArgumentException("Giá trị giảm phải lớn hơn 0; giảm theo phần trăm tối đa 90%.");
        if (minimumOrder < 0 || maximumDiscount < 0)
            throw new IllegalArgumentException("Điều kiện đơn hàng không hợp lệ.");
        if ("PERCENT".equals(discountType) && maximumDiscount <= 0)
            throw new IllegalArgumentException("Mã giảm theo phần trăm cần có mức giảm tối đa.");
        if (startsAt == null || endsAt == null || !startsAt.isBefore(endsAt))
            throw new IllegalArgumentException("Thời gian bắt đầu phải trước thời gian kết thúc.");
        if (usageLimit != null && usageLimit < 1)
            throw new IllegalArgumentException("Giới hạn lượt dùng phải lớn hơn 0 hoặc để trống.");
        if (perCustomerLimit < 1 || perCustomerLimit > 20)
            throw new IllegalArgumentException("Giới hạn mỗi thành viên phải từ 1 đến 20 lần.");

        jdbc.update("""
            INSERT INTO ma_khuyen_mai
            (ma_code, ten_chien_dich, loai_giam, gia_tri_giam, don_hang_toi_thieu,
             giam_toi_da, bat_dau, ket_thuc, gioi_han_su_dung, gioi_han_moi_khach, trang_thai)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)
            """, code, name, discountType, discountValue, minimumOrder,
            maximumDiscount, startsAt, endsAt, usageLimit, perCustomerLimit);
    }

    public void setActive(long id, boolean active) {
        if (id <= 0 || jdbc.update(
                "UPDATE ma_khuyen_mai SET trang_thai=? WHERE ma_khuyen_mai_id=?",
                active, id) != 1) {
            throw new IllegalArgumentException("Không tìm thấy chiến dịch khuyến mãi.");
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public PromotionDiscount quoteAndLock(String rawCode, Long accountId, long subtotal) {
        if (rawCode == null || rawCode.isBlank()) return null;
        if (accountId == null || accountId <= 0)
            throw new IllegalArgumentException("Bạn cần đăng nhập tài khoản thành viên để sử dụng mã khuyến mãi.");
        if (subtotal <= 0) throw new IllegalArgumentException("Giá trị đơn hàng không hợp lệ.");

        String code = rawCode.trim().toUpperCase(java.util.Locale.ROOT);
        var campaigns = jdbc.query("""
            SELECT * FROM ma_khuyen_mai WHERE ma_code=? FOR UPDATE
            """, (rs, row) -> new PromotionCampaign(
                rs.getLong("ma_khuyen_mai_id"), rs.getString("ma_code"),
                rs.getString("ten_chien_dich"), rs.getString("loai_giam"),
                rs.getLong("gia_tri_giam"), rs.getLong("don_hang_toi_thieu"),
                rs.getLong("giam_toi_da"), rs.getTimestamp("bat_dau").toLocalDateTime(),
                rs.getTimestamp("ket_thuc").toLocalDateTime(),
                (Integer) rs.getObject("gioi_han_su_dung"),
                rs.getInt("so_lan_da_dung"), rs.getInt("gioi_han_moi_khach"),
                rs.getBoolean("trang_thai")
            ), code);
        PromotionCampaign campaign = campaigns.stream().findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Mã khuyến mãi không tồn tại."));
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (!campaign.active() || now.isBefore(campaign.startsAt()) || now.isAfter(campaign.endsAt()))
            throw new IllegalArgumentException("Mã khuyến mãi chưa đến thời gian áp dụng hoặc đã hết hạn.");
        if (campaign.usageLimit() != null && campaign.usedCount() >= campaign.usageLimit())
            throw new IllegalArgumentException("Mã khuyến mãi đã hết lượt sử dụng.");
        if (subtotal < campaign.minimumOrder())
            throw new IllegalArgumentException("Đơn hàng chưa đạt giá trị tối thiểu để sử dụng mã.");
        Integer usedByAccount = jdbc.queryForObject("""
            SELECT COUNT(*) FROM ma_khuyen_mai_su_dung
            WHERE ma_khuyen_mai_id=? AND tai_khoan_id=?
            """, Integer.class, campaign.id(), accountId);
        if (usedByAccount != null && usedByAccount >= campaign.perCustomerLimit())
            throw new IllegalArgumentException("Bạn đã sử dụng hết lượt của mã khuyến mãi này.");

        long discount;
        if ("PERCENT".equals(campaign.discountType())) {
            discount = BigDecimal.valueOf(subtotal)
                .multiply(BigDecimal.valueOf(campaign.discountValue()))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValueExact();
            discount = Math.min(discount, campaign.maximumDiscount());
        } else {
            discount = campaign.discountValue();
        }
        discount = Math.min(subtotal, Math.max(0, discount));
        if (discount <= 0) throw new IllegalArgumentException("Mã khuyến mãi không tạo ra mức giảm hợp lệ.");
        return new PromotionDiscount(campaign.id(), campaign.code(), discount);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordUsage(PromotionDiscount discount, long orderId, long accountId) {
        int updated = jdbc.update("""
            UPDATE ma_khuyen_mai
            SET so_lan_da_dung=so_lan_da_dung+1
            WHERE ma_khuyen_mai_id=? AND trang_thai=1
              AND (gioi_han_su_dung IS NULL OR so_lan_da_dung < gioi_han_su_dung)
            """, discount.campaignId());
        if (updated != 1)
            throw new IllegalArgumentException("Mã khuyến mãi vừa hết lượt sử dụng. Vui lòng đặt hàng lại.");
        jdbc.update("""
            INSERT INTO ma_khuyen_mai_su_dung(ma_khuyen_mai_id, don_hang_id, tai_khoan_id)
            VALUES (?, ?, ?)
            """, discount.campaignId(), orderId, accountId);
    }
}
