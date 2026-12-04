package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.nextech.model.CustomerAddress;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class CustomerAddressRepository {
    private final JdbcTemplate jdbc;

    public CustomerAddressRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final org.springframework.jdbc.core.RowMapper<CustomerAddress> ROW = (rs, row) -> {
        Timestamp created = rs.getTimestamp("created_at");
        return new CustomerAddress(
            rs.getLong("dia_chi_id"),
            rs.getLong("tai_khoan_id"),
            rs.getString("nhan_dan"),
            rs.getString("nguoi_nhan"),
            rs.getString("so_dien_thoai"),
            rs.getString("dia_chi"),
            rs.getBoolean("mac_dinh"),
            created == null ? null : created.toLocalDateTime()
        );
    };

    public List<CustomerAddress> findByAccount(long accountId) {
        return jdbc.query(
            "SELECT * FROM tai_khoan_dia_chi WHERE tai_khoan_id=? " +
            "ORDER BY mac_dinh DESC, created_at DESC, dia_chi_id DESC",
            ROW, accountId
        );
    }

    public Optional<CustomerAddress> findOwned(long addressId, long accountId) {
        return jdbc.query(
            "SELECT * FROM tai_khoan_dia_chi WHERE dia_chi_id=? AND tai_khoan_id=?",
            ROW, addressId, accountId
        ).stream().findFirst();
    }

    public int countByAccount(long accountId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tai_khoan_dia_chi WHERE tai_khoan_id=?",
            Integer.class, accountId
        );
        return count == null ? 0 : count;
    }

    public void clearDefault(long accountId) {
        jdbc.update(
            "UPDATE tai_khoan_dia_chi SET mac_dinh=0 WHERE tai_khoan_id=?",
            accountId
        );
    }

    public long insert(long accountId, String label, String recipientName,
                       String phone, String address, boolean defaultAddress) {
        org.springframework.jdbc.support.GeneratedKeyHolder holder =
            new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            java.sql.PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO tai_khoan_dia_chi " +
                "(tai_khoan_id,nhan_dan,nguoi_nhan,so_dien_thoai,dia_chi,mac_dinh) " +
                "VALUES(?,?,?,?,?,?)",
                java.sql.Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, accountId);
            ps.setString(2, label);
            ps.setString(3, recipientName);
            ps.setString(4, phone);
            ps.setString(5, address);
            ps.setBoolean(6, defaultAddress);
            return ps;
        }, holder);
        Number key = holder.getKey();
        if (key == null) throw new IllegalStateException("Không lấy được mã địa chỉ vừa tạo.");
        return key.longValue();
    }

    public int setDefault(long addressId, long accountId) {
        return jdbc.update(
            "UPDATE tai_khoan_dia_chi SET mac_dinh=1 " +
            "WHERE dia_chi_id=? AND tai_khoan_id=?",
            addressId, accountId
        );
    }

    public int deleteOwned(long addressId, long accountId) {
        return jdbc.update(
            "DELETE FROM tai_khoan_dia_chi WHERE dia_chi_id=? AND tai_khoan_id=?",
            addressId, accountId
        );
    }

    public Optional<Long> firstAddressId(long accountId) {
        return jdbc.query(
            "SELECT dia_chi_id FROM tai_khoan_dia_chi WHERE tai_khoan_id=? " +
            "ORDER BY created_at, dia_chi_id LIMIT 1",
            (rs, row) -> rs.getLong(1), accountId
        ).stream().findFirst();
    }
}
