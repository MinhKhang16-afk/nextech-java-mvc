package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class WishlistRepository {
    private final JdbcTemplate jdbc;

    public WishlistRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean contains(long accountId, int productId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tai_khoan_yeu_thich WHERE tai_khoan_id=? AND san_pham_id=?",
            Integer.class, accountId, productId
        );
        return count != null && count > 0;
    }

    public int add(long accountId, int productId) {
        return jdbc.update(
            "INSERT IGNORE INTO tai_khoan_yeu_thich(tai_khoan_id,san_pham_id) VALUES(?,?)",
            accountId, productId
        );
    }

    public int remove(long accountId, int productId) {
        return jdbc.update(
            "DELETE FROM tai_khoan_yeu_thich WHERE tai_khoan_id=? AND san_pham_id=?",
            accountId, productId
        );
    }

    public List<Integer> findProductIds(long accountId) {
        return jdbc.query(
            "SELECT san_pham_id FROM tai_khoan_yeu_thich " +
            "WHERE tai_khoan_id=? ORDER BY created_at DESC",
            (rs, row) -> rs.getInt(1), accountId
        );
    }
}
