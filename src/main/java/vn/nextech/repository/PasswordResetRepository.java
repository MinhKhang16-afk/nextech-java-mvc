package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PasswordResetRepository {
    private final JdbcTemplate jdbc;

    public PasswordResetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countRecentRequests(long accountId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tai_khoan_password_reset " +
            "WHERE tai_khoan_id=? AND created_at >= DATE_SUB(NOW(), INTERVAL 1 HOUR)",
            Integer.class, accountId
        );
        return count == null ? 0 : count;
    }

    public void invalidateOutstanding(long accountId) {
        jdbc.update(
            "UPDATE tai_khoan_password_reset SET used_at=NOW() " +
            "WHERE tai_khoan_id=? AND used_at IS NULL",
            accountId
        );
    }

    public void insert(long accountId, String tokenHash) {
        jdbc.update(
            "INSERT INTO tai_khoan_password_reset(tai_khoan_id,token_hash,expires_at) " +
            "VALUES(?,?,DATE_ADD(NOW(), INTERVAL 30 MINUTE))",
            accountId, tokenHash
        );
    }

    public int consumeAndUpdatePassword(String tokenHash, String passwordHash) {
        // First consume exactly one valid token by updating only the reset-token table.
        // Keeping this as a single-table UPDATE makes the JDBC row count deterministic.
        int consumed = jdbc.update(
            "UPDATE tai_khoan_password_reset t " +
            "SET used_at=NOW() " +
            "WHERE t.token_hash=? AND t.used_at IS NULL AND t.expires_at>NOW() " +
            "AND EXISTS (SELECT 1 FROM tai_khoan tk " +
            "            WHERE tk.tai_khoan_id=t.tai_khoan_id AND tk.trang_thai=1)",
            tokenHash
        );
        if (consumed != 1) {
            return 0;
        }

        // Then update the account password. The service invokes this method inside
        // a transaction, so a failure here rolls back token consumption as well.
        int passwordUpdated = jdbc.update(
            "UPDATE tai_khoan tk " +
            "SET mat_khau_hash=? " +
            "WHERE tk.trang_thai=1 AND EXISTS (" +
            "  SELECT 1 FROM tai_khoan_password_reset t " +
            "  WHERE t.tai_khoan_id=tk.tai_khoan_id AND t.token_hash=? AND t.used_at IS NOT NULL" +
            ")",

            passwordHash, tokenHash
        );
        if (passwordUpdated != 1) {
            throw new IllegalStateException("Không thể cập nhật mật khẩu cho token đặt lại hợp lệ.");
        }
        return 1;
    }
}
