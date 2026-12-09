# Quản lý Sinh viên & Điểm số

Phần mềm desktop viết bằng Java để quản lý sinh viên, học phần, đăng ký học phần, nhập điểm và tính GPA.

## Chức năng

- Đăng nhập bằng tài khoản (mật khẩu băm BCrypt)
- Thêm, sửa, xóa, tìm kiếm sinh viên; lọc theo lớp sinh hoạt
- Quản lý học phần, học kỳ, lớp học phần và thời khóa biểu (một học phần mở nhiều lớp, mỗi lớp có sĩ số và các buổi học)
- Đăng ký / hủy đăng ký theo lớp học phần: tối đa 12 tín chỉ mỗi học kỳ, không trùng môn, không trùng lịch học, lớp đầy thì không nhận, chỉ trong học kỳ đang mở
- Nhập điểm theo lớp học phần, tự tính điểm tổng kết, điểm chữ, hệ 4
- Bảng điểm cá nhân: GPA học kỳ, GPA tích lũy (học lại lấy lần điểm cao nhất), xếp loại học lực
- Báo cáo: top N theo GPA, phân bố xếp loại, tỉ lệ đạt/trượt theo lớp học phần, cảnh báo học vụ
- Xuất Excel danh sách sinh viên, bảng điểm lớp, bảng điểm cá nhân; nhập điểm từ Excel

Bản v1.0 **chưa phân quyền**: tài khoản Giáo vụ và Giảng viên dùng được mọi chức năng.

## Ảnh màn hình

| Đăng ký học phần | Nhập điểm |
|---|---|
| ![Đăng ký học phần](docs/images/dang-ky.png) | ![Nhập điểm](docs/images/nhap-diem.png) |
| **Bảng điểm cá nhân và GPA** | **Báo cáo** |
| ![Bảng điểm](docs/images/bang-diem.png) | ![Báo cáo](docs/images/bao-cao-top.png) |

Các màn hình khác: [`docs/bao-cao.md`](docs/bao-cao.md) mục 7.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Ngôn ngữ | Java 17 |
| Build, thư viện | Maven; đóng gói `qlsv.jar` bằng `maven-shade-plugin` |
| Giao diện | Java Swing |
| Cơ sở dữ liệu | **PostgreSQL 16** (16.14, image `postgres:16`) + pgAdmin 4, chạy bằng Docker Compose |
| Kết nối CSDL | JDBC thuần (`org.postgresql:postgresql` 42.7.4) |
| Thư viện khác | Apache POI 5.4.1 (Excel), jBCrypt 0.4 (băm mật khẩu) |
| Kiểm thử | JUnit 5 (643 test) |
| Kiến trúc | MVC + DAO |

## Tài liệu

| Tài liệu | Nội dung |
|---|---|
| [`docs/yeu-cau.md`](docs/yeu-cau.md) | Đặc tả yêu cầu, quy tắc nghiệp vụ BR-01…BR-26, use case |
| [`docs/erd.md`](docs/erd.md) | Thiết kế cơ sở dữ liệu |
| [`docs/bao-cao.md`](docs/bao-cao.md) | Báo cáo kỹ thuật: kiến trúc, ERD, sơ đồ lớp, quy tắc GPA, ảnh màn hình |
| [`docs/test-cases.md`](docs/test-cases.md) | Test case và kết quả chạy |
| [`docs/kich-ban-demo.md`](docs/kich-ban-demo.md) | Kịch bản demo 8–9 phút |
| [`docs/cai-dat.md`](docs/cai-dat.md) | Cài môi trường cho thành viên, build, chạy, lỗi hay gặp |
| [`docs/docker.md`](docs/docker.md) | Database bằng Docker, pgAdmin, sao lưu và khôi phục |

## Cấu trúc thư mục

```
database/
├── schema.sql           tạo 7 bảng (Docker tự chạy khi tạo volume mới)
├── seed.sql             dữ liệu mẫu
├── test-db.sh           tạo database qlsv_test cho JUnit
└── backup/backup.sql    bản sao lưu database qlsv (v1.0)
docker/pgadmin/          cấu hình sẵn kết nối cho pgAdmin
docker-compose.yml       PostgreSQL + pgAdmin (+ Maven khi máy chưa cài)
docs/                    tài liệu (bảng ở trên), images/ chứa ảnh màn hình
src/main/java/com/qlsv/
├── Main.java            điểm khởi động: cửa sổ đăng nhập rồi cửa sổ chính
├── model/               Student, Course, Semester, ClassSection, Schedule, Enrollment, User
├── dao/                 interface DAO và bản cài đặt JDBC (…DAOImpl)
├── service/             quy tắc nghiệp vụ, GpaCalculator, báo cáo, xuất/nhập Excel, đăng nhập
├── controller/          xử lý sự kiện giao diện
├── view/                cửa sổ và các tab Swing, TableModel
├── exception/           ValidationException, BusinessException
└── util/                DBConnection, Validator
src/main/resources/      db.properties (kết nối CSDL)
src/test/java/           JUnit 5; src/test/resources/db.properties trỏ tới qlsv_test
```

## Quy tắc tính điểm

- Điểm thành phần 0–10, tối đa 1 chữ số thập phân
- Điểm tổng kết = Chuyên cần × 10% + Giữa kỳ × 30% + Cuối kỳ × 60%, làm tròn 1 chữ số theo kiểu nửa lên (8.45 → 8.5, 3.95 → 4.0)
- GPA = Σ(điểm hệ 4 × số tín chỉ) / Σ số tín chỉ, làm tròn 2 chữ số
- Học lại một môn thì GPA tích lũy lấy lần điểm cao nhất

| Thang 10 | 8.5–10 | 8.0–8.4 | 7.0–7.9 | 6.5–6.9 | 5.5–6.4 | 5.0–5.4 | 4.0–4.9 | < 4.0 |
|---|---|---|---|---|---|---|---|---|
| Điểm chữ | A | B+ | B | C+ | C | D+ | D | F |
| Thang 4 | 4.0 | 3.5 | 3.0 | 2.5 | 2.0 | 1.5 | 1.0 | 0 |

Giải thích và ví dụ tính tay: [`docs/bao-cao.md`](docs/bao-cao.md) mục 6.

## Cài đặt và chạy

### 1. Yêu cầu

- **JDK 17** (kiểm tra: `java -version`)
- **Docker Desktop** để chạy PostgreSQL 16 (không cần cài PostgreSQL lên máy)
- Maven nếu muốn tự build (không có thì build bằng Docker, xem bước 3)

Hướng dẫn cài từng phần mềm trên Windows và macOS: [`docs/cai-dat.md`](docs/cai-dat.md).

### 2. Tạo database

Ở thư mục gốc của repo, mở Docker Desktop trước rồi chạy:

```bash
cp .env.example .env          # Windows PowerShell: copy .env.example .env
docker compose up -d
```

Lần đầu (volume còn trống), Docker tự tạo database `qlsv`, chạy `database/schema.sql` rồi `database/seed.sql` (20 sinh viên, 10 học phần, 2 học kỳ, các lớp học phần, đăng ký và điểm mẫu), sau đó `database/test-db.sh` tạo database `qlsv_test` chỉ có bảng, không có dữ liệu, dùng cho JUnit. Kiểm tra bằng `docker compose ps`: service `db` phải ở trạng thái `healthy`.

| Thông tin | Giá trị mặc định |
|---|---|
| Địa chỉ từ máy thật | `localhost:5435` (đổi bằng `DB_PORT` trong `.env`) |
| Database | `qlsv` |
| Tài khoản / mật khẩu | `qlsv` / `qlsv` |
| pgAdmin | http://localhost:5050 |

Cổng mặc định là 5435 thay vì 5432 để không đụng PostgreSQL có sẵn trên máy. Tạo lại database từ đầu, lỗi hay gặp, sao lưu và khôi phục: [`docs/docker.md`](docs/docker.md).

### 3. Cấu hình kết nối `db.properties`

File [`src/main/resources/db.properties`](src/main/resources/db.properties) được đóng gói vào jar:

```properties
db.url=jdbc:postgresql://localhost:5435/qlsv
db.user=qlsv
db.password=qlsv
```

Giữ nguyên nếu không sửa `.env`. Nếu đổi cổng, tài khoản, hoặc database ở máy khác thì chọn một trong các cách (cách đứng trước được ưu tiên):

1. Biến môi trường `DB_URL`, `DB_USER`, `DB_PASSWORD`
2. File `db.properties` đặt **cùng thư mục với `qlsv.jar`**, chỉ cần ghi các khóa muốn đổi, không phải build lại
3. Sửa `src/main/resources/db.properties` rồi build lại

### 4. Build và chạy

```bash
mvn clean package                  # chạy test rồi tạo target/qlsv.jar (thêm -DskipTests để bỏ qua test)
java -jar target/qlsv.jar
```

Máy chưa cài Maven thì build bằng Docker: `docker compose run --rm maven mvn clean package`.

File `target/qlsv.jar` đã gồm mọi thư viện, chép sang máy khác có JDK 17 là chạy được. Lưu ý `mvn clean` xóa thư mục `target/`, nên muốn giữ một bản thì chép jar ra chỗ khác.

### 5. Đăng nhập

| Tên đăng nhập | Mật khẩu | Vai trò |
|---|---|---|
| `admin` | `admin123` | Giáo vụ |
| `giangvien` | `gv123` | Giảng viên |

### 6. Chạy test

```bash
mvn test                                   # database Docker phải đang chạy
mvn test -Dtest=GpaCalculatorTest          # một class
```

Test chạy trên database riêng `qlsv_test` nên không làm mất dữ liệu mẫu trong `qlsv`. Danh sách test case và kết quả: [`docs/test-cases.md`](docs/test-cases.md).

## Kế hoạch 20 ngày

Theo dõi tiến độ tại [Milestones](https://github.com/thang30102002/quan-ly-sinh-vien/milestones) và [Issues](https://github.com/thang30102002/quan-ly-sinh-vien/issues).

| Tuần | Ngày dự kiến | Công việc |
|---|---|---|
| 1 | T2 19/10 | [#1 Phân tích yêu cầu và quy tắc nghiệp vụ](https://github.com/thang30102002/quan-ly-sinh-vien/issues/1) |
| 1 | T3 20/10 | [#2 Thiết kế cơ sở dữ liệu](https://github.com/thang30102002/quan-ly-sinh-vien/issues/2) |
| 1 | T4 21/10 | [#3 Khởi tạo project Maven và kết nối CSDL](https://github.com/thang30102002/quan-ly-sinh-vien/issues/3) |
| 1 | T5 22/10 | [#4 Lớp Model và Validator](https://github.com/thang30102002/quan-ly-sinh-vien/issues/4) |
| 1 | T6 23/10 | [#5 StudentDAO](https://github.com/thang30102002/quan-ly-sinh-vien/issues/5) |
| 2 | T2 26/10 | [#6 StudentService](https://github.com/thang30102002/quan-ly-sinh-vien/issues/6) |
| 2 | T3 27/10 | [#7 Khung giao diện chính](https://github.com/thang30102002/quan-ly-sinh-vien/issues/7) |
| 2 | T4 28/10 | [#8 Giao diện quản lý sinh viên](https://github.com/thang30102002/quan-ly-sinh-vien/issues/8) |
| 2 | T5 29/10 | [#9 Quản lý học phần, học kỳ và thời khóa biểu](https://github.com/thang30102002/quan-ly-sinh-vien/issues/9) |
| 2 | T6 30/10 | [#10 Kiểm thử và refactor tuần 2](https://github.com/thang30102002/quan-ly-sinh-vien/issues/10) |
| 3 | T2 02/11 | [#11 Logic đăng ký học phần](https://github.com/thang30102002/quan-ly-sinh-vien/issues/11) |
| 3 | T3 03/11 | [#12 Giao diện đăng ký học phần](https://github.com/thang30102002/quan-ly-sinh-vien/issues/12) |
| 3 | T4 04/11 | [#13 GpaCalculator: tính điểm và quy đổi](https://github.com/thang30102002/quan-ly-sinh-vien/issues/13) |
| 3 | T5 05/11 | [#14 Nhập điểm theo lớp học phần](https://github.com/thang30102002/quan-ly-sinh-vien/issues/14) |
| 3 | T6 06/11 | [#15 GPA tích lũy và bảng điểm cá nhân](https://github.com/thang30102002/quan-ly-sinh-vien/issues/15) |
| 4 | T2 09/11 | [#16 Thống kê và báo cáo](https://github.com/thang30102002/quan-ly-sinh-vien/issues/16) |
| 4 | T3 10/11 | [#17 Xuất và nhập file](https://github.com/thang30102002/quan-ly-sinh-vien/issues/17) |
| 4 | T4 11/11 | [#18 Đăng nhập và phân quyền (tùy chọn)](https://github.com/thang30102002/quan-ly-sinh-vien/issues/18) |
| 4 | T5 12/11 | [#19 Kiểm thử tổng thể và đóng gói .jar](https://github.com/thang30102002/quan-ly-sinh-vien/issues/19) |
| 4 | T6 13/11 | [#20 Tài liệu và chuẩn bị demo](https://github.com/thang30102002/quan-ly-sinh-vien/issues/20) |
