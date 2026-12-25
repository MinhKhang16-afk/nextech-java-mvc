package vn.nextech.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.InventoryProduct;
import vn.nextech.model.DefectiveInventoryMovement;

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
                   p.gia_ban, p.so_luong_ton, p.so_luong_loi, dm.ten_danh_muc,
                   CASE WHEN p.phan_tram_giam > 0
                     AND (p.sale_bat_dau IS NULL OR p.sale_bat_dau <= DATE_ADD(UTC_TIMESTAMP(), INTERVAL 7 HOUR))
                     AND (p.sale_ket_thuc IS NULL OR p.sale_ket_thuc >= DATE_ADD(UTC_TIMESTAMP(), INTERVAL 7 HOUR))
                     THEN p.phan_tram_giam ELSE NULL END AS sale_percent_active,
                   COALESCE(s.sold_last_month, 0) AS sold_last_month,
                   s.last_sold_at,
                   COALESCE(w.workshop_stock, 0) AS workshop_stock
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
            LEFT JOIN (
                SELECT san_pham_id,
                       GREATEST(SUM(CASE
                         WHEN loai_bien_dong='GUI_XUONG' THEN so_luong
                         WHEN loai_bien_dong='NHAN_SAU_SUA' THEN -so_luong
                         ELSE 0 END), 0) AS workshop_stock
                FROM lich_su_kho_loi
                GROUP BY san_pham_id
            ) w ON w.san_pham_id=p.san_pham_id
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
                    rs.getInt("so_luong_loi"),
                    rs.getInt("workshop_stock"),
                    rs.getLong("sold_last_month"),
                    lastSold,
                    pct
                );
            }, from, to);
    }

    private int lockStock(int productId, String column) {
        if (!"so_luong_ton".equals(column) && !"so_luong_loi".equals(column)) {
            throw new IllegalArgumentException("Loại tồn kho không hợp lệ.");
        }
        Integer value = jdbc.query("""
            SELECT %s FROM san_pham WHERE san_pham_id=? FOR UPDATE
            """.formatted(column), rs -> rs.next() ? rs.getInt(1) : null, productId);
        if (value == null) throw new IllegalArgumentException("Không tìm thấy sản phẩm.");
        return value;
    }

    private void addDefectiveMovement(int productId, String stockType, String movementType,
                                      int quantity, int before, int after,
                                      Long returnRequestId, String note) {
        jdbc.update("""
            INSERT INTO lich_su_kho_loi
              (san_pham_id, loai_ton, loai_bien_dong, so_luong, ton_truoc, ton_sau,
               yeu_cau_id, ghi_chu)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """, productId, stockType, movementType, quantity, before, after, returnRequestId, note);
    }

    @Transactional
    public void receiveDefectiveReturn(int productId, int quantity, long returnRequestId, String note) {
        if (productId <= 0 || quantity < 1 || quantity > 100000 || returnRequestId <= 0) {
            throw new IllegalArgumentException("Thông tin nhập kho hàng lỗi không hợp lệ.");
        }
        int before = lockStock(productId, "so_luong_loi");
        if (before > 1_000_000 - quantity) {
            throw new IllegalArgumentException("Tồn kho hàng lỗi vượt giới hạn cho phép.");
        }
        int updated = jdbc.update(
            "UPDATE san_pham SET so_luong_loi=so_luong_loi+? WHERE san_pham_id=?",
            quantity, productId
        );
        if (updated != 1) throw new IllegalArgumentException("Không thể nhập hàng lỗi.");
        addDefectiveMovement(productId, "HANG_LOI", "NHAP_LOI",
            quantity, before, before + quantity, returnRequestId, cleanNote(note));
    }

    @Transactional
    public void issueExchangeReplacement(int productId, int quantity) {
        if (productId <= 0 || quantity < 1 || quantity > 100000) {
            throw new IllegalArgumentException("Số lượng hàng đổi không hợp lệ.");
        }
        int before = lockStock(productId, "so_luong_ton");
        if (before < quantity) {
            throw new IllegalArgumentException(
                "Không đủ tồn kho bán được để xuất sản phẩm thay thế. Cần "
                + quantity + ", hiện còn " + before + "."
            );
        }
        int updated = jdbc.update("""
            UPDATE san_pham SET so_luong_ton=so_luong_ton-?
            WHERE san_pham_id=? AND so_luong_ton>=?
            """, quantity, productId, quantity);
        if (updated != 1) throw new IllegalArgumentException("Không thể xuất sản phẩm thay thế.");
        // Existing product stock trigger records this saleable-stock decrease in lich_su_kho.
    }

    @Transactional
    public void sendDefectiveToWorkshop(int productId, int quantity, String note) {
        if (productId <= 0 || quantity < 1 || quantity > 100000) {
            throw new IllegalArgumentException("Số lượng gửi xưởng không hợp lệ.");
        }
        int before = lockStock(productId, "so_luong_loi");
        if (before < quantity) {
            throw new IllegalArgumentException("Số lượng hàng lỗi không đủ để gửi xưởng.");
        }
        int updated = jdbc.update("""
            UPDATE san_pham SET so_luong_loi=so_luong_loi-?
            WHERE san_pham_id=? AND so_luong_loi>=?
            """, quantity, productId, quantity);
        if (updated != 1) throw new IllegalArgumentException("Không thể chuyển hàng lỗi đến xưởng.");
        addDefectiveMovement(productId, "HANG_LOI", "GUI_XUONG",
            quantity, before, before - quantity, null, cleanNote(note));
    }

    @Transactional
    public void receiveRepairedFromWorkshop(int productId, int quantity, String note) {
        if (productId <= 0 || quantity < 1 || quantity > 100000) {
            throw new IllegalArgumentException("Số lượng hàng sửa xong không hợp lệ.");
        }
        int before = lockStock(productId, "so_luong_ton");
        Integer pendingAtWorkshop = jdbc.queryForObject("""
            SELECT GREATEST(COALESCE(SUM(CASE
                WHEN loai_bien_dong='GUI_XUONG' THEN so_luong
                WHEN loai_bien_dong='NHAN_SAU_SUA' THEN -so_luong
                ELSE 0 END), 0), 0)
            FROM lich_su_kho_loi
            WHERE san_pham_id=?
            """, Integer.class, productId);
        int availableForReceipt = pendingAtWorkshop == null ? 0 : pendingAtWorkshop;
        if (quantity > availableForReceipt) {
            throw new IllegalArgumentException(
                "Số lượng nhận lại vượt số đã gửi xưởng. Đang chờ xưởng: " + availableForReceipt + "."
            );
        }
        if (before > 1_000_000 - quantity) {
            throw new IllegalArgumentException("Tồn kho bán được vượt giới hạn cho phép.");
        }
        int updated = jdbc.update(
            "UPDATE san_pham SET so_luong_ton=so_luong_ton+? WHERE san_pham_id=?",
            quantity, productId
        );
        if (updated != 1) throw new IllegalArgumentException("Không thể nhập hàng sau sửa chữa.");
        // Existing trigger records the saleable stock increase; this ledger records factory origin.
        addDefectiveMovement(productId, "BAN_DUOC", "NHAN_SAU_SUA",
            quantity, before, before + quantity, null, cleanNote(note));
    }

    @Transactional(readOnly = true)
    public List<DefectiveInventoryMovement> defectiveMovements() {
        return jdbc.query("""
            SELECT m.*, p.ma_san_pham, p.ten_san_pham
            FROM lich_su_kho_loi m
            JOIN san_pham p ON p.san_pham_id=m.san_pham_id
            ORDER BY m.created_at DESC, m.lich_su_kho_loi_id DESC
            LIMIT 300
            """, (rs, row) -> new DefectiveInventoryMovement(
                rs.getLong("lich_su_kho_loi_id"), rs.getInt("san_pham_id"),
                rs.getString("ma_san_pham"), rs.getString("ten_san_pham"),
                rs.getString("loai_ton"), rs.getString("loai_bien_dong"),
                rs.getInt("so_luong"), rs.getInt("ton_truoc"), rs.getInt("ton_sau"),
                rs.getObject("yeu_cau_id") == null ? null : rs.getLong("yeu_cau_id"),
                rs.getString("ghi_chu"), rs.getTimestamp("created_at").toLocalDateTime()
            ));
    }

    private String cleanNote(String note) {
        if (note == null || note.isBlank()) return null;
        String value = note.trim();
        return value.length() <= 500 ? value : value.substring(0, 500);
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
            WHERE san_pham_id=? AND trang_thai=1
              AND gia_ban > 0 AND so_luong_ton > 5
            """, discountPercent, now, endsAt, productId);
        if (updated != 1) throw new IllegalArgumentException("Không tìm thấy sản phẩm, giá không hợp lệ hoặc tồn kho không còn trên 5.");
    }

    /**
     * Applies each AI-proposed percentage in one transaction.
     * The whole operation rolls back if any selected product is no longer eligible.
     */
    @Transactional
    public int applyDiscounts(java.util.Map<Integer, Integer> discounts, int durationDays) {
        if (discounts == null || discounts.isEmpty()) {
            throw new IllegalArgumentException("Hãy chọn ít nhất một sản phẩm để sale đồng loạt.");
        }
        if (discounts.size() > 100) {
            throw new IllegalArgumentException("Mỗi lần chỉ áp dụng sale tối đa 100 sản phẩm.");
        }
        if (durationDays < 1 || durationDays > 30) {
            throw new IllegalArgumentException("Thời hạn sale phải từ 1 đến 30 ngày.");
        }

        for (var entry : discounts.entrySet()) {
            if (entry.getKey() == null || entry.getKey() <= 0
                    || entry.getValue() == null
                    || entry.getValue() < 5 || entry.getValue() > 60) {
                throw new IllegalArgumentException("Danh sách tỷ lệ sale không hợp lệ.");
            }
        }

        String placeholders = java.util.Collections.nCopies(discounts.size(), "?")
            .stream().collect(java.util.stream.Collectors.joining(","));
        String lockSql = """
            SELECT san_pham_id FROM san_pham
            WHERE san_pham_id IN (%s)
              AND trang_thai=1 AND gia_ban > 0 AND so_luong_ton > 5
            FOR UPDATE
            """.formatted(placeholders);
        List<Integer> eligibleIds = jdbc.query(
            lockSql,
            (rs, row) -> rs.getInt("san_pham_id"),
            discounts.keySet().toArray()
        );
        if (eligibleIds.size() != discounts.size()) {
            throw new IllegalArgumentException(
                "Một hoặc nhiều sản phẩm không còn đủ điều kiện sale (đã ẩn, hết giá hoặc tồn kho không quá 5). Không sản phẩm nào bị thay đổi."
            );
        }

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        LocalDateTime endsAt = now.plusDays(durationDays);
        for (var entry : discounts.entrySet()) {
            int updated = jdbc.update("""
                UPDATE san_pham
                SET phan_tram_giam=?, sale_bat_dau=?, sale_ket_thuc=?
                WHERE san_pham_id=? AND trang_thai=1
                  AND gia_ban > 0 AND so_luong_ton > 5
                """, entry.getValue(), now, endsAt, entry.getKey());
            if (updated != 1) {
                throw new IllegalArgumentException(
                    "Không thể áp dụng sale đồng loạt. Giao dịch đã được hoàn tác."
                );
            }
        }
        return discounts.size();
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
