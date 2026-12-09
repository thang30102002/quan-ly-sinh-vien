# Kịch bản demo (khoảng 8–9 phút)

Luồng chính: **thêm sinh viên → đăng ký học phần → nhập điểm → xem GPA → thống kê**. Mỗi bước có dữ liệu nhập sẵn, một lỗi cố ý để cho thấy phần mềm kiểm tra quy tắc nghiệp vụ, và kết quả cần thấy trên màn hình.

Toàn bộ kịch bản đã chạy thử trên `qlsv.jar` với dữ liệu mẫu ngày 09/12/2026; mọi thông báo ghi dưới đây là thông báo thật của phần mềm.

## Chuẩn bị (trước buổi demo 10 phút)

1. Mở Docker Desktop, bật database và **nạp lại dữ liệu mẫu** (xóa dữ liệu của lần tập trước, nên sinh viên SV2026001 chưa tồn tại):
   ```bash
   docker compose up -d
   docker compose exec -T db psql -U qlsv -d qlsv -v ON_ERROR_STOP=1 -q < database/schema.sql
   docker compose exec -T db psql -U qlsv -d qlsv -v ON_ERROR_STOP=1 -q < database/seed.sql
   ```
   Cách khác: khôi phục bản sao lưu `database/backup/backup.sql` (xem [`docker.md`](docker.md)), cho cùng kết quả.
2. Build và mở app: `mvn clean package`, rồi `java -jar target/qlsv.jar`. Nếu máy demo không có Maven thì chép sẵn file `qlsv.jar` đã build.
3. Phóng to cửa sổ app, tăng cỡ chữ máy chiếu nếu cần. Tắt thông báo của hệ điều hành.
4. Mở sẵn file này để người dẫn đọc theo.

## Phân công gợi ý

| Người | Phần |
|---|---|
| A | Mở đầu, bước 1–2 (đăng nhập, sinh viên) |
| B | Bước 3–4 (đăng ký, nhập điểm) |
| C | Bước 5–6 (bảng điểm, báo cáo), kết thúc |

## Các bước

### 0. Mở đầu (30 giây)

Giới thiệu: phần mềm desktop Java Swing + PostgreSQL 16 chạy bằng Docker, kiến trúc MVC + DAO. Phần mềm dùng cho phòng giáo vụ: quản lý sinh viên, đăng ký học phần theo lớp, nhập điểm, tính GPA, báo cáo.

### 1. Đăng nhập (30 giây)

| Thao tác | Kết quả cần thấy |
|---|---|
| Nhập `admin` / `admin123`, bấm **Đăng nhập** | Mở cửa sổ chính, tiêu đề "… - admin (Giáo vụ)" |

Nói thêm: mật khẩu chỉ lưu dạng băm BCrypt trong database.

### 2. Thêm sinh viên (1 phút 30 giây), tab **Sinh viên**

Bấm **Làm mới** cho form trống, rồi nhập:

| Ô | Giá trị |
|---|---|
| Mã SV | `SV2026001` |
| Họ tên | `Nguyễn Minh Khoa` |
| Ngày sinh | `15/08/2008` |
| Giới tính | Nam |
| Email | `khoa.nm@st.qlsv.edu.vn` |
| Số điện thoại | `0901234567` |
| Lớp sinh hoạt | `CNTT-K26A` |
| Khóa | `2026` |
| Trạng thái | Đang học |

| Thao tác | Kết quả cần thấy |
|---|---|
| (Lỗi cố ý) Sửa số điện thoại thành `123456789`, bấm **Thêm** | "Số điện thoại không hợp lệ: phải có 10 chữ số và bắt đầu bằng 0" |
| Sửa lại `0901234567`, bấm **Thêm** | "Thêm sinh viên thành công!", bảng có thêm SV2026001 |
| (Lỗi cố ý) Bấm **Thêm** lần nữa với cùng dữ liệu | "Mã sinh viên SV2026001 đã tồn tại" |
| Gõ `khoa` vào ô Tìm kiếm, bấm **Tìm kiếm** | Bảng còn 1 dòng SV2026001 |

### 3. Đăng ký học phần (2 phút), tab **Đăng ký**

Học kỳ chọn sẵn là `2026-1` (học kỳ đang mở đăng ký). Gõ `sv2026001` (chữ thường cũng được) vào ô Mã sinh viên, bấm **Tìm**.

Lần lượt chọn từng lớp ở bảng "Lớp có thể đăng ký" rồi bấm **Đăng ký →**:

| Lớp | Lịch học | Kết quả cần thấy | Tín chỉ sau đó |
|---|---|---|---|
| `IT102-01` | Thứ 2 tiết 1–3, Thứ 4 tiết 1–2 | Đăng ký được | 3 / 12 |
| `IT201-01` | Thứ 2 tiết 3–5 | **Bị từ chối:** "Trùng lịch với lớp IT102-01: Thứ 2, tiết 1–3, phòng A201" (BR-22) | 3 / 12 |
| `IT202-01` | Thứ 2 tiết 4–6 | Đăng ký được: tiết 4–6 chỉ **kề** tiết 1–3, không tính là trùng | 6 / 12 |
| `IT301-01` | Thứ 6 tiết 1–3 | **Bị từ chối:** "Lớp học phần IT301-01 đã đủ sĩ số (3/3)" (BR-25) | 6 / 12 |
| `MATH102-01` | Thứ 3 tiết 1–3 | Đăng ký được | 9 / 12 |
| `PE101-01` | Chủ nhật tiết 1–2 | Đăng ký được (1 tín chỉ) | 10 / 12 |
| `IT101-01` | Thứ 4 tiết 7–9 | **Bị từ chối:** "Vượt quá 12 tín chỉ trong học kỳ 2026-1 (hiện có 10, thêm 3)" (BR-04) | 10 / 12 |

Chỉ vào lưới **Thời khóa biểu tuần** phía dưới: các lớp vừa đăng ký hiện đúng thứ, tiết, phòng.

![Đăng ký xong](images/demo-dang-ky.png)

### 4. Nhập điểm (1 phút 30 giây), tab **Nhập điểm**

Chọn học kỳ `2026-1`, lớp `IT102-01`. Ở dòng SV2026001:

| Thao tác | Kết quả cần thấy |
|---|---|
| (Lỗi cố ý) Gõ `abc` vào ô Chuyên cần, Enter | "Điểm chuyên cần phải là số trong khoảng 0 đến 10", ô viền đỏ |
| (Lỗi cố ý) Sửa thành `11`, Enter | "Điểm chuyên cần phải từ 0 đến 10" |
| Nhập Chuyên cần `8`, Giữa kỳ `7.5`, Cuối kỳ `9` | Tổng kết tự hiện **8.5**, điểm chữ **A**, hệ 4 **4.0**, kết quả Đạt |
| Bấm **Lưu điểm** | "Đã lưu điểm cho 1 sinh viên lớp IT102-01 thành công!" |

Giải thích ca làm tròn: 8 × 0.1 + 7.5 × 0.3 + 9 × 0.6 = **8.45**, làm tròn nửa lên thành **8.5** nên được A. Nếu tính bằng `double` thì kết quả bị lưu thành 8.4499… và ra B+.

![Nhập điểm IT102-01](images/demo-nhap-diem.png)

Chọn lớp `IT202-01`, dòng SV2026001 nhập `7`, `6`, `5.5` → tổng kết **5.8**, **C**, hệ 4 **2.0**. Bấm **Lưu điểm**.

### 5. Xem GPA (1 phút), tab **Bảng điểm**

Bấm **Làm mới** để danh sách có sinh viên mới, chọn `SV2026001 - Nguyễn Minh Khoa`.

| Kết quả cần thấy | Giải thích |
|---|---|
| Học kỳ 2026-1: IT102-01 A (4.0), IT202-01 C (2.0); MATH102-01, PE101-01 "Chưa có điểm" | Môn chưa có điểm không tính vào GPA |
| GPA học kỳ **3.00**, "Đạt 6/10 tín chỉ", xếp loại **Khá** | (4.0 × 3 + 2.0 × 3) / 6 = 3.00 |
| GPA tích lũy **3.00**, tín chỉ tích lũy **6**, xếp loại **Khá** | Khá là GPA từ 2.50 đến 3.19 |

![Bảng điểm SV2026001](images/demo-bang-diem.png)

Nếu còn thời gian, chọn `SV2024002`: học kỳ 2025-2 có IT101 = 3.95 → 4.0 (D, đạt) và MATH101 = 8.45 → 8.5 (A), GPA 2.71.

### 6. Thống kê (1 phút), tab **Báo cáo**

| Thao tác | Kết quả cần thấy |
|---|---|
| Mở tab (mặc định học kỳ `2025-2`, học kỳ gần nhất đã kết thúc) | Top 10 theo GPA: SV2024001 đứng đầu với 3.50 |
| Bấm lần lượt các tab con **Phân bố xếp loại**, **Đạt / trượt**, **Cảnh báo học vụ** | Số sinh viên theo xếp loại, tỉ lệ đạt từng lớp, sinh viên GPA dưới 1.00 |
| Bấm **Làm mới**, chọn học kỳ `2026-1` | Top theo GPA có SV2026001 với 3.00; Đạt / trượt: IT102-01 và IT202-01 mỗi lớp 1 sinh viên đạt |
| (Tùy chọn) Tab **Nhập điểm** hoặc **Bảng điểm**, bấm **Xuất Excel** | Lưu file `.xlsx`, mở bằng Excel thấy đúng tiếng Việt |

### 7. Kết thúc (30 giây)

Tóm tắt: 26 quy tắc nghiệp vụ có mã BR, 643 test tự động, chạy bằng một file `qlsv.jar`. Hạn chế: chưa phân quyền theo vai trò, chưa nhập danh sách sinh viên từ file.

## Nếu có sự cố

| Sự cố | Cách xử lý |
|---|---|
| App báo "không kết nối được tới CSDL" | Database chưa chạy: `docker compose up -d`, đợi khoảng 10 giây rồi bấm **Làm mới**. Không cần mở lại app |
| Thêm SV2026001 báo "đã tồn tại" ngay lần đầu | Chưa nạp lại dữ liệu mẫu. Dùng mã `SV2026002`, hoặc chạy lại bước Chuẩn bị 1 |
| Bảng điểm hoặc báo cáo không thấy sinh viên mới | Bấm **Làm mới** ở tab đó |
| Docker trên máy demo không chạy được | Dùng ảnh chụp màn hình trong [`bao-cao.md`](bao-cao.md) mục 7 để trình bày |

## Sau buổi demo

Nạp lại dữ liệu mẫu (bước Chuẩn bị 1) để database về trạng thái ban đầu cho lần tập hoặc chấm bài sau.
