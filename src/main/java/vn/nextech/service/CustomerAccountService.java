package vn.nextech.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import vn.nextech.model.CustomerAccount;
import vn.nextech.model.RegistrationForm;
import vn.nextech.repository.CustomerAccountRepository;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
public class CustomerAccountService {
    private final CustomerAccountRepository accounts;
    private final PasswordEncoder encoder;

    public CustomerAccountService(CustomerAccountRepository accounts, PasswordEncoder encoder) {
        this.accounts = accounts;
        this.encoder = encoder;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public Optional<CustomerAccount> findByEmail(String email) {
        return accounts.findByEmail(normalizeEmail(email));
    }

    public int updateAvatar(String email, String avatarPath) {
        return accounts.updateAvatar(normalizeEmail(email), avatarPath);
    }

    public void updateProfile(String email, String fullName, String phone,
                              java.time.LocalDate birthDate) {
        String name = fullName == null ? "" : fullName.trim();
        String normalizedPhone = phone == null ? "" : phone.trim();
        if (name.isBlank() || name.length() > 120) {
            throw new IllegalArgumentException("Họ tên không hợp lệ.");
        }
        if (!normalizedPhone.isEmpty()
                && !normalizedPhone.matches("[0-9+ .()\\\\-]{9,20}")) {
            throw new IllegalArgumentException("Số điện thoại không hợp lệ.");
        }
        if (accounts.updateProfile(normalizeEmail(email), name, normalizedPhone, birthDate) != 1) {
            throw new IllegalArgumentException("Không thể cập nhật thông tin tài khoản.");
        }
    }

    public void changePassword(String email, String currentPassword,
                               String newPassword, String confirmPassword) {
        String normalizedEmail = normalizeEmail(email);
        CustomerAccount account = accounts.findByEmail(normalizedEmail)
            .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));
        if (currentPassword == null || !encoder.matches(currentPassword, account.passwordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác.");
        }
        if (newPassword == null
                || newPassword.getBytes(StandardCharsets.UTF_8).length < 8
                || newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Mật khẩu mới phải từ 8 đến 72 byte UTF-8.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }
        if (encoder.matches(newPassword, account.passwordHash())) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }
        if (accounts.updatePassword(normalizedEmail, encoder.encode(newPassword)) != 1) {
            throw new IllegalArgumentException("Không thể cập nhật mật khẩu.");
        }
    }

    public void register(RegistrationForm form) {
        String email = normalizeEmail(form.getEmail());
        String password = form.getPassword();
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Mật khẩu không được vượt quá 72 byte UTF-8");
        }
        if (accounts.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email đã được đăng ký");
        }
        try {
            accounts.insert(
                form.getFullName().trim(),
                email,
                form.getPhone() == null ? "" : form.getPhone().trim(),
                form.getBirthDate(),
                encoder.encode(password)
            );
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("Email đã được đăng ký", ex);
        }
    }
}
