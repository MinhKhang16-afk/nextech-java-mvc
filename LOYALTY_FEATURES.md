# NEXTECH Member Rewards

- 1.000₫ chi tiêu hợp lệ = 1 điểm.
- Đơn hàng online chỉ được cộng điểm khi trạng thái chuyển sang HOAN_TAT.
- Giao dịch tại cửa hàng: nhân viên quét QR thành viên, nhập mã hóa đơn và giá trị hóa đơn.
- Một mã hóa đơn tại quầy và một đơn online chỉ được cộng điểm đúng một lần.
- 500 điểm đổi voucher 10.000₫ cho đơn từ 199.000₫.
- 1.200 điểm đổi voucher 30.000₫ cho đơn từ 499.000₫.
- 3.000 điểm đổi voucher 80.000₫ cho đơn từ 999.000₫.
- Voucher dùng một lần, mặc định có hạn 30 ngày.

## Migration
Chạy `sql/upgrade_loyalty_program.sql` trên database hiện tại sau khi tạo backup. Migration chỉ tạo thêm các bảng `nextech_*` và thêm voucher mẫu bằng `INSERT IGNORE`; không xóa dữ liệu tài khoản hoặc đơn hàng.

## Pages
- Member dashboard: `/tai-khoan/diem-thuong`
- Staff QR scanner: `/quan-tri/tich-diem`
- Camera scanning requires HTTPS/localhost and browser support for BarcodeDetector. Manual code input is provided as a fallback.
