# NEXTECH Member Rewards

## Điểm thưởng
- Mức cơ bản: 1.000₫ chi tiêu hợp lệ = 1 điểm.
- Hệ số Silver: ×1,0.
- Hệ số Gold: ×1,2.
- Hệ số Diamond: ×1,5.
- Đơn hàng online chỉ được cộng điểm khi trạng thái chuyển sang HOAN_TAT.
- Giao dịch tại cửa hàng: nhân viên quét QR thành viên, nhập mã hóa đơn và giá trị hóa đơn sau khuyến mãi.
- Một mã hóa đơn tại quầy và một đơn online chỉ được cộng điểm đúng một lần.

## Hạng thành viên
Hạng được xét theo tổng chi tiêu hợp lệ trong 365 ngày gần nhất:
- Silver: dưới 10.000.000₫.
- Gold: từ 10.000.000₫ đến dưới 30.000.000₫.
- Diamond: từ 30.000.000₫ trở lên.

Hạng được tính lại theo cửa sổ cuốn chiếu 365 ngày. Hệ số nhân điểm của một giao dịch dựa trên hạng trước giao dịch đó; nếu giao dịch đưa thành viên lên hạng mới, hệ số hạng mới áp dụng cho các giao dịch kế tiếp.

## Voucher
- Silver và mọi hạng cao hơn có thể đổi các voucher cơ bản:
  - 500 điểm: giảm 10.000₫ cho đơn từ 199.000₫.
  - 1.200 điểm: giảm 30.000₫ cho đơn từ 499.000₫.
  - 3.000 điểm: giảm 80.000₫ cho đơn từ 999.000₫.
- Gold và Diamond được mở khóa thêm voucher Gold: 1.800 điểm, giảm 50.000₫ cho đơn từ 799.000₫.
- Diamond được mở khóa voucher Diamond: 4.000 điểm, giảm 150.000₫ cho đơn từ 2.000.000₫.
- Voucher dùng một lần; thời hạn mặc định 30 ngày.
- Voucher sinh nhật được tặng tự động một lần mỗi năm khi thành viên truy cập trang điểm thưởng trong ngày sinh hoặc 7 ngày tiếp theo:
  - Silver: giảm 20.000₫ cho đơn từ 299.000₫.
  - Gold: giảm 50.000₫ cho đơn từ 699.000₫.
  - Diamond: giảm 100.000₫ cho đơn từ 1.200.000₫.
- Với ngày sinh 29/02 trong năm không nhuận, ngày xét sinh nhật là 28/02.

## Migration
- Base loyalty tables: `sql/upgrade_loyalty_program.sql`.
- Tier and birthday tables/campaigns: `sql/upgrade_loyalty_tiers_birthday.sql`.
- Sao lưu database trước khi chạy migration mới. Migration mới chỉ tạo thêm các bảng `nextech_*` và seed campaign bằng `INSERT IGNORE`; không xóa đơn hàng, tài khoản hoặc ví hiện có.
- Chi tiêu trước ngày triển khai sổ chi tiêu hạng thành viên không được tự động tính hồi tố để tránh suy diễn doanh số từ điểm đã làm tròn.

## Pages
- Member dashboard: `/tai-khoan/diem-thuong`.
- Staff QR scanner: `/quan-tri/tich-diem`.
- Camera scanning requires HTTPS/localhost and browser support for BarcodeDetector. Manual code input is provided as a fallback.
