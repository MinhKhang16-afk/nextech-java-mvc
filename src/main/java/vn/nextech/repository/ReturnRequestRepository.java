package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.nextech.model.ReturnRequest;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class ReturnRequestRepository {
    private final JdbcTemplate jdbc;

    public ReturnRequestRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String SELECT = """
        SELECT r.*, d.ma_don_hang, p.ten_san_pham
        FROM yeu_cau_doi_tra r
        JOIN don_hang d ON d.don_hang_id=r.don_hang_id
        JOIN san_pham p ON p.san_pham_id=r.san_pham_id
        """;

    private static ReturnRequest map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        return new ReturnRequest(
            rs.getLong("yeu_cau_id"), rs.getLong("don_hang_id"), rs.getString("ma_don_hang"),
            rs.getLong("tai_khoan_id"), rs.getInt("san_pham_id"), rs.getString("ten_san_pham"),
            rs.getInt("so_luong"), rs.getString("loai_yeu_cau"), rs.getString("ly_do"),
            rs.getString("trang_thai"), rs.getString("ghi_chu_admin"),
            rs.getBoolean("da_nhap_lai_kho"),
            created == null ? null : created.toLocalDateTime(),
            updated == null ? (created == null ? null : created.toLocalDateTime()) : updated.toLocalDateTime()
        );
    }

    public List<ReturnRequest> findByOrderAndAccount(long orderId, long accountId) {
        return jdbc.query(SELECT + """
            WHERE r.don_hang_id=? AND r.tai_khoan_id=?
            ORDER BY r.created_at DESC, r.yeu_cau_id DESC
            """, ReturnRequestRepository::map, orderId, accountId);
    }

    public List<ReturnRequest> findAllAdmin() {
        return jdbc.query(SELECT + """
            ORDER BY CASE r.trang_thai
              WHEN 'CHO_DUYET' THEN 0 WHEN 'DA_DUYET' THEN 1
              WHEN 'DA_NHAN_HANG' THEN 2 ELSE 3 END,
              r.created_at DESC, r.yeu_cau_id DESC
            LIMIT 500
            """, ReturnRequestRepository::map);
    }

    public Optional<ReturnRequest> lockById(long id) {
        return jdbc.query(SELECT + " WHERE r.yeu_cau_id=? FOR UPDATE",
            ReturnRequestRepository::map, id).stream().findFirst();
    }

    public int purchasedQuantity(long orderId, int productId) {
        Integer qty = jdbc.queryForObject("""
            SELECT COALESCE(SUM(so_luong),0)
            FROM chi_tiet_don_hang WHERE don_hang_id=? AND san_pham_id=?
            """, Integer.class, orderId, productId);
        return qty == null ? 0 : qty;
    }

    public int activeRequestedQuantity(long orderId, int productId) {
        Integer qty = jdbc.queryForObject("""
            SELECT COALESCE(SUM(so_luong),0)
            FROM yeu_cau_doi_tra
            WHERE don_hang_id=? AND san_pham_id=? AND trang_thai<>'TU_CHOI'
            """, Integer.class, orderId, productId);
        return qty == null ? 0 : qty;
    }

    public long create(long orderId, long accountId, int productId,
                       int quantity, String type, String reason) {
        jdbc.update("""
            INSERT INTO yeu_cau_doi_tra
            (don_hang_id, tai_khoan_id, san_pham_id, so_luong, loai_yeu_cau, ly_do)
            VALUES (?, ?, ?, ?, ?, ?)
            """, orderId, accountId, productId, quantity, type, reason.trim());
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    public void updateStatus(long id, String status, String note, boolean restocked) {
        jdbc.update("""
            UPDATE yeu_cau_doi_tra
            SET trang_thai=?, ghi_chu_admin=?, da_nhap_lai_kho=?, updated_at=CURRENT_TIMESTAMP
            WHERE yeu_cau_id=?
            """, status, note, restocked, id);
    }

    public void restockProduct(int productId, int quantity) {
        int updated = jdbc.update("""
            UPDATE san_pham SET so_luong_ton=so_luong_ton+?
            WHERE san_pham_id=? AND so_luong_ton <= 1000000-?
            """, quantity, productId, quantity);
        if (updated != 1)
            throw new IllegalArgumentException("Không thể nhập lại số lượng này vào kho.");
    }
}
