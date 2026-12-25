# Hướng dẫn triển khai đổi hàng, trả hàng và bảo hành

## Quy tắc nghiệp vụ

- Đổi hàng: không thay đổi tổng tiền đơn hoặc doanh thu; khi xác nhận, tồn kho sản phẩm thay thế giảm. Sản phẩm thu hồi chỉ nhập lại kho bán được khi nhân viên xác nhận đã kiểm tra và đủ điều kiện bán.
- Trả hàng: tiền hoàn bằng đơn giá gốc nhân số lượng. Chỉ khi Admin xác nhận hoàn tiền, số tiền này mới được trừ khỏi doanh thu thuần.
- Bảo hành: tính từ thời điểm mua trên đơn hàng gốc. Trong 5 ngày đầu, đổi 1–1; sau 5 ngày đến hết 1 tháng, chuyển xưởng sửa rồi giao lại khách. Đổi 1–1 không khởi tạo lại thời hạn bảo hành.
- Chỉ đơn đã hoàn tất mới được lập phiếu. Không xóa hoặc sửa đơn hàng cũ.

## Cập nhật cơ sở dữ liệu

Sao lưu database trước, sau đó chạy một lần:

```bash
docker compose exec -T db sh -lc 'mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE"' < sql/upgrade_customer_returns_warranty.sql
```

## Build và kiểm tra

```bash
docker compose up -d --build web
docker compose ps
```

Vào Quản trị → Đổi trả & bảo hành. Mở chi tiết đơn hàng đã hoàn tất và chọn “Lập phiếu đổi/trả/bảo hành”.

## Kiểm thử nghiệp vụ

1. Đổi hàng: tạo phiếu rồi xác nhận; doanh thu không đổi, tồn kho sản phẩm thay thế giảm đúng số lượng.
2. Trả hàng: tạo phiếu rồi xác nhận; doanh thu thuần giảm đúng số tiền hoàn. Chỉ nhập lại kho nếu hàng còn đủ điều kiện bán.
3. Bảo hành trong 5 ngày: tạo phiếu; tồn kho sản phẩm thay thế giảm và hạn bảo hành gốc vẫn giữ nguyên.
4. Bảo hành từ ngày thứ 6 đến hết 1 tháng: chuyển lần lượt qua chuyển xưởng, sửa chữa, sửa xong, chờ khách nhận và đã trả khách.
5. Thử tạo phiếu vượt số lượng mua hoặc quá hạn bảo hành; hệ thống phải từ chối.

Doanh thu được đối chiếu theo ngày mua gốc của đơn hàng; chỉ phiếu trả hàng ở trạng thái DA_HOAN_TAT mới được trừ. Việc hoàn tiền thực tế vẫn do nhân viên thực hiện qua phương thức thanh toán của cửa hàng và xác nhận trong hệ thống.
