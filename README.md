# Quản lý đào tạo và thu học phí tín chỉ

Ứng dụng web hỗ trợ quản lý đào tạo theo học chế tín chỉ và thu học phí. Repository gồm giao diện React, REST API Spring Boot và script SQL Server phục vụ database mẫu.

> **Tình trạng:** một số luồng học viên, giảng viên và tài vụ đã đọc/ghi SQL Server. Phân hệ quản lý dữ liệu nền của Phòng Đào tạo chưa có trên Web; UAT nghiệp vụ ghi dữ liệu và triển khai production chưa được xác nhận. Chỉ dùng dữ liệu mẫu cho thử nghiệm. Chưa chuyển đơn vị sang vận hành chính thức nếu chưa hoàn tất UAT, sao lưu và đối soát.

## Thành phần

| Thư mục | Nội dung |
| --- | --- |
| `frontend/` | Giao diện React 18, TypeScript, Ant Design và Vite |
| `backend/` | REST API Spring Boot 3, Java 21, JWT và SQL Server |
| `database/` | Script SQL Server tạo database mẫu |

Ứng dụng dùng các vai trò `STUDENT`, `TEACHER`, `FINANCE` và `ADMIN`. Yêu cầu chuyển khoản hiện chờ nhân viên tài vụ đối soát thủ công; mã QR là ảnh tĩnh và không tự xác nhận giao dịch.

## Yêu cầu

- Node.js 20 trở lên và npm.
- JDK 21 và Maven 3.9 trở lên.
- SQL Server có schema tương thích v4, hoặc database mẫu ở phần [Dùng database mẫu](#dùng-database-mẫu).

## Chạy local

### 1. Cấu hình backend

Backend đọc cấu hình từ biến môi trường. Ví dụ PowerShell dùng SQL Server local:

```powershell
$env:DB_HOST = "localhost"
$env:DB_PORT = "1433"
$env:DB_NAME = "QLThuHocPhi_TinChi_WEB_SAMPLE_V2"
$env:DB_USER = "tai-khoan-sql"
$env:DB_PASS = Read-Host "Mật khẩu SQL Server"
$env:DB_TRUST_SERVER_CERTIFICATE = "true" # Chỉ cho SQL Server local dùng chứng thư tự ký
$env:CORS_ALLOWED_ORIGINS = "http://localhost:3000"
$env:API_DOCS_ENABLED = "true" # Chỉ bật Swagger khi phát triển nội bộ
$env:FLYWAY_ENABLED = "false"
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$bytes = New-Object byte[] 32
$rng.GetBytes($bytes)
$env:JWT_SECRET = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
```

Không dùng tài khoản SQL `sa` để vận hành. Không lưu mật khẩu hoặc `JWT_SECRET` trong mã nguồn.

Các biến backend:

| Biến | Mô tả |
| --- | --- |
| `PORT` | Cổng HTTP, mặc định `8080` |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Máy chủ, cổng và tên database SQL Server |
| `DB_USER`, `DB_PASS` | Tài khoản SQL và mật khẩu |
| `DB_TRUST_SERVER_CERTIFICATE` | Mặc định `false`; chỉ bật cho môi trường local dùng chứng thư tự ký |
| `CORS_ALLOWED_ORIGINS` | Các origin frontend được phép, phân cách bằng dấu phẩy |
| `JWT_SECRET` | Khóa ký JWT tối thiểu 256-bit |
| `JWT_EXPIRATION_MS` | Thời hạn JWT, mặc định 1 giờ (`3600000`) |
| `API_DOCS_ENABLED` | Bật/tắt Swagger, mặc định `false` |
| `FLYWAY_ENABLED` | Bật/tắt Flyway, mặc định `false` |

### 2. Chạy backend

Từ thư mục gốc repository:

```powershell
cd backend
mvn spring-boot:run
```

API chạy trên `http://localhost:8080`. Kiểm tra kết nối database tại `http://localhost:8080/api/v1/health`. Cần HTTP 200 và `databaseStatus=CONNECTED` để dùng các chức năng cần API. Swagger chỉ khả dụng khi bật `API_DOCS_ENABLED=true`, tại `/swagger-ui.html`.

### 3. Chạy frontend

Mở terminal khác từ thư mục gốc:

```powershell
cd frontend
npm install
npm run dev
```

Mở `http://localhost:3000`. Khi chạy local, Vite chuyển tiếp `/api` đến backend ở `http://localhost:8080`.

## Dùng database mẫu

Chạy toàn bộ script [`database/QLThuHocPhi_TinChi_WEB_SAMPLE_V2_DOB.sql`](database/QLThuHocPhi_TinChi_WEB_SAMPLE_V2_DOB.sql) trong SQL Server Management Studio bằng tài khoản được phép tạo database. Script tạo database thử nghiệm; kiểm tra kỹ tên database trong script trước khi chạy và không dùng script này trên database vận hành.

Sau khi tạo xong, đặt `DB_NAME` thành tên database do script tạo. Database V2 có 126 sinh viên mẫu (`SV001`–`SV126`), giảng viên mẫu và tài khoản nhân viên:

| Tài khoản | Mật khẩu |
| --- | --- |
| `DEMO-ADMIN`, `DEMO-FINANCE`, `GV001`–`GV008` | `Demo@123` |
| `SV001`–`SV126` | Ngày sinh dạng `dd/MM/yyyy` |

Các tài khoản và dữ liệu này chỉ dùng local/UAT. Không dùng cho vận hành thật. Dữ liệu tích hợp ngân hàng, SMS hoặc email chỉ là trạng thái mẫu, không tạo giao dịch thật.

Flyway mặc định tắt. Migration trong repository không tạo database v4 rỗng hay tài khoản người dùng. Không bật migration trên database thật trước khi DBA xem xét schema, ID được tham chiếu và kế hoạch sao lưu. Các migration cho database cũ nằm trong `docs/sql/` nếu thư mục tài liệu đó có trong bản repository bạn đang dùng.

## Build

```powershell
# Frontend: đầu ra tại frontend/dist
cd frontend
npm run build

# Backend: tạo JAR trong backend/target
cd ../backend
mvn clean package
```

## Deploy

### Chỉ chia sẻ giao diện

Đưa frontend lên static hosting hỗ trợ Vite (chẳng hạn Cloudflare Pages hoặc Vercel): thư mục gốc `frontend`, lệnh build `npm ci && npm run build`, thư mục đầu ra `dist`. Cấu hình chuyển các URL con của ứng dụng về `index.html` nếu host yêu cầu.

Nếu không có backend, giao diện có thể mở nhưng đăng nhập và chức năng đọc/ghi dữ liệu sẽ không hoạt động.

### Deploy đủ frontend, backend và database

1. Deploy frontend như hướng dẫn trên.
2. Deploy ứng dụng trong `backend/` trên dịch vụ hỗ trợ Java 21/Spring Boot. Ứng dụng dùng cổng từ biến `PORT`.
3. Cấp cho backend SQL Server có thể truy cập qua mạng. Dự án hiện dùng Microsoft SQL Server JDBC; PostgreSQL/MySQL không thay thế trực tiếp nếu chưa chuyển đổi mã và schema.
4. Đặt `VITE_API_BASE_URL` trong môi trường build frontend thành URL gốc backend, ví dụ `https://api.example.com`. Ứng dụng tự nối `/api/v1`; build lại frontend sau khi đặt biến.
5. Đặt các biến `DB_*` và `JWT_SECRET` trong cấu hình bảo mật của dịch vụ backend. Đặt `CORS_ALLOWED_ORIGINS` bằng origin frontend, ví dụ `https://app.example.com`.
6. Dùng TLS với chứng thư hợp lệ, đặt `DB_TRUST_SERVER_CERTIFICATE=false`, `API_DOCS_ENABLED=false` và `FLYWAY_ENABLED=false` trừ khi đã rà soát các cấu hình tương ứng.
7. Mở `https://<địa-chỉ-backend>/api/v1/health`; tiếp tục kiểm tra đăng nhập và các luồng cần thiết trên môi trường thử nghiệm.

Một số nền tảng miễn phí giới hạn tài nguyên hoặc tự dừng dịch vụ khi không được dùng. Gói miễn phí có thể không cung cấp SQL Server hoặc kết nối SQL Server từ xa, nên cần kiểm tra khả năng kết nối và điều kiện lưu trữ của nhà cung cấp trước khi triển khai. Không dùng dịch vụ miễn phí chưa được duyệt để lưu dữ liệu sinh viên hoặc học phí thật.

### Cập nhật dữ liệu sau khi deploy

Ứng dụng đọc và ghi vào database mà các biến `DB_*` của backend chỉ tới. Quản trị viên có thể cập nhật dữ liệu qua chức năng được hỗ trợ trong ứng dụng hoặc công cụ SQL Server kết nối tới đúng database; tải lại trang để xem thay đổi. Sao lưu trước khi sửa dữ liệu. Thay đổi cấu trúc bảng có thể đòi hỏi cập nhật và deploy lại backend. Nếu SQL Server chạy trên máy cá nhân, máy đó phải bật và có kết nối mạng an toàn để backend truy cập; khi máy tắt hoặc mất kết nối, các chức năng API sẽ gián đoạn.

## An toàn và vận hành

- Không đưa secrets, mật khẩu, bản sao database hoặc dữ liệu cá nhân lên repository hay frontend.
- Dùng tài khoản SQL riêng với quyền tối thiểu; không mở SQL Server ra Internet rộng rãi.
- Trước khi dùng dữ liệu thật, cần sao lưu, rà soát tài khoản demo/test, hoàn tất UAT nghiệp vụ và đối soát.
- Không chạy đồng thời ứng dụng Web và Swing cùng ghi dữ liệu nếu chưa có quy trình thống nhất.
- Giữ Swagger tắt trên môi trường công khai. Mỗi môi trường cần JWT secret ngẫu nhiên riêng.

## Tài liệu liên quan

- [Thư mục database](database/) – script tạo database mẫu.
- [Thư mục backend](backend/) – mã nguồn REST API.
- [Thư mục frontend](frontend/) – mã nguồn giao diện web.
- Các báo cáo UAT, kế hoạch chuyển đổi và hướng dẫn đối soát nằm trong `docs/` ở các bản repository có kèm thư mục này.
