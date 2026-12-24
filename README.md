# NEXTECH — Website bán điện thoại và phụ kiện bằng **JAVA MVC + MySQL**

**Đây là bản JAVA hoàn toàn mới, KHÔNG phải bản PHP.** Ứng dụng sử dụng **Java 21, Spring Boot 4.2.1, Spring MVC, Thymeleaf, Spring JDBC/JPA, Spring Security và Spring AI 2.1.1**. Môi trường Codespaces hiện giữ cấu hình MySQL phát triển; stack triển khai EC2 riêng sử dụng **MySQL 8.4.13 LTS trên ARM64** qua `compose.production.yaml`.

> Bộ dữ liệu và ảnh là ví dụ phục vụ bài tập. Tài khoản quản trị và mật khẩu có trong `.env.example` chỉ dành cho môi trường demo; **phải đổi trước khi đặt cổng Codespaces ở chế độ Public**. Không dùng để kinh doanh khi chưa bổ sung bảo mật và vận hành thực tế.



## Chức năng khách hàng đã bổ sung
- Tại **Tài khoản của tôi**, khách có thể cập nhật họ tên, số điện thoại, ngày sinh và đổi mật khẩu sau khi xác minh mật khẩu hiện tại.
- Khách có thể hủy đơn COD đang ở trạng thái **Chờ xác nhận**. Việc hủy kiểm tra quyền sở hữu và khóa đơn trong transaction trước khi hoàn lại tồn kho.
- Đơn chuyển khoản không cho khách tự hủy từ giao diện vì cần cửa hàng kiểm tra giao dịch và xử lý đối soát.
- Trang **Sản phẩm** hỗ trợ lọc giá từ/đến, sắp xếp và phân trang 12 sản phẩm mỗi trang.

## 0. Sửa nhầm lẫn với bản trước

Bạn đang mở repo `nextech-mvc` với `app/Controllers/*.php` và Dockerfile PHP. **Không thể chỉ thay `docker compose ...` rồi ứng dụng tự trở thành Java**. Cần đưa mã nguồn Java mới vào repo. Đơn giản và ít lỗi nhất là **tạo repository mới `nextech-java-mvc`** thay vì đổ file Java lẫn với file PHP. Giữ repo PHP cũ để đối chiếu hoặc xóa sau.

## 1. Kết quả sau khi chạy

- Website: `http://localhost:8080/` (trong Codespaces truy cập link chuyển tiếp cổng 8080)
- Danh sách: `/san-pham` (lọc theo danh mục, tìm kiếm, sắp xếp)
- Chi tiết: `/san-pham/1`
- Giỏ hàng: `/gio-hang`
- Đặt hàng: `/dat-hang`
- Đăng nhập quản trị: `/dang-nhap`
- Tiếp nhận đơn: `/quan-tri`
- Quản lý sản phẩm: `/quan-tri/san-pham`

Các danh mục: **Điện thoại, Laptop, Củ sạc, Dây cáp, USB & Lưu trữ, Phụ kiện**. Có **20 sản phẩm mẫu** kèm hình ảnh minh họa `.svg` nằm trong chính dự án.

## 2. Mô hình MVC

```text
Browser -> Controller (Spring MVC)
               |               \
            Service          View (Thymeleaf HTML/CSS)
               |
         Repository (Spring JDBC)
               |
           MySQL 8
```

```text
nextech-java-mvc/
├── .devcontainer/devcontainer.json     # cấu hình GitHub Codespaces
├── .env.example                        # mẫu mật khẩu (KHÔNG commit .env)
├── compose.yaml                        # 2 container: web + db
├── Dockerfile                          # build Java bằng Maven
├── pom.xml                             # thư viện Spring Boot
├── sql/nextech_shop.sql                # tạo DB bảng + 20 sản phẩm mẫu
├── src/main/java/vn/nextech/
│   ├── NextechApplication.java         # entrypoint Java
│   ├── config/SecurityConfig.java      # tài khoản quản trị
│   ├── controller/                      # điều hướng URL
│   ├── model/                           # đối tượng dữ liệu
│   ├── repository/                      # SQL sử dụng JdbcTemplate
│   └── service/                         # xử lý giỏ hàng, đặt hàng, ảnh
└── src/main/resources/
    ├── application.properties
    ├── templates/                       # Thymeleaf HTML + admin
    └── static/assets/                   # CSS + 20 ảnh SVG
```

## 3. Cách dễ nhất để đưa dự án vào GitHub (không lỗi mất folder)

**Khuyến nghị: tạo repo Java riêng.**

1. Vào <https://github.com/new>, tạo repository **`nextech-java-mvc`** (Private, không tạo sẵn README cũng được).
2. Mở repo vừa tạo, bấm **Code → Codespaces → Create codespace on main**. Nếu repo trống chưa có nhánh `main`, tạo README trên giao diện GitHub trước để có nhánh.
3. Trong cửa sổ VS Code Codespaces, nhấp phải thư mục gốc phía Explorer và chọn **Upload...** (hoặc kéo thả **`nextech-java-mvc.zip`** từ máy vào Explorer).
4. Đưa nguyên file ZIP lên thư mục gốc. Sau đó mở Terminal và chạy:

```bash
unzip -o nextech-java-mvc.zip
ls -la
```

Bạn phải thấy **`pom.xml`, `compose.yaml`, `Dockerfile`, `.env.example`, `.devcontainer/`, `src/`, `sql/`** ở ngay thư mục làm việc gốc. Nếu sau giải nén chúng nằm trong thư mục con `nextech-java-mvc/`, dùng `cd nextech-java-mvc` trước các lệnh dưới.

5. Xóa file ZIP ở Codespaces và push mã nguồn lên GitHub:

```bash
rm nextech-java-mvc.zip
git add -A
git commit -m "Add Java Spring MVC NexTech shop"
git push
```

Nếu bạn upload từ GitHub web, **phải giữ nguyên folder**. Không upload toàn bộ các `.java` thành file ngoài cùng root.

## 4. Khởi tạo môi trường và chạy website trên GitHub Codespaces

Trong Terminal, tại thư mục chứa `pom.xml`:

**Bước A — Tạo tệp cấu hình**

```bash
cp .env.example .env
```

Mở `.env` và sửa mật khẩu quản trị và MySQL thành mật khẩu riêng của bạn **trước khi chia sẻ demo**. Codespaces thường đã có `docker` và Docker Compose.

**Bước B — Khởi động MySQL và Java:**

```bash
docker compose up -d --build
```

Lần đầu Docker tải image Maven, Java và MySQL, nên thời gian có thể mất vài phút. Nếu terminal báo lỗi, xem `docker compose logs --tail=100 web db`.

**Bước C — Kiểm tra:**

```bash
docker compose ps
docker compose logs -f web
```

Khi thấy log `Started NextechApplication` và container `web` / `db` đang chạy, nhấn **Ports** ở đáy Codespaces → cổng **8080** → **Open in Browser**. Với Codespaces, *không* dùng `localhost` trên laptop của bạn để vào service trên đám mây trừ khi cổng được forward về local.

**Tài khoản quản trị demo:** Username: `admin`; Password ban đầu: `ChangeMeBeforeSharing123` (đọc hoặc chỉnh biến `APP_ADMIN_USERNAME`, `APP_ADMIN_PASSWORD` trong `.env`). **Không để mật khẩu demo khi công khai demo**.

## 5. Test đơn hàng từ website đến MySQL

1. Mở trang chủ → **Sản phẩm** → chọn ví dụ **Củ sạc GaN 65W** → Thêm vào giỏ hàng.
2. Mở **Giỏ hàng**, chỉnh số lượng, bấm **Tiến hành đặt hàng**.
3. Điền họ tên, số điện thoại, email, địa chỉ. Bấm **Xác nhận đặt hàng**.
4. Nếu thành công, web hiện mã đơn `DH...` và ghi 3 nhóm dữ liệu MySQL: `khach_hang`, `don_hang`, `chi_tiet_don_hang`. Đơn ở trạng thái `CHO_XAC_NHAN`, sản phẩm được trừ tồn.
5. Đăng nhập `/dang-nhap` → `/quan-tri` để xem đơn và chuyển **Chờ xác nhận → Đã xác nhận → Đang giao → Hoàn tất**. Đơn chưa giao có thể hủy, số hàng hoàn lại kho.

Mở Terminal kiểm tra trực tiếp:

```bash
docker compose exec db sh -lc 'mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" -e "SELECT ma_don_hang,ten_nguoi_nhan,tong_tien,trang_thai FROM don_hang ORDER BY don_hang_id DESC LIMIT 10;"'
```

```bash
docker compose exec db sh -lc 'mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" -e "SELECT * FROM chi_tiet_don_hang ORDER BY chi_tiet_don_hang_id DESC LIMIT 10;"'
```

```bash
docker compose exec db sh -lc 'mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" -e "SELECT ma_san_pham,ten_san_pham,so_luong_ton FROM san_pham LIMIT 20;"'
```

## 6. Thêm ảnh sản phẩm, thêm và sửa sản phẩm

Đăng nhập **`/quan-tri`** → **Quản lý sản phẩm** → **Thêm sản phẩm** hoặc **Chỉnh sửa**. Điền mã, tên, danh mục, giá, tồn kho, mô tả, thông số. Ảnh tải lên chỉ chấp nhận JPEG/PNG và được xử lý lại thành PNG, lưu trong Docker volume `upload_data` (ảnh minh họa đi kèm đã nằm tại `src/main/resources/static/assets/img/products/`). Hình sản phẩm truy cập qua `/uploads/<UUID>.png`.

Để thêm dữ liệu mẫu bằng SQL, sửa `sql/nextech_shop.sql` *trước lần tạo DB đầu tiên*, hoặc thực hiện câu lệnh INSERT trực tiếp trong MySQL. File init của Docker chỉ chạy khi volume MySQL còn trống; khởi động lại container **không chạy lại seed**.

## 7. Những lỗi thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| `unknown flag: --buil` | Gõ đầy đủ `docker compose up -d --build` (`build` có **d** cuối) |
| `pom.xml` không thấy | Chưa giải nén đúng thư mục gốc: chạy `pwd` và `ls -la` |
| `8080` không mở | Kiểm tra `docker compose ps`, `docker compose logs --tail=100 web` và tab **Ports** |
| MySQL kết nối thất bại | Kiểm tra db container, `.env`, log db; chờ healthcheck xong |
| `Access denied for user` | Mật khẩu MySQL trong volume cũ khác `.env` hiện tại. Tránh `down -v` nếu có dữ liệu cần giữ; khôi phục đúng mật khẩu / backup trước. |
| 403 khi gửi form | CSRF token hết hạn, tải lại trang rồi thử tiếp. |
| Đăng nhập quản trị thất bại | Kiểm tra `.env` và `docker compose up -d --force-recreate web` |
| `No space left on device` | Kiểm tra dung lượng Codespaces và dọn các image không dùng. **Không xóa volume MySQL nếu chưa backup**. |

**Dừng service, vẫn giữ data:**

```bash
docker compose down
```

**Xem nhật ký:**

```bash
docker compose logs --tail=100 web db
```

**Lưu ý quan trọng:** `docker compose down -v` **xóa cả dữ liệu MySQL và ảnh upload** của dự án này. Chỉ sử dụng khi muốn reset toàn bộ lab và không cần dữ liệu cũ.

## 8. Triển khai ngoài GitHub Codespaces

Hướng dẫn EC2 Singapore, Compose production tách biệt, bảo vệ cổng DB, cấu hình Caddy và sao lưu dữ liệu nằm tại [`DEPLOYMENT_EC2.md`](DEPLOYMENT_EC2.md). Chỉ triển khai commit đã vượt qua các bài kiểm tra Maven, MySQL 8.4 fresh-install và Docker ARM64.

- GitHub repository chứa code, **không chứa server web đang chạy**.
- GitHub Pages **không chạy Java Spring Boot hay MySQL**.
- Codespaces cho phép mở cổng 8080 để demo trong phiên phát triển, **không phải hosting 24/7**.
- Khi muốn dùng lâu dài: deploy Java container và MySQL trên máy chủ/VPS hoặc dịch vụ hosting hỗ trợ Docker/MySQL. Đừng đưa `.env` hoặc mật khẩu lên repo.

## 9. Bảo mật và giới hạn của demo

- Đã sử dụng Spring Security cho trang admin, BCrypt cho mật khẩu quản trị, CSRF token, Prepared Statements qua JdbcTemplate, hạn chế loại file và định dạng lại ảnh, kiểm tra đơn trên server và dùng giao dịch cho ghi đơn/trừ tồn.
- Đã có tài khoản khách hàng, hồ sơ/avatar, quên mật khẩu qua email, lịch sử và timeline đơn hàng, báo cáo quản trị/AI và xuất Excel.
- Khách hàng có thể cập nhật thông tin cá nhân, đổi mật khẩu và tự hủy đơn COD khi đơn vẫn ở trạng thái chờ xác nhận. Đơn chuyển khoản cần Admin đối soát trước khi hủy.
- Khách hàng có sổ địa chỉ (tối đa 10 địa chỉ, có địa chỉ mặc định), chọn địa chỉ đã lưu khi checkout và danh sách sản phẩm yêu thích.
- Danh mục hỗ trợ tìm kiếm, lọc khoảng giá, sắp xếp và phân trang ở phía MySQL.
- Đánh giá sản phẩm: chỉ tài khoản đặt đơn đã hoàn tất và có đúng sản phẩm trong chi tiết đơn mới được gửi đánh giá; mỗi sản phẩm trong một đơn chỉ đánh giá một lần. Đánh giá ở trạng thái chờ duyệt và chỉ hiển thị công khai sau khi Admin duyệt tại `/quan-tri/danh-gia`.
- Đã có mã khuyến mãi theo chiến dịch, voucher Loyalty, quy trình yêu cầu đổi/trả/bảo hành, nhật ký kho và thao tác ghi nhận hoàn tiền/đổi hàng thủ công. **Chưa tích hợp** cổng thanh toán trực tuyến có callback/webhook, API hãng vận chuyển/tracking trực tiếp hoặc hoàn tiền tự động. VietQR hiện chỉ tạo thông tin chuyển khoản để Admin đối soát thủ công; không xác nhận tiền tự động.

## 10. Chạy không qua Docker (máy cá nhân có Java 21 + Maven + MySQL)

1. Tạo database `nextech_shop`, import `sql/nextech_shop.sql` qua MySQL Workbench hoặc CLI.
2. Đặt `DB_URL`, `DB_USER`, `DB_PASSWORD`, `APP_ADMIN_USERNAME`, `APP_ADMIN_PASSWORD` cho process Java.
3. Từ thư mục có `pom.xml`, chạy `mvn spring-boot:run`.
4. Mở `http://localhost:8080`.


## 8. Tính năng tài khoản, theo dõi đơn hàng và Excel (bản nâng cấp)

Trước khi chạy phiên bản có lịch sử mua hàng/avatar, hãy nâng cấp database hiện tại **một lần**. Script chỉ thêm cột/bảng và không xóa đơn hàng hay volume.

1. Sao lưu database hiện tại trước khi chạy migration.
2. Đảm bảo MySQL đang chạy, rồi chạy từ thư mục gốc repository:

```bash
mkdir -p /workspaces/nextech-backups
backup="/workspaces/nextech-backups/nextech_before_customer_self_service_$(date +%Y%m%d_%H%M%S).sql"
docker compose exec -T db sh -lc 'exec mysqldump --no-tablespaces --single-transaction -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' > "$backup"
ls -lh "$backup"

docker compose exec -T db sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' < sql/upgrade_customer_self_service.sql
```

**Lưu ý:** `sql/upgrade_customer_self_service.sql` là migration chạy một lần trên database đang có. Không chạy lặp lại vì các lệnh `ALTER TABLE ADD COLUMN` và `ADD CONSTRAINT` sẽ báo trùng nếu đã nâng cấp thành công.

Sau migration, build lại ứng dụng:

```bash
docker compose up -d --build web
docker compose logs --tail=100 web
```

### Tài khoản khách hàng
- Đăng nhập tại `/tai-khoan/dang-nhap`; khách đăng nhập rồi đặt hàng sẽ được liên kết đơn với tài khoản.
- Lịch sử mua hàng: `/tai-khoan/don-hang`.
- Chi tiết và tiến trình đơn: mở từng đơn trong lịch sử. Tiến trình là lịch sử trạng thái do cửa hàng cập nhật, **không phải GPS trực tiếp của shipper**.
- Khách mua không đăng nhập vẫn đặt hàng được, nhưng đơn mới sẽ không xuất hiện trong lịch sử tài khoản.
- Avatar JPEG/PNG tối đa 4 MB, ảnh được xử lý và lưu vào volume `upload_data`.

### Quên mật khẩu qua email
Chức năng chỉ gửi email khi đã cấu hình SMTP trong `.env`. Ví dụ với Gmail, hãy bật xác minh 2 bước và dùng App Password thay vì mật khẩu đăng nhập Gmail:

```dotenv
MAIL_ENABLED=true
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your-address@gmail.com
MAIL_PASSWORD=your-gmail-app-password
MAIL_FROM=your-address@gmail.com
```

Không commit `.env` và không gửi các giá trị SMTP lên chat. Token đặt lại mật khẩu chỉ lưu dạng SHA-256, hết hạn sau 30 phút và chỉ dùng một lần.

### Xuất Excel
Admin có thể tải XLSX từ Dashboard (doanh thu), Quản lý đơn hàng, Quản lý khách hàng và Quản lý sản phẩm. Tệp xuất sử dụng bộ lọc tương ứng ở trang đơn hàng/khách hàng và giới hạn tối đa 50.000 dòng cho mỗi lần xuất.


### Migration sổ địa chỉ khách hàng
Bản bổ sung này tạo thêm bảng `tai_khoan_dia_chi` để lưu tối đa 10 địa chỉ cho mỗi khách hàng. Hãy backup database trước, sau đó chạy migration mới **một lần**:
```bash
docker compose exec -T db sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' < sql/upgrade_customer_address_book.sql
```
Migration dùng `CREATE TABLE IF NOT EXISTS`, không xóa hoặc thay đổi đơn hàng, tài khoản hay volume hiện có. Khách hàng đã đăng nhập có thể quản lý địa chỉ tại **Tài khoản của tôi → Sổ địa chỉ** và chọn địa chỉ đã lưu ở bước checkout.


### Migration sổ địa chỉ và sản phẩm yêu thích
Hai migration mới chỉ tạo thêm bảng, không thay đổi dữ liệu đơn hàng hiện có. Hãy backup database trước rồi chạy mỗi script **một lần**:
```bash
docker compose exec -T db sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' < sql/upgrade_customer_address_book.sql
docker compose exec -T db sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' < sql/upgrade_customer_wishlist.sql
```
Cả hai script dùng `CREATE TABLE IF NOT EXISTS`; bảng địa chỉ và yêu thích gắn với tài khoản khách hàng và tự xóa dữ liệu phụ thuộc khi tài khoản/sản phẩm bị xóa theo ràng buộc khóa ngoại.


## 11. Đánh giá sản phẩm đã mua

Khách hàng chỉ được đánh giá sản phẩm khi:
- Đăng nhập bằng tài khoản đã đặt đơn.
- Đơn hàng chuyển sang trạng thái **Hoàn tất**.
- Sản phẩm thực sự nằm trong chi tiết của đơn đó.
- Chưa gửi đánh giá cho sản phẩm đó trong cùng đơn.

Đánh giá phải có từ 1–5 sao, tiêu đề và nội dung hợp lệ. Bài viết được đưa vào hàng chờ; Admin duyệt/từ chối tại **Quản trị → Kiểm duyệt đánh giá**. Chỉ nội dung đã duyệt mới xuất hiện ở trang chi tiết sản phẩm. Đây là đánh giá đã xác minh giao dịch, không phải đánh giá mở tự do.

### Database khi cài mới

Với **volume MySQL mới hoàn toàn**, Docker Compose hiện tự chạy các migration theo thứ tự sau khi tạo schema gốc: tài khoản, thanh toán chuyển khoản, lịch sử/đặt lại mật khẩu, sổ địa chỉ, yêu thích, báo cáo quản trị và đánh giá sản phẩm.

### Database đã có dữ liệu

Docker MySQL chỉ chạy các script trong `/docker-entrypoint-initdb.d` khi volume được tạo lần đầu. Vì vậy, cập nhật code hoặc chạy `docker compose up --build` **không tự chạy lại migration** trên volume hiện tại. Hãy sao lưu trước, sau đó nếu database đã có các migration cũ thì chỉ chạy migration đánh giá mới một lần:

```bash
mkdir -p /workspaces/nextech-backups
backup="/workspaces/nextech-backups/nextech_before_reviews_$(date +%Y%m%d_%H%M%S).sql"
docker compose exec -T db sh -lc 'exec mysqldump --no-tablespaces --single-transaction -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' > "$backup"
ls -lh "$backup"

docker compose exec -T db sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' < sql/upgrade_product_reviews.sql
docker compose up -d --build web
```

Không chạy lặp lại migration trên nếu nó đã tạo bảng thành công. Không dùng `docker compose down -v` để ép chạy migration vì lệnh đó xóa volume database và ảnh upload.


## 12. Khuyến mãi, đổi trả và nhật ký kho

Bản bổ sung này thêm các luồng nội bộ sau:

- Admin tạo mã khuyến mãi tại `/quan-tri/khuyen-mai`: giảm tiền cố định hoặc phần trăm có mức giảm tối đa, giá trị đơn tối thiểu, thời gian hiệu lực, giới hạn lượt dùng và giới hạn mỗi thành viên.
- Mã chiến dịch được nhập tại checkout khi khách đăng nhập. Một đơn chỉ sử dụng **một** ưu đãi: voucher đổi từ điểm thành viên hoặc mã chiến dịch; không cộng dồn. Việc khóa chiến dịch và ghi lượt dùng nằm trong transaction cùng đơn hàng để hạn chế vượt quota.
- Khách hàng có thể gửi yêu cầu đổi/trả hoặc bảo hành cho sản phẩm của đơn đã hoàn tất. Admin duyệt/từ chối, xác nhận đã nhận hàng, sau đó ghi nhận hoàn tiền hoặc đổi hàng.
- Hoàn tiền ở phiên bản này là **quy trình ghi nhận thủ công**. Admin chỉ đánh dấu hoàn tiền sau khi đã xử lý qua ngân hàng/cổng thanh toán bên ngoài; hệ thống chưa tự chuyển tiền.
- Khi Admin xác nhận hàng trả đã nhận, có lựa chọn nhập lại kho sau khi kiểm tra tình trạng sản phẩm. Không tự nhập lại tồn kho ngay khi khách gửi yêu cầu.
- Nhật ký kho tại `/quan-tri/kho/lich-su` tự ghi nhận mỗi lần số lượng tồn thay đổi, gồm tồn trước, tồn sau và số lượng nhập/xuất. Nhật ký bắt đầu ghi từ khi migration được cài; không tạo lại lịch sử cho các thay đổi tồn kho cũ.

### Nâng cấp database hiện có

Sao lưu MySQL trước khi chạy migration mới:

```bash
mkdir -p /workspaces/nextech-backups
backup="/workspaces/nextech-backups/nextech_before_commerce_ops_$(date +%Y%m%d_%H%M%S).sql"
docker compose exec -T db sh -lc 'exec mysqldump --no-tablespaces --single-transaction -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' > "$backup"
ls -lh "$backup"

docker compose exec -T db sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" nextech_shop' < sql/upgrade_commerce_operations.sql
docker compose up -d --build web
```

Chỉ chạy migration một lần trên volume hiện có. Với volume MySQL mới, Docker Compose tự chạy migration sau schema, tài khoản, đơn hàng và các migration đang có. Không dùng `docker compose down -v`: lệnh này xóa dữ liệu database và ảnh tải lên.

### Các tích hợp vẫn cần đối tác

- Webhook thanh toán tự động cần tài khoản nhà cung cấp, cơ chế ký/xác thực callback, tài liệu API và thông tin môi trường thử nghiệm. VietQR hiện tại vẫn yêu cầu Admin đối soát.
- Kết nối hãng vận chuyển, phí vận chuyển và tracking trực tiếp cần API key/tài khoản đối tác. Trạng thái vận chuyển hiện là trạng thái do cửa hàng cập nhật, chưa phải GPS hay đồng bộ hãng giao hàng.
