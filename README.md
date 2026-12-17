# NEU Social

Ứng dụng web mạng xã hội học tập dành cho sinh viên **Trường Công nghệ – Đại học Kinh tế Quốc dân (NEU)**.

## Công nghệ sử dụng

- **Backend:** Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, Flyway, WebSocket (STOMP), Gradle
- **Frontend:** React 19, Vite, Material UI (MUI), TanStack Query, React Router, STOMP.js
- **Cơ sở dữ liệu:** PostgreSQL 17
- **Reverse Proxy / Triển khai:** Docker, Docker Compose, Caddy 2
- **Email thử nghiệm (Dev):** Mailpit

---

## Hướng dẫn cài đặt và chạy ứng dụng

Dự án hỗ trợ **2 cách chạy**:
- **Cách 1 (Khuyên dùng – nhanh nhất):** Chạy toàn bộ hệ thống bằng Docker (không cần cài Java hay Node.js).
- **Cách 2 (Chế độ phát triển):** Chạy Backend và Frontend trực tiếp trên máy, có kèm **Mailpit** để xem mã OTP email khi kiểm thử đăng ký tài khoản mới.

---

### Cách 1: Chạy nhanh toàn bộ hệ thống bằng Docker (Khuyên dùng)

#### 1. Yêu cầu môi trường
- [Git](https://git-scm.com/)
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (đảm bảo Docker Desktop đang chạy)

#### 2. Tải mã nguồn và tạo file `.env`
```bash
git clone https://github.com/nguyenbien1382/neu-social.git
cd neu-social
```

Sao chép file cấu hình mẫu `.env.example` thành `.env`:
- **Windows (PowerShell):**
  ```powershell
  Copy-Item .env.example .env
  ```
- **macOS / Linux / Git Bash:**
  ```bash
  cp .env.example .env
  ```

> File `.env.example` đã điền sẵn cấu hình mặc định chạy được ngay trên máy local. Nếu cổng `80` trên máy đang bị chiếm, hãy mở `.env`, bỏ dấu `#` ở dòng `HTTP_PORT=8080` và đổi `FRONTEND_URL=http://localhost:8080`.

#### 3. Khởi chạy hệ thống
```bash
docker compose -f docker-compose.prod.yaml up -d --build
```

> Lần chạy đầu tiên mất khoảng 2–5 phút để tải image và build Backend/Frontend. Flyway sẽ tự động tạo cơ sở dữ liệu, danh mục Khoa/Ngành/Học phần và tài khoản Admin.

Kiểm tra trạng thái container (đợi cả `db`, `backend`, `web` ở trạng thái `Up` / `healthy`):
```bash
docker compose -f docker-compose.prod.yaml ps
```

#### 4. Truy cập ứng dụng
- Mở trình duyệt và truy cập: **http://localhost** *(hoặc `http://localhost:8080` nếu đã đổi `HTTP_PORT`)*.

#### 5. Dừng hệ thống
```bash
docker compose -f docker-compose.prod.yaml down
```
*(Thêm cờ `-v` nếu muốn xóa toàn bộ dữ liệu database và file upload).*

---

### Cách 2: Chạy chế độ phát triển (Có hộp thư ảo Mailpit để test OTP)

#### 1. Yêu cầu môi trường
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (để chạy PostgreSQL và Mailpit)
- **JDK 21** (Java 21)
- **Node.js 20+** (khuyên dùng Node.js 22)

#### 2. Tải mã nguồn và tạo file `.env`
```bash
git clone https://github.com/nguyenbien1382/neu-social.git
cd neu-social
```

Sao chép `.env.example` thành `.env`:
- **Windows (PowerShell):** `Copy-Item .env.example .env`
- **macOS / Linux / Git Bash:** `cp .env.example .env`

#### 3. Khởi động PostgreSQL và Mailpit
```bash
docker compose up -d
```
- PostgreSQL chạy ở cổng `5433`
- Mailpit SMTP chạy ở cổng `1025`, giao diện web xem email ở **http://localhost:8025**

#### 4. Chạy Backend (Spring Boot – cổng `8081`)
Mở terminal thứ nhất tại thư mục gốc:
- **Windows (PowerShell):**
  ```powershell
  cd backend
  $env:UPLOAD_DIR="./uploads"
  .\gradlew.bat bootRun --args="--app.registration.allowed-email-domains="
  ```
- **macOS / Linux:**
  ```bash
  cd backend
  UPLOAD_DIR=./uploads ./gradlew bootRun --args="--app.registration.allowed-email-domains="
  ```

#### 5. Chạy Frontend (React + Vite – cổng `5173`)
Mở terminal thứ hai tại thư mục gốc:
```bash
cd frontend
npm install
npm run dev
```

#### 6. Truy cập ứng dụng
- **Trang web chính:** http://localhost:5173
- **Hộp thư ảo Mailpit (xem mã OTP đăng ký / quên mật khẩu):** http://localhost:8025

---

## Nạp dữ liệu mẫu (Demo Data – Khuyên dùng)

Sau khi Backend đã khởi động thành công ít nhất 1 lần (Flyway đã chạy và tài khoản Admin đã được tạo), chạy lệnh sau để nạp sẵn 50 tài khoản sinh viên, bài viết, bình luận, lượt thích, bạn bè, nhóm học tập, tin nhắn và báo cáo vi phạm:

- **Windows (PowerShell):**
  ```powershell
  Get-Content -Raw -Encoding UTF8 backend/scripts/demo-data/demo_data.sql | docker exec -i neu-social-db psql -U neu -d neu_social -v ON_ERROR_STOP=1
  ```
- **macOS / Linux / Git Bash:**
  ```bash
  docker exec -i neu-social-db psql -U neu -d neu_social -v ON_ERROR_STOP=1 < backend/scripts/demo-data/demo_data.sql
  ```

*(Tùy chọn)* Nạp thêm dữ liệu bổ sung và nhóm học tập bằng lệnh tương tự với 2 file:
- `backend/scripts/demo-data/nov_supplement.sql`
- `backend/scripts/demo-data/groups_supplement.sql`

---

## Tài khoản dùng để kiểm thử

| Vai trò | Email | Mật khẩu | Ghi chú |
| :--- | :--- | :--- | :--- |
| **Quản trị viên (Admin)** | `admin@neusocial.local` | `Admin@12345` | Tự tạo khi Backend khởi động (hoặc theo `.env`) |
| **Sinh viên mẫu 1** | `khoa.lyminh@demo.neu.edu.vn` | `Demo@12345` | Có sau khi nạp `demo_data.sql` |
| **Sinh viên mẫu 2** | `vy.lethao@demo.neu.edu.vn` | `Demo@12345` | Có sau khi nạp `demo_data.sql` |
| **Sinh viên mẫu 3** | `duong.trinhthuy@demo.neu.edu.vn` | `Demo@12345` | Có sau khi nạp `demo_data.sql` |

> **Lưu ý khi tự đăng ký tài khoản mới:**
> - Với cấu hình trong `.env.example` (`REGISTRATION_EMAIL_DOMAINS=` để trống), hệ thống cho phép đăng ký bằng **mọi email** (bao gồm `@yopmail.com`, `@gmail.com`, `@st.neu.edu.vn`, ...).
> - Riêng email đuôi `@st.neu.edu.vn` bắt buộc định dạng `<8 chữ số MSSV>@st.neu.edu.vn` (ví dụ `11230001@st.neu.edu.vn`) và mã sinh viên nhập vào phải khớp với 8 chữ số đó.
> - Nếu muốn giới hạn chỉ cho phép email NEU khi triển khai thật, đặt `REGISTRATION_EMAIL_DOMAINS=st.neu.edu.vn,neu.edu.vn` trong `.env`.
> - Nếu chạy theo **Cách 2**, mọi email OTP xác thực sẽ được gửi vào hộp thư ảo Mailpit tại **http://localhost:8025** (không cần hộp thư thật). Nếu chạy **Cách 1** và có cấu hình SMTP trong `.env`, có thể dùng email tạm `@yopmail.com` để nhận mã OTP trực tiếp trên yopmail.com.

---

## Xử lý nhanh lỗi thường gặp

- **Lỗi cổng `80` đã được sử dụng (Cách 1):** Mở `.env`, bỏ dấu `#` dòng `HTTP_PORT=8080`, đổi `FRONTEND_URL=http://localhost:8080`, sau đó chạy lại `docker compose -f docker-compose.prod.yaml up -d`.
- **Lỗi không ghi được file upload (Cách 2):** Đảm bảo đã đặt biến môi trường `UPLOAD_DIR=./uploads` trước khi chạy `gradlew bootRun`.
- **Không thấy email OTP khi chạy Cách 1:** File `docker-compose.prod.yaml` không kèm Mailpit; vui lòng dùng tài khoản mẫu từ `demo_data.sql`, cấu hình SMTP trong `.env`, hoặc chạy theo Cách 2 để kiểm thử luồng email.
