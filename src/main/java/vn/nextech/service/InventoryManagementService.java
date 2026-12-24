package vn.nextech.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.InventoryProduct;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class InventoryManagementService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final JdbcTemplate jdbc;

    public InventoryManagementService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<InventoryProduct> overview() {
        LocalDate firstDayThisMonth = LocalDate.now(BUSINESS_ZONE).withDayOfMonth(1);
        LocalDateTime from = firstDayThisMonth.minusMonths(1).atStartOfDay();
        LocalDateTime to = firstDayThisMonth.atStartOfDay();

        return jdbc.query("""
            SELECT p.san_pham_id, p.ma_san_pham, p.ten_san_pham, p.hinh_anh,
                   p.gia_ban, p.so_luong_ton, dm.ten_danh_muc,
                   CASE WHEN p.phan_tram_giam > 0
                     AND (p.sale_bat_dau IS NULL OR p.sale_bat_dau <= DATE_ADD(UTC_TIMESTAMP(), INTERVAL 7 HOUR))
                     AND (p.sale_ket_thuc IS NULL OR p.sale_ket_thuc >= DATE_ADD(UTC_TIMESTAMP(), INTERVAL 7 HOUR))
                     THEN p.phan_tram_giam ELSE NULL END AS sale_percent_active,
                   COALESCE(s.sold_last_month, 0) AS sold_last_month,
                   s.last_sold_at
            FROM san_pham p
            JOIN danh_muc dm ON dm.danh_muc_id=p.danh_muc_id
            LEFT JOIN (
                SELECT ct.san_pham_id,
                       SUM(ct.so_luong) AS sold_last_month,
                       MAX(dh.thoi_gian_dat) AS last_sold_at
                FROM chi_tiet_don_hang ct
                JOIN don_hang dh ON dh.don_hang_id=ct.don_hang_id
                WHERE dh.thoi_gian_dat >= ? AND dh.thoi_gian_dat < ?
                  AND dh.trang_thai <> 'DA_HUY'
                GROUP BY ct.san_pham_id
            ) s ON s.san_pham_id=p.san_pham_id
            WHERE p.trang_thai=1
            ORDER BY CASE WHEN p.so_luong_ton <= 5 THEN 0 ELSE 1 END,
                     p.so_luong_ton ASC, sold_last_month ASC, p.ten_san_pham ASC
            """, (rs, row) -> {
                int stock = rs.getInt("so_luong_ton");
                long originalPrice = rs.getLong("gia_ban");
                Number pctValue = (Number) rs.getObject("sale_percent_active");
                Integer pct = pctValue == null ? null : pctValue.intValue();
                LocalDateTime lastSold = rs.getTimestamp("last_sold_at") == null
                    ? null : rs.getTimestamp("last_sold_at").toLocalDateTime();
                return new InventoryProduct(
                    rs.getInt("san_pham_id"),
                    rs.getString("ma_san_pham"),
                    rs.getString("ten_san_pham"),
                    rs.getString("ten_danh_muc"),
                    rs.getString("hinh_anh"),
                    originalPrice,
                    stock,
                    rs.getLong("sold_last_month"),
                    lastSold,
                    pct
                );
            }, from, to);
    }

    @Transactional
    public void restock(int productId, int additionalQuantity) {
        if (productId <= 0 || additionalQuantity < 1 || additionalQuantity > 100000) {
            throw new IllegalArgumentException("Số lượng nhập thêm phải từ 1 đến 100.000.");
        }
        Integer current = jdbc.query("""
            SELECT so_luong_ton FROM san_pham
            WHERE san_pham_id=? AND trang_thai=1
            FOR UPDATE
            """, rs -> rs.next() ? rs.getInt(1) : null, productId);
        if (current == null) throw new IllegalArgumentException("Không tìm thấy sản phẩm đang kinh doanh.");
        if (current > 1_000_000 - additionalQuantity) {
            throw new IllegalArgumentException("Tồn kho sau khi nhập vượt giới hạn cho phép.");
        }
        int updated = jdbc.update("""
            UPDATE san_pham SET so_luong_ton=so_luong_ton+?
            WHERE san_pham_id=? AND trang_thai=1
            """, additionalQuantity, productId);
        if (updated != 1) throw new IllegalArgumentException("Không thể cập nhật tồn kho.");
        // Trigger trg_san_pham_ton_kho_update tự ghi lich_su_kho.
    }

    @Transactional
    public void applyDiscount(int productId, int discountPercent, int durationDays) {
        if (productId <= 0 || discountPercent < 5 || discountPercent > 60) {
            throw new IllegalArgumentException("Mức sale phải nằm trong khoảng 5–60%.");
        }
        if (durationDays < 1 || durationDays > 30) {
            throw new IllegalArgumentException("Thời hạn sale phải từ 1 đến 30 ngày.");
        }
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        LocalDateTime endsAt = now.plusDays(durationDays);
        int updated = jdbc.update("""
            UPDATE san_pham
            SET phan_tram_giam=?, sale_bat_dau=?, sale_ket_thuc=?
            WHERE san_pham_id=? AND trang_thai=1 AND gia_ban > 0
            """, discountPercent, now, endsAt, productId);
        if (updated != 1) throw new IllegalArgumentException("Không tìm thấy sản phẩm hoặc giá sản phẩm không hợp lệ.");
    }

    @Transactional
    public void clearDiscount(int productId) {
        if (jdbc.update("""
            UPDATE san_pham
            SET phan_tram_giam=NULL, sale_bat_dau=NULL, sale_ket_thuc=NULL
            WHERE san_pham_id=?
            """, productId) != 1) {
            throw new IllegalArgumentException("Không tìm thấy sản phẩm.");
        }
    }
}
