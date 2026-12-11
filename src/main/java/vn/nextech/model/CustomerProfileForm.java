package vn.nextech.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class CustomerProfileForm {
    @NotBlank(message = "Vui lòng nhập họ tên")
    @Size(max = 120, message = "Họ tên tối đa 120 ký tự")
    private String fullName;

    @Pattern(regexp = "^$|^[0-9+ .()\\\\-]{9,20}$", message = "Số điện thoại không hợp lệ")
    private String phone = "";

    @PastOrPresent(message = "Ngày sinh không được nằm trong tương lai")
    private LocalDate birthDate;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
}
