# Test case: kiểm thử tổng thể (#19)

Tài liệu ghi các ca kiểm thử của phần mềm, kết quả chạy thực tế và ca nào đạt. Quy tắc nghiệp vụ lấy theo [`yeu-cau.md`](yeu-cau.md) (mã BR-xx).

**Lần chạy gần nhất:** 09/12/2026, nhánh `feature/19-kiem-thu-dong-goi-jar` (commit `6392966`), macOS, JDK 17.0.19, PostgreSQL 16 chạy bằng Docker (cổng 5435).

| Hạng mục | Kết quả |
|---|---|
| `mvn clean test` | **643 test, 0 lỗi, 0 bỏ qua** (39 class test) |
| `mvn clean package` | Ra `target/qlsv.jar` (khoảng 21 MB, gồm cả thư viện), manifest có `Main-Class: com.qlsv.Main` |
| `java -jar qlsv.jar` ở thư mục khác | Mở cửa sổ đăng nhập, đăng nhập `admin`/`admin123` được, cửa sổ chính tải 20 sinh viên |
| Tắt database khi app đang chạy | Báo lỗi tiếng Việt, app không tắt. Bật lại database thì dùng tiếp bình thường |

## Cách đọc và chạy lại

- **Kiểm bằng:** tên test JUnit dạng `Class#method` (chạy lại: `mvn test -Dtest=Class#method`), hoặc **Chạy jar** nếu kiểm trên app thật (xem [mục 4](#4-đóng-gói-và-môi-trường)).
- Test Controller dựng panel Swing thật, gõ vào ô rồi gọi đúng hàm mà nút bấm gọi, sau đó đọc hộp thoại hiện ra. Vì vậy các ca "để trống", "gõ chữ vào ô số" đều được kiểm như khi người dùng thao tác.
- Test DAO chạy trên database `qlsv_test` (xem [`docker.md`](docker.md)); không đụng tới dữ liệu mẫu trong `qlsv`.
- Thông báo trong code có mã BR, ví dụ "(BR-18)". Hộp thoại hiển thị cho người dùng thì bỏ mã này đi.
- **Đạt?** ✅ là đã chạy và đúng như mong đợi; ⬜ là chưa chạy (xem [mục 5](#5-việc-còn-phải-làm-thủ-công)).

## 1. Đăng nhập (UC01)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-DN-01 | Đăng nhập | `admin` / `admin123` | Vào cửa sổ chính, tiêu đề có "admin (Giáo vụ)" | Như mong đợi | ✅ | `LoginControllerTest#dangNhapDung_moCuaSoChinhVoiTaiKhoanVuaDangNhap`, Chạy jar |
| TC-DN-02 | Đăng nhập | `  Admin ` (khoảng trắng, chữ hoa) / `admin123` | Vẫn đăng nhập được | Như mong đợi | ✅ | `AuthServiceTest#login_tenCoKhoangTrangVaChuHoa_vanDangNhapDuoc` |
| TC-DN-03 | Đăng nhập | Sai mật khẩu; hoặc tên không tồn tại | Cùng một thông báo "Tên đăng nhập hoặc mật khẩu không đúng", xóa ô mật khẩu | Như mong đợi | ✅ | `AuthServiceTest#login_tenKhongTonTai_baoLoiGiongSaiMatKhau`, `LoginControllerTest#dangNhapSai_baoLoiVaKhongVaoDuoc` |
| TC-DN-04 | Để trống | Tên trống; hoặc mật khẩu trống | "Vui lòng nhập tên đăng nhập" / "Vui lòng nhập mật khẩu", giữ mật khẩu đã gõ | Như mong đợi | ✅ | `LoginControllerTest#boTrongTenDangNhap_baoLoiVaGiuMatKhauDaGo`, `AuthServiceTest#login_boTrongMatKhau_nemValidationException` |
| TC-DN-05 | Ký tự đặc biệt (SQL injection) | Tên `zz_giaovu' --`; mật khẩu `' OR '1'='1` | Không đăng nhập được | Như mong đợi | ✅ | `UserDAOImplTest#dangNhap_chuoiSqlInjection_khongVaoDuoc` |
| TC-DN-06 | Mật khẩu lưu an toàn | Tạo tài khoản | Chỉ lưu chuỗi băm BCrypt; CSDL từ chối mật khẩu thô | Như mong đợi | ✅ | `AuthServiceTest#hashPassword_khongLuuMatKhauTho_vaMoiLanMotMuoiKhac`, `UserDAOImplTest#insert_matKhauTho_biCsdlChan` |
| TC-DN-07 | Database tắt | Đăng nhập khi database không chạy | "Lỗi CSDL khi đăng nhập: không kết nối được tới CSDL. Hãy kiểm tra database đã bật chưa…" | Như mong đợi | ✅ | `ServiceSupportTest#dangNhap_khiDatabaseTat_baoKhongKetNoiDuoc`, Chạy jar |

## 2. Sinh viên, học phần, học kỳ (#76)

### 2.1. Sinh viên (UC02, UC03)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-SV-01 | Thêm sinh viên | Mã `  sv2026001 `, họ tên `  Nguyễn Văn An  `, email toàn khoảng trắng | Lưu mã `SV2026001`, họ tên bỏ khoảng trắng hai đầu, email để trống, trạng thái *Đang học* | Như mong đợi | ✅ | `StudentServiceTest#add_hopLe_luuVaChuanHoaDuLieu` |
| TC-SV-02 | Để trống | Lần lượt bỏ trống mã, họ tên (hoặc chỉ gõ dấu cách), ngày sinh, lớp, khóa | "Vui lòng điền đầy đủ các thông tin bắt buộc * trước khi tiếp tục" | Như mong đợi | ✅ | `StudentControllerTest#onAddStudent_thieuThongTinBatBuoc_baoDienDayDu`, `#onUpdateStudent_xoaTrangHoTen_baoDienDayDu` |
| TC-SV-03 | Để trống ô không bắt buộc | Bỏ trống email và số điện thoại | Thêm được | Như mong đợi | ✅ | `StudentControllerTest#onAddStudent_boTrongEmailVaSdt_vanThemDuoc` |
| TC-SV-04 | Sai định dạng mã (BR-01) | `SV123`, `SV26001`, `2026001`, `SV20260001` | Báo "Mã sinh viên không hợp lệ: phải có dạng SV + 7 chữ số…" | Như mong đợi | ✅ | `StudentServiceTest#add_maSaiDinhDang_nemValidationException`, `ValidatorTest#testStudentCode` |
| TC-SV-05 | Trùng mã (BR-01) | Thêm `SV2026001` đã có | "Mã sinh viên SV2026001 đã tồn tại" | Như mong đợi | ✅ | `StudentServiceTest#add_maTrung_nemBusinessException`, `StudentControllerTest#onAddStudent_trungMaSV_baoLoi` |
| TC-SV-06 | Không sửa mã (BR-01) | Sửa sinh viên sang mã khác | Bị chặn; ô mã khóa lại khi chọn dòng | Như mong đợi | ✅ | `StudentServiceTest#update_doiSangMaChuaTonTai_cungBiChan`, `StudentControllerTest#onRowSelected_khiChonDong_dienDuLieuVaKhoaMaSV` |
| TC-SV-07 | Khóa không khớp mã (BR-01) | Mã `SV2026008`, khóa 2025 | Báo lỗi BR-01 | Như mong đợi | ✅ | `StudentServiceTest#add_khoaKhongKhopNamTrongMa_nemValidationException` |
| TC-SV-08 | Chữ trong ô số | Gõ `abc` vào ô Khóa | Báo "Khóa … không hợp lệ", không lưu | Như mong đợi | ✅ | `StudentControllerTest#onAddStudent_khoaKhongPhaiSo_baoLoi` |
| TC-SV-09 | Họ tên quá dài (BR-17) | 101 ký tự (100 ký tự vẫn hợp lệ) | Báo "Họ tên tối đa 100 ký tự" | Như mong đợi | ✅ | `ValidatorTest#testFullName` |
| TC-SV-10 | Ký tự đặc biệt trong họ tên | `O'Brien "Nam"; DROP TABLE students; -- <b>&</b> 😀` | BR-17 không cấm ký tự nên lưu được; đọc lại đúng nguyên văn, bảng không bị ảnh hưởng | Như mong đợi | ✅ | `StudentDAOImplTest#insert_hoTenCoKyTuDacBiet_luuVaDocLaiNguyenVen` |
| TC-SV-11 | Email, số điện thoại sai (BR-17) | Email `cuc@@example`, `sinhvien@gmail`; SĐT `1234567890`, `091234567`, `091234567a` | Báo đúng trường bị sai | Như mong đợi | ✅ | `StudentServiceTest#add_emailSai_nemValidationException`, `#add_soDienThoaiSai_nemValidationException` |
| TC-SV-12 | Ngày sinh (BR-17) | `31/02/2006`, `2006-05-01`, `abc`, chưa đủ 16 tuổi, `31/12/1899`, `01/01/2101` | Báo ngày không tồn tại / sai định dạng / chưa đủ tuổi / năm ngoài khoảng | Như mong đợi | ✅ | `FormInputsTest#readDate_ngayKhongTonTai_baoKhongTonTai`, `#readDate_saiDinhDang_baoDinhDang`, `#readDate_namNgoaiKhoang_baoKhoangNam`, `StudentServiceTest#add_chuaDu16Tuoi_nemValidationException` |
| TC-SV-13 | Xóa sinh viên đã có điểm (BR-14) | Xóa sinh viên có điểm thành phần | Không xóa, chuyển sang *Thôi học* | Như mong đợi | ✅ | `StudentServiceTest#delete_sinhVienDaCoDiem_chuyenDroppedKhongXoa`, `StudentControllerTest#onDeleteStudent_daCoDiem_chuyenThoiHoc` |
| TC-SV-14 | Xóa sinh viên chưa có điểm (BR-14) | Xóa, bấm Có | Xóa hẳn cùng các đăng ký. Bấm Không thì giữ nguyên | Như mong đợi | ✅ | `StudentControllerTest#onDeleteStudent_xacNhan_chuaCoDiem_xoaHan`, `#onDeleteStudent_tuChoiXacNhan_khongXoa` |
| TC-SV-15 | Chưa chọn dòng | Bấm Sửa/Xóa khi chưa chọn | Cảnh báo chọn dòng | Như mong đợi | ✅ | `StudentControllerTest#onUpdateStudent_khiChuaChon_canhBao`, `#onDeleteStudent_khiChuaChon_canhBao` |
| TC-SV-16 | Tìm kiếm (UC03) | `nguyễn` (không phân biệt hoa thường), mã, lọc theo lớp | Ra đúng sinh viên | Như mong đợi | ✅ | `StudentDAOImplTest#search_theoTenTiengVietCoDauVaKhongPhanBietHoaThuong`, `#search_ketHopTuKhoaVaLop` |
| TC-SV-17 | Tìm kiếm ký tự đặc biệt | `%`, `_`, `' OR 1=1 --` | Không lỗi, không trả về toàn bộ bảng | Như mong đợi | ✅ | `StudentDAOImplTest#search_kyTuDacBietLike` |

### 2.2. Học phần (UC04)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-HP-01 | Thêm học phần | Mã `  it101 `, tên `  Nhập môn lập trình `, 3 tín chỉ | Lưu mã `IT101`, tên bỏ khoảng trắng hai đầu | Như mong đợi | ✅ | `CourseServiceTest#add_hopLe_chuanHoaVaLuu` |
| TC-HP-02 | Để trống | Bỏ trống mã/tên | "Vui lòng điền đầy đủ các thông tin bắt buộc *…" | Như mong đợi | ✅ | `CourseControllerTest#onAdd_thieuThongTinBatBuoc_baoDienDayDu`, `#onUpdate_xoaTrangOBatBuoc_baoDienDayDu` |
| TC-HP-03 | Sai định dạng mã (BR-02) | `I101`, `IT10`, `ABCDE101`, `IT-101` | Báo "Mã học phần không hợp lệ…" | Như mong đợi | ✅ | `CourseServiceTest#add_maSaiDinhDang_nemValidationException`, `ValidatorTest#testCourseCode` |
| TC-HP-04 | Số âm, số 0, quá 6 tín chỉ (BR-18) | `-1`, `0`, `7` | "Số tín chỉ phải từ 1 đến 6"; `1` và `6` hợp lệ | Như mong đợi | ✅ | `CourseServiceTest#add_tinChiNgoai1Den6_nemValidationException`, `#add_tinChiBien1Va6_hopLe`, `CourseControllerTest#onAdd_goTinChiNgoaiKhoang_baoDungKhoangBR18` |
| TC-HP-05 | Số lẻ, chữ trong ô tín chỉ | `3,5`, `3.5`, `abc` | "Số tín chỉ không hợp lệ" | Như mong đợi | ✅ | `CourseControllerTest#onAdd_goTinChiSoLe_baoKhongHopLe`, `SpinnerInputTest#boDocCuaO_chiNhanSoNguyenTrongKhoang_moiNgonNgu` |
| TC-HP-06 | Tên quá dài | 151 ký tự | Báo lỗi độ dài | Như mong đợi | ✅ | `CourseServiceTest#add_tenQua150KyTu_nemValidationException` |
| TC-HP-07 | Trùng mã (BR-02) | Thêm/sửa sang mã đã có | "Mã học phần … đã tồn tại" | Như mong đợi | ✅ | `CourseServiceTest#add_maTrung_nemBusinessException`, `#update_doiMaSangMaDaCo_nemBusinessException` |
| TC-HP-08 | Xóa học phần đã mở lớp (BR-16) | Xóa học phần có lớp học phần | "Không xóa được học phần … hãy xóa các lớp của học phần này trước" | Như mong đợi | ✅ | `CourseServiceTest#delete_daMoLopChuaAiDangKy_nemBusinessException`, `#delete_daCoDangKy_nemBusinessExceptionBR16` |
| TC-HP-09 | Đổi tín chỉ khi đã có đăng ký | Đổi số tín chỉ của học phần đã có sinh viên đăng ký | Bị chặn (sẽ làm sai giới hạn 12 tín chỉ, BR-04) | Như mong đợi | ✅ | `CourseServiceTest#update_doiTinChiKhiDaCoDangKy_nemBusinessException` |
| TC-HP-10 | Tìm kiếm ký tự đặc biệt | `%_` | Không lỗi, 0 dòng | Như mong đợi | ✅ | `CourseControllerTest#onSearch_kyTuDacBiet_khongLoi` |

### 2.3. Học kỳ (UC05)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-HK-01 | Thêm học kỳ | `2026-1`, 07/09/2026 – 15/01/2027 | Lưu được | Như mong đợi | ✅ | `SemesterServiceTest#add_hopLe_luuVaChuanHoa` |
| TC-HK-02 | Sai định dạng mã (BR-03) | `2026-4`, `26-1`, `2026/1` | Báo "Mã học kỳ không hợp lệ…" | Như mong đợi | ✅ | `SemesterServiceTest#add_maSaiDinhDang_nemValidationException`, `ValidatorTest#testSemesterCode` |
| TC-HK-03 | Để trống | Thiếu tên hoặc ngày | Báo điền đầy đủ | Như mong đợi | ✅ | `SemesterControllerTest#onAdd_thieuThongTinBatBuoc_baoDienDayDu`, `SemesterServiceTest#add_thieuNgay_nemValidationException` |
| TC-HK-04 | Ngày sai định dạng | `2027-09-07` | Báo "… không đúng định dạng dd/MM/yyyy" | Như mong đợi | ✅ | `SemesterControllerTest#onAdd_ngaySaiDinhDang_baoLoi` |
| TC-HK-05 | Ngày kết thúc (BR-19) | Kết thúc trước hoặc bằng ngày bắt đầu | "Ngày kết thúc học kỳ phải sau ngày bắt đầu"; sau 1 ngày thì hợp lệ | Như mong đợi | ✅ | `SemesterServiceTest#add_ngayKetThucBangNgayBatDau_nemValidationException`, `#add_ngayKetThucSauBatDauMotNgay_hopLe` |
| TC-HK-06 | Hai học kỳ cùng mở (BR-26) | Mở học kỳ thứ hai khi đã có học kỳ mở | "Mỗi lúc chỉ một học kỳ được mở đăng ký…" | Như mong đợi | ✅ | `SemesterServiceTest#add_moKhiDaCoHocKyKhacMo_nemBusinessExceptionBR26`, `SemesterControllerTest#onAdd_haiHocKyCungMo_baoLoiBR26` |
| TC-HK-07 | Xóa học kỳ đang dùng (BR-16) | Xóa học kỳ đã mở lớp | Bị chặn, báo xóa lớp trước | Như mong đợi | ✅ | `SemesterServiceTest#delete_daMoLop_nemBusinessException`, `SemesterControllerTest#onDelete_daCoSinhVienDangKy_baoLoiBR16` |

### 2.4. Lớp học phần và thời khóa biểu (UC12)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-LHP-01 | Mở nhiều lớp một học phần | `IT101-01`, `IT101-02` cùng học kỳ | Hợp lệ | Như mong đợi | ✅ | `ClassSectionServiceTest#add_motHocPhanNhieuLopTrongHocKy_hopLe` |
| TC-LHP-02 | Mã lớp (BR-24) | `IT101-1`; tiền tố khác mã học phần; trùng mã trong học kỳ | Báo lỗi tương ứng; cùng mã ở học kỳ khác thì hợp lệ | Như mong đợi | ✅ | `ClassSectionServiceTest#add_maSaiDinhDang_nemValidationException`, `#add_tienToKhongKhopMaHocPhan_nemValidationException`, `#add_maTrungTrongHocKy_nemBusinessExceptionBR24` |
| TC-LHP-03 | Sĩ số âm hoặc 0 (BR-25) | `-5`, `0` | "Sĩ số tối đa phải là số nguyên lớn hơn 0"; `1` hợp lệ | Như mong đợi | ✅ | `ClassSectionServiceTest#add_siSoKhongDuong_nemValidationException`, `#add_siSo1_hopLe`, `FormInputsTest#readPositiveInt_khongDuong_baoLonHon0` |
| TC-LHP-04 | Giảm sĩ số dưới số đã đăng ký | Sĩ số 29 khi đã có 30 sinh viên (bằng 30 thì hợp lệ) | Bị chặn | Như mong đợi | ✅ | `ClassSectionServiceTest#update_siSoNhoHonSoDaDangKy_nemBusinessExceptionBR25`, `#update_siSoBangSoDaDangKy_hopLe` |
| TC-LHP-05 | Buổi học sai (BR-21) | Thứ 0, 1 hoặc 9; tiết 0 hoặc 13; tiết 5–4 (bắt đầu > kết thúc) | Báo đúng lỗi | Như mong đợi | ✅ | `ScheduleServiceTest#add_thuNgoaiKhoang_nemValidationException`, `#add_tietSai_nemValidationException` |
| TC-LHP-06 | Buổi trùng trong một lớp (BR-21) | Thêm Thứ 2 tiết 3–5 khi lớp có Thứ 2 tiết 1–3 | Bị chặn; tiết 4–6 (kề nhau) thì hợp lệ | Như mong đợi | ✅ | `ScheduleServiceTest#add_trungBuoiCungLop_nemBusinessException`, `#add_keNhauCungLop_hopLe` |
| TC-LHP-07 | Xóa buổi cuối cùng (BR-21) | Xóa buổi duy nhất của lớp | Bị chặn | Như mong đợi | ✅ | `ScheduleServiceTest#delete_buoiCuoiCung_nemBusinessExceptionBR21` |
| TC-LHP-08 | Đổi lịch gây trùng cho sinh viên (BR-23) | Thêm buổi làm trùng lịch sinh viên đã đăng ký | Bị chặn, liệt kê sinh viên bị trùng | Như mong đợi | ✅ | `ScheduleServiceTest#add_trungLichSinhVienDaDangKy_nemBusinessExceptionBR23VaLietKeSinhVien` |
| TC-LHP-09 | Xóa lớp đã có đăng ký (BR-16) | Xóa lớp có sinh viên | "Không xóa được lớp học phần vì đã có sinh viên đăng ký" | Như mong đợi | ✅ | `ClassSectionServiceTest#delete_daCoDangKy_nemBusinessExceptionBR16` |

## 3. Đăng ký, điểm, báo cáo (#77)

### 3.1. Đăng ký và hủy đăng ký (UC06, UC07)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-DK-01 | Tìm sinh viên | `  sv2026001 `; để trống; mã không có | Tìm thấy; "nhập mã"; "không tìm thấy" | Như mong đợi | ✅ | `EnrollmentControllerTest#timSinhVien_maChuThuongCoKhoangTrang_vanTimThay`, `#timSinhVien_deTrong_nhacNhapMa`, `#timSinhVien_khongCo_baoLoi` |
| TC-DK-02 | Đăng ký hợp lệ | Lớp còn chỗ, không trùng | Lớp chuyển sang bảng "đã đăng ký", cập nhật tín chỉ và thời khóa biểu | Như mong đợi | ✅ | `EnrollmentControllerTest#dangKy_hopLe_chuyenSangBangDaDangKy_capNhatTinChiVaThoiKhoaBieu` |
| TC-DK-03 | Đúng 12 tín chỉ (BR-04) | Lần lượt đăng ký 3 + 3 + 4 + 2 tín chỉ | Hợp lệ | Như mong đợi | ✅ | `EnrollmentServiceTest#register_dung12TinChi_hopLeBR04`, `EnrollmentControllerTest#dangKy_dung12TinChi_hopLeBR04` |
| TC-DK-04 | Vượt 12 tín chỉ (BR-04) | Đang 10, thêm 3 | "Vượt quá 12 tín chỉ trong học kỳ … (hiện có 10, thêm 3)" | Như mong đợi | ✅ | `EnrollmentServiceTest#register_dang10TinChiThem3_nemBusinessExceptionBR04` |
| TC-DK-05 | Trùng môn (BR-05) | Cùng lớp; hoặc lớp khác của cùng học phần trong học kỳ | Bị chặn | Như mong đợi | ✅ | `EnrollmentServiceTest#register_trungLopDaDangKy_nemBusinessExceptionBR05`, `#register_trungMonKhacLopTrongHocKy_nemBusinessExceptionBR05` |
| TC-DK-06 | Học lại ở học kỳ khác (BR-06) | Đăng ký lại môn đã học | Hợp lệ | Như mong đợi | ✅ | `EnrollmentServiceTest#register_hocLaiMonOHocKyKhac_hopLeBR06` |
| TC-DK-07 | Trùng lịch (BR-22) | Đã có Thứ 2 tiết 1–3, thêm Thứ 2 tiết 3–5 | "Trùng lịch với lớp …" | Như mong đợi | ✅ | `EnrollmentServiceTest#register_trungLichThuHaiTiet13Va35_nemBusinessExceptionBR22`, `EnrollmentControllerTest#dangKy_trungLich_baoLoiBR22` |
| TC-DK-08 | Kề lịch, khác thứ (BR-22) | Thứ 2 tiết 4–6; Thứ 3 tiết 1–3 | Hợp lệ | Như mong đợi | ✅ | `EnrollmentServiceTest#register_keLichVaKhacThu_hopLeBR22`, `EnrollmentControllerTest#dangKy_lichKeNhau_hopLeBR22` |
| TC-DK-09 | Lớp đầy (BR-25) | Lớp đủ sĩ số | "Lớp học phần … đã đủ sĩ số (n/n)" | Như mong đợi | ✅ | `EnrollmentServiceTest#register_lopDuSiSo_nemBusinessExceptionBR25` |
| TC-DK-10 | Nhiều người cùng lúc (BR-25, BR-22) | Nhiều sinh viên cùng đăng ký chỗ cuối; một sinh viên đăng ký nhiều lớp trùng lịch cùng lúc | Không vượt sĩ số; chỉ một lớp được nhận | Như mong đợi | ✅ | `EnrollmentServiceConcurrencyTest` (chạy trên `qlsv_test`) |
| TC-DK-11 | Sinh viên không *Đang học* (BR-07) | Sinh viên *Bảo lưu*, *Thôi học*, *Tốt nghiệp* | Bị chặn | Như mong đợi | ✅ | `EnrollmentServiceTest#register_sinhVienKhongDangHoc_nemBusinessExceptionBR07` |
| TC-DK-12 | Học kỳ đã đóng (BR-26) | Đăng ký/hủy ở học kỳ đóng | Nút bị tắt; gọi thẳng service thì báo không mở đăng ký | Như mong đợi | ✅ | `EnrollmentControllerTest#hocKyDong_tatNutDangKyVaHuyBR26`, `EnrollmentServiceTest#cancel_hocKyDaDong_nemBusinessExceptionBR26` |
| TC-DK-13 | Hủy khi đã có điểm (BR-15) | Hủy lớp đã có điểm thành phần | "Không thể hủy đăng ký học phần đã có điểm" | Như mong đợi | ✅ | `EnrollmentServiceTest#cancel_daCoDiemThanhPhan_nemBusinessExceptionBR15` |
| TC-DK-14 | Chưa chọn | Bấm Đăng ký khi chưa chọn sinh viên/lớp | Nhắc chọn | Như mong đợi | ✅ | `EnrollmentControllerTest#dangKy_chuaChonSinhVien_nhacChonSinhVien`, `#dangKy_chuaChonLop_nhacChonLop` |
| TC-DK-15 | Gõ mã khác mà chưa bấm Tìm | Đổi ô mã sau khi đã chọn sinh viên | Không đăng ký nhầm cho sinh viên cũ | Như mong đợi | ✅ | `EnrollmentControllerTest#goMaKhacMaChuaBamTim_tuChoiDangKy` |

### 3.2. Nhập điểm và GPA (UC08, UC09)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-DI-01 | Chữ trong ô điểm (BR-08) | `abc` | Báo "… phải là số trong khoảng 0 đến 10", không ghi đè điểm cũ | Như mong đợi | ✅ | `GradeTableModelTest#nhapSaiGiaTri_nemValidationExceptionVaKhongGhiDe`, `GradeServiceTest#parseScore_kiemTraDinhDangVaBienBR08` |
| TC-DI-02 | Điểm âm, quá 10 (BR-08) | `-0.1`, `-1`, `10.1`, `10.5`, `11` | Bị từ chối; `0` và `10` hợp lệ | Như mong đợi | ✅ | `GpaCalculatorTest#calcTotal_diemNgoaiKhoang_nemValidationException_BR08`, `GradeServiceTest#parseScore_kiemTraDinhDangVaBienBR08` |
| TC-DI-03 | Hơn 1 chữ số thập phân (BR-08) | `8.25`, `7.25` | "… chỉ được có tối đa 1 chữ số thập phân" | Như mong đợi | ✅ | `GpaCalculatorTest#calcTotal_hon1ChuSoThapPhan_nemValidationException_BR08` |
| TC-DI-04 | Ô đang sửa có giá trị sai | Gõ `11` rồi bấm Lưu ngay | Báo lỗi, không lưu dòng nào | Như mong đợi | ✅ | `GradeControllerTest#onSave_oDangSuaKhongHopLe_baoLoiNgayVaKhongLuu`, `#onSave_duLieuTrongBangSai_khongLuuDongNao` |
| TC-DI-05 | Để trống điểm (BR-08, BR-09) | Mới có điểm chuyên cần | Chưa tính tổng kết, chữ, hệ 4 | Như mong đợi | ✅ | `GpaCalculatorTest#calcTotal_chuaDuBaDiem_traVeNull_BR09`, `GradeTableModelTest#xoaMotDiemThanhPhan_xoaTongKetChuVaHe4` |
| TC-DI-06 | Làm tròn nửa lên (BR-09) | Tổng kết 8.45; 3.95 | 8.5 (A); 4.0 (D, đạt) | Như mong đợi | ✅ | `GpaCalculatorTest#calcTotal_tinhDungCongThucVaLamTronNuaLen_BR09`, `#quyDoi_dungDiemSauKhiLamTron_BR10` |
| TC-DI-07 | Quy đổi chữ, hệ 4 (BR-10) | Các mốc trong bảng 5.2 | Đúng chữ và hệ 4 | Như mong đợi | ✅ | `GpaCalculatorTest#quyDoi_cacMocTrongBang_BR10` |
| TC-DI-08 | Lưu cả lớp | Một dòng sai giữa nhiều dòng đúng | Không lưu dòng nào (rollback) | Như mong đợi | ✅ | `GradeServiceTest#saveSectionGrades_motDongSai_rollbackVaKhongLuuDongNao` |
| TC-DI-09 | Học lại (BR-12) | Lần 1: 3.0 (F), lần 2: 6.0 (C) | GPA tích lũy chỉ tính lần 2 | Như mong đợi | ✅ | `TranscriptServiceTest#hocLaiSauKhiTruot_chiTinhLanCaoNhat_BR12` |
| TC-DI-10 | GPA (BR-13) | Chưa có điểm; toàn F; có môn F | Để trống (không phải 0); 0.00; F tính vào GPA, không cộng tín chỉ tích lũy | Như mong đợi | ✅ | `GpaCalculatorTest#calcGpa_chuaMonNaoCoDiemTongKet_traVeNullChuKhongPhai0_BR13`, `#calcGpa_toanDiemF_bang0ChuKhongPhaiNull_BR13`, `TranscriptServiceTest#seed_SV2024005_monF_tinhGpaNhungKhongCongTinChi_BR11_BR13` |
| TC-DI-11 | Còn điểm chưa lưu | Đổi lớp/làm mới khi chưa lưu | Hỏi xác nhận; chọn Không thì giữ nguyên | Như mong đợi | ✅ | `GradeControllerTest#doiLop_conDiemChuaLuu_chonKhongThiChonLaiLopCu`, `#taiLai_conDiemChuaLuu_chonKhongThiGiuNguyen` |

### 3.3. Thống kê, báo cáo, xuất nhập file (UC10, UC11)

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-BC-01 | Báo cáo trên dữ liệu mẫu | Học kỳ trong `seed.sql` | Top N, phân bố xếp loại, cảnh báo học vụ, tỉ lệ đạt/trượt khớp tính tay | Như mong đợi | ✅ | `ReportServiceTest#seed_top5TheoGpaHocKy`, `#seed_phanBoXepLoai`, `#seed_datTruotTheoLopHocPhan_BR11` |
| TC-BC-02 | N sai | `0`; gõ `abc` vào ô N | Báo lỗi, giữ nguyên bảng | Như mong đợi | ✅ | `ReportServiceTest#topN_nNhoHon1_baoLoi`, `ReportControllerTest#nhapNSai_baoLoi_giuNguyenBang` |
| TC-BC-03 | Ngưỡng cảnh báo sai | `-1`, `5`, `4.01`, `abc`, để trống | Báo lỗi, giữ nguyên bảng | Như mong đợi | ✅ | `ReportServiceTest#nguongCanhBao_saiDinhDangHoacNgoaiKhoang_baoLoi`, `ReportControllerTest#nhapNguongSai_baoLoi_giuNguyenBang` |
| TC-BC-04 | Học kỳ chưa có điểm (BR-13) | Học kỳ mới | Bảng trống, GPA và tỉ lệ để trống | Như mong đợi | ✅ | `ReportServiceTest#hocKyChuaCoDiem_bangTrong_gpaVaTiLeDeTrong_BR13` |
| TC-BC-05 | Xuất Excel | Bảng điểm lớp, bảng điểm cá nhân, danh sách sinh viên | Tiếng Việt đúng, điểm là số, giữ số 0 đầu SĐT | Như mong đợi | ✅ | `ExcelExportServiceTest` |
| TC-BC-06 | Xuất vào thư mục không tồn tại | Đường dẫn sai | Báo lỗi tiếng Việt | Như mong đợi | ✅ | `ExcelExportServiceTest#thuMucKhongTonTai_nemBusinessExceptionTiengViet`, `GradeControllerTest#onExport_khongGhiDuocFile_baoLoi` |
| TC-BC-07 | Nhập điểm từ Excel lỗi | File không phải Excel; thiếu cột; dòng điểm sai; file của lớp khác | Báo lỗi tiếng Việt; dòng đúng vẫn đọc, dòng sai báo số dòng; file lớp khác bị từ chối | Như mong đợi | ✅ | `ExcelGradeImportServiceTest` |

## 4. Đóng gói và môi trường

Các ca dưới đây chạy trên `target/qlsv.jar` thật, sau khi chép jar sang một thư mục khác ngoài project. Các bước bấm nút được tự động bằng một chương trình nhỏ chạy cùng JVM với app (điền ô, bấm nút, đọc hộp thoại đang mở).

| Mã | Chức năng | Dữ liệu vào | Kết quả mong đợi | Kết quả thực tế | Đạt? | Kiểm bằng |
|---|---|---|---|---|---|---|
| TC-MT-01 | Build | `mvn clean package` | Ra `target/qlsv.jar`, manifest có `Main-Class: com.qlsv.Main`, có driver PostgreSQL | Như mong đợi; class biên dịch cho Java 17 | ✅ | Chạy jar |
| TC-MT-02 | Chạy jar ở thư mục khác | `java -jar qlsv.jar` | Hiện cửa sổ "Đăng nhập", không có lỗi trên console | Như mong đợi | ✅ | Chạy jar |
| TC-MT-03 | Kết nối database từ jar | Đăng nhập `admin`/`admin123` | Vào cửa sổ chính, bảng sinh viên có 20 dòng dữ liệu mẫu | Như mong đợi | ✅ | Chạy jar |
| TC-MT-04 | Đổi cấu hình không cần build lại | Đặt `db.properties` cạnh jar với `db.url=…/qlsv_test` | App kết nối `qlsv_test` | Như mong đợi | ✅ | Chạy jar, `DBConnectionTest` |
| TC-MT-05 | Sai cổng database | `db.properties` cạnh jar trỏ cổng 5999 | Đăng nhập báo "không kết nối được tới CSDL…", không hiện lỗi tiếng Anh | Như mong đợi | ✅ | Chạy jar |
| TC-MT-06 | Tắt database khi app đang chạy | Đã đăng nhập, `docker compose stop db`, bấm Làm mới / Tìm kiếm ở tab Sinh viên, Làm mới ở tab Học phần | Mỗi lần bấm hiện một hộp thoại lỗi tiếng Việt, app không tắt | "Không tải được danh sách sinh viên. Lỗi CSDL khi tải danh sách sinh viên: không kết nối được tới CSDL. Hãy kiểm tra database đã bật chưa (docker compose up -d) và địa chỉ, cổng trong db.properties rồi thử lại" (tương tự cho Tìm kiếm và tab Học phần) | ✅ | Chạy jar, `ServiceSupportTest` |
| TC-MT-07 | Bật lại database | `docker compose start db`, bấm Làm mới | Không còn lỗi, bảng có lại 20 sinh viên, không cần mở lại app | Như mong đợi | ✅ | Chạy jar |
| TC-MT-08 | Chạy trên máy khác | Chép `qlsv.jar` sang máy Windows có JDK 17 và database | Mở được app, kết nối được database | Chưa chạy | ⬜ | Thủ công |

## 5. Việc còn phải làm thủ công

- **TC-MT-08:** chạy `qlsv.jar` trên một máy khác (nên là Windows). Máy đó cần JDK 17 và truy cập được database. Nếu database chạy trên máy khác hoặc khác cổng thì đặt file `db.properties` cạnh jar, ví dụ:
  ```properties
  db.url=jdbc:postgresql://192.168.1.10:5435/qlsv
  db.user=qlsv
  db.password=qlsv
  ```
- Mỗi thành viên nên tự bấm thử trên giao diện các ca của phần mình (mục 2 cho #76, mục 3 cho #77), nhất là ca tắt database (TC-MT-06), rồi sửa cột "Kết quả thực tế" nếu thấy khác.
