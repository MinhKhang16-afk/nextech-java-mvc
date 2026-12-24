package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.nextech.model.CustomerAccount;
import vn.nextech.model.BirthdayMember;

import java.sql.Date;
import java.util.List;
import java.util.Optional;

@Repository
public class CustomerAccountRepository {
    private final JdbcTemplate jdbc;

    public CustomerAccountRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<CustomerAccount> findByEmail(String email) {
        List<CustomerAccount> accounts = jdbc.query(
            "SELECT tai_khoan_id, ho_ten, email, so_dien_thoai, mat_khau_hash, " +
            "trang_thai, created_at, ngay_sinh, avatar_path FROM tai_khoan WHERE email = ? LIMIT 1",
            (rs, row) -> {
                Date birthDate = rs.getDate("ngay_sinh");
                return new CustomerAccount(
                    rs.getLong("tai_khoan_id"),
                    rs.getString("ho_ten"),
                    rs.getString("email"),
                    rs.getString("so_dien_thoai"),
                    rs.getString("mat_khau_hash"),
                    rs.getBoolean("trang_thai"),
                    rs.getTimestamp("created_at").toLocalDateTime(),
                    birthDate == null ? null : birthDate.toLocalDate(),
                    rs.getString("avatar_path")
                );
            },
            email
        );
        return accounts.stream().findFirst();
    }

    public List<BirthdayMember> findBirthdayMembers(int month, int day, boolean includeLeapDayBirthdays) {
        return jdbc.query(
            "SELECT tai_khoan_id, ngay_sinh FROM tai_khoan " +
            "WHERE trang_thai=1 AND ngay_sinh IS NOT NULL AND MONTH(ngay_sinh)=? " +
            "AND (DAY(ngay_sinh)=? OR (?=1 AND MONTH(ngay_sinh)=2 AND DAY(ngay_sinh)=29))",
            (rs, row) -> new BirthdayMember(
                rs.getLong("tai_khoan_id"),
                rs.getDate("ngay_sinh").toLocalDate()
            ),
            month, day, includeLeapDayBirthdays ? 1 : 0
        );
    }

    public int updateAvatar(String email, String avatarPath) {
        return jdbc.update("UPDATE tai_khoan SET avatar_path=? WHERE email=?",
            avatarPath, email);
    }

    public int updateProfile(String email, String fullName, String phone,
                             java.time.LocalDate birthDate) {
        return jdbc.update(
            "UPDATE tai_khoan SET ho_ten=?, so_dien_thoai=?, ngay_sinh=? WHERE email=?",
            fullName, phone, birthDate, email
        );
    }

    public int updatePassword(String email, String passwordHash) {
        return jdbc.update(
            "UPDATE tai_khoan SET mat_khau_hash=? WHERE email=? AND trang_thai=1",
            passwordHash, email
        );
    }

    public void insert(String fullName, String email, String phone,
                       java.time.LocalDate birthDate, String passwordHash) {
        jdbc.update(
            "INSERT INTO tai_khoan(ho_ten, email, so_dien_thoai, ngay_sinh, mat_khau_hash) " +
            "VALUES(?,?,?,?,?)",
            fullName, email, phone, birthDate, passwordHash
        );
    }
}
