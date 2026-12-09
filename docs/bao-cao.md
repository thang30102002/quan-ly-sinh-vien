# Báo cáo kỹ thuật: Phần mềm Quản lý Sinh viên & Điểm số

> Phiên bản v1.0 · Đặc tả nghiệp vụ: [`yeu-cau.md`](yeu-cau.md) · Thiết kế CSDL chi tiết: [`erd.md`](erd.md) · Test case: [`test-cases.md`](test-cases.md) · Kịch bản demo: [`kich-ban-demo.md`](kich-ban-demo.md)

## 1. Giới thiệu

Phần mềm desktop giúp phòng giáo vụ quản lý sinh viên, học phần, học kỳ, lớp học phần và thời khóa biểu, đăng ký học phần theo lớp, nhập điểm, tính GPA và lập báo cáo. Người dùng là **Giáo vụ** và **Giảng viên**. Cả hai đăng nhập bằng tài khoản riêng; bản v1.0 chưa phân quyền nên tài khoản nào cũng dùng được mọi chức năng.

Các quy tắc nghiệp vụ được đánh mã **BR-01 … BR-26** trong [`yeu-cau.md`](yeu-cau.md). Code, thông báo lỗi và test đều ghi mã này để truy vết từ yêu cầu tới cài đặt và kiểm thử.

## 2. Công nghệ và phiên bản

| Thành phần | Công nghệ | Phiên bản |
|---|---|---|
| Ngôn ngữ | Java | 17 (build và chạy thử bằng OpenJDK 17.0.19) |
| Build | Maven, đóng gói bằng `maven-shade-plugin` | shade 3.6.0 |
| Giao diện | Java Swing | có sẵn trong JDK |
| Cơ sở dữ liệu | **PostgreSQL 16, chạy bằng Docker** (image `postgres:16`) | 16.14 |
| Quản trị CSDL | pgAdmin 4 (image `dpage/pgadmin4:8`) | 8 |
| Kết nối CSDL | JDBC thuần, `org.postgresql:postgresql` | 42.7.4 |
| Xuất/nhập Excel | Apache POI (`poi-ooxml`) | 5.4.1 |
| Băm mật khẩu | jBCrypt | 0.4 |
| Kiểm thử | JUnit 5 | 5.11.4 |

Quy mô mã nguồn: 87 file Java (khoảng 11.600 dòng) và 10.000 dòng test.

## 3. Kiến trúc

### 3.1. Các tầng

Phần mềm theo mô hình **MVC + DAO**, package gốc `com.qlsv`:

```mermaid
flowchart LR
    V["view<br/>JFrame, JPanel, TableModel"] -->|sự kiện| C["controller<br/>đọc form, gọi service,<br/>hiện hộp thoại"]
    C -->|cập nhật bảng, form| V
    C --> S["service<br/>quy tắc nghiệp vụ BR-xx,<br/>transaction, GpaCalculator"]
    S --> D["dao<br/>JDBC, PreparedStatement"]
    D --> DB[("PostgreSQL 16<br/>database qlsv")]
    M["model<br/>Student, Course, ..."] -.dùng chung.- V & C & S & D
    U["util<br/>DBConnection, Validator"] -.- S & D
    E["exception<br/>ValidationException,<br/>BusinessException"] -.- S & C
```

| Tầng | Nhiệm vụ | Ví dụ |
|---|---|---|
| `model` | Đối tượng dữ liệu, không chứa logic CSDL | `Student`, `ClassSection`, `Enrollment` |
| `dao` | Đọc/ghi một bảng bằng JDBC. Interface tách khỏi bản cài đặt để test thay bằng DAO giả | `StudentDAO` / `StudentDAOImpl` |
| `service` | Kiểm tra quy tắc nghiệp vụ, mở transaction, đổi lỗi SQL thành thông báo tiếng Việt | `EnrollmentService`, `GpaCalculator` |
| `controller` | Nhận sự kiện từ giao diện, đọc và kiểm tra ô nhập, gọi service, hiển thị kết quả | `EnrollmentController` |
| `view` | Màn hình Swing, không gọi CSDL trực tiếp | `EnrollmentPanel`, `GradeTableModel` |
| `exception` | `ValidationException`: dữ liệu nhập sai. `BusinessException`: vi phạm nghiệp vụ hoặc lỗi CSDL | |
| `util` | `DBConnection` mở kết nối; `Validator` kiểm tra định dạng mã, email, số điện thoại, ngày sinh | |

Một số quyết định thiết kế:
- **Mọi truy vấn dùng `PreparedStatement`** và try-with-resources, nên không bị SQL injection và không rò kết nối.
- **Quy tắc được chặn ở hai nơi.** CSDL chặn bằng CHECK, UNIQUE, khóa ngoại (định dạng mã, điểm 0–10, chỉ một học kỳ mở, điểm tổng kết khớp công thức). Service kiểm tra trước để báo lỗi tiếng Việt rõ ràng, và kiểm tra những quy tắc CSDL không diễn đạt được (12 tín chỉ, trùng lịch, sĩ số).
- **Điểm số dùng `BigDecimal`**, làm tròn `RoundingMode.HALF_UP`, không dùng `double`, để 8.45 làm tròn đúng thành 8.5.
- **Đăng ký chạy trong một transaction** và khóa dòng sinh viên, lớp học phần (`SELECT … FOR NO KEY UPDATE`). Nhờ vậy hai người cùng đăng ký chỗ cuối của một lớp thì chỉ một người được nhận.
- Mật khẩu chỉ lưu chuỗi băm **BCrypt**; CSDL từ chối mật khẩu thô.

### 3.2. Luồng một thao tác: đăng ký lớp học phần

```mermaid
sequenceDiagram
    actor GV as Giáo vụ
    participant P as EnrollmentPanel
    participant C as EnrollmentController
    participant S as EnrollmentService
    participant D as EnrollmentDAO và các DAO khác
    participant DB as PostgreSQL

    GV->>P: chọn lớp, bấm "Đăng ký"
    P->>C: register()
    C->>S: register(studentId, sectionId)
    S->>DB: BEGIN
    S->>D: lockForRegistration (khóa SV và lớp)
    S->>D: đọc SV, lớp, các lớp SV đã đăng ký trong học kỳ
    Note over S: BR-07 SV đang học<br/>BR-26 học kỳ đang mở<br/>BR-05 không trùng môn<br/>BR-04 tổng ≤ 12 tín chỉ<br/>BR-25 lớp còn chỗ<br/>BR-22 không trùng lịch
    alt vi phạm một quy tắc
        S->>DB: ROLLBACK
        S-->>C: BusinessException("Trùng lịch với lớp IT102-01 ...")
        C-->>P: hộp thoại lỗi
    else hợp lệ
        S->>D: register(enrollment)
        S->>DB: COMMIT
        S-->>C: Enrollment
        C-->>P: chuyển lớp sang bảng "đã đăng ký",<br/>cập nhật tín chỉ và thời khóa biểu
    end
```

## 4. Thiết kế cơ sở dữ liệu

Database `qlsv` gồm 7 bảng, bộ mã UTF8. Sơ đồ dưới chỉ ghi khóa và quan hệ; kiểu dữ liệu, ràng buộc CHECK và chỉ mục của từng cột xem ở [`erd.md`](erd.md). Script tạo bảng: [`database/schema.sql`](../database/schema.sql); dữ liệu mẫu: [`database/seed.sql`](../database/seed.sql).

```mermaid
erDiagram
    students ||--o{ enrollments : "đăng ký"
    class_sections ||--o{ enrollments : "có"
    courses ||--o{ class_sections : "mở"
    semesters ||--o{ class_sections : "trong"
    class_sections ||--|{ schedules : "học vào"

    students {
        INT id PK
        VARCHAR student_code UK
    }
    courses {
        INT id PK
        VARCHAR course_code UK
        SMALLINT credits
    }
    semesters {
        INT id PK
        VARCHAR semester_code UK
        BOOLEAN is_open
    }
    class_sections {
        INT id PK
        VARCHAR section_code
        INT course_id FK
        INT semester_id FK
        SMALLINT max_students
    }
    schedules {
        INT id PK
        INT section_id FK
        SMALLINT day_of_week
        SMALLINT start_period
        SMALLINT end_period
    }
    enrollments {
        INT id PK
        INT student_id FK
        INT section_id FK
        NUMERIC attendance
        NUMERIC midterm
        NUMERIC final_exam
        NUMERIC total
        VARCHAR letter
        NUMERIC gpa4
    }
    users {
        INT id PK
        VARCHAR username UK
        VARCHAR password_hash
        VARCHAR role
    }
```

- Sinh viên đăng ký theo **lớp học phần** (`class_sections`, mã `IT101-01`). Một học phần có thể mở nhiều lớp trong cùng học kỳ; mã lớp là duy nhất trong một học kỳ (BR-24).
- `enrollments` vừa là bảng đăng ký vừa lưu điểm. Học lại ở học kỳ khác tạo một dòng mới, nên lịch sử các lần học được giữ nguyên (BR-06, BR-12).
- Chỉ một học kỳ được mở đăng ký: partial unique index `uq_semesters_open … WHERE is_open` (BR-26).
- `total`, `letter`, `gpa4` do Java tính rồi lưu. CHECK trong CSDL bắt ba cột này khớp công thức BR-09 và bảng quy đổi BR-10, nên nếu code tính lệch thì CSDL từ chối ghi.
- Khóa ngoại RESTRICT khi xóa học phần, học kỳ, lớp đang được dùng (BR-16). CASCADE cho `schedules` khi xóa lớp, và cho `enrollments` khi xóa sinh viên chưa có điểm (BR-14).

## 5. Sơ đồ lớp

### 5.1. Lớp dữ liệu (`model`)

```mermaid
classDiagram
    direction LR
    class Student {
        Integer id
        String studentCode
        String fullName
        LocalDate dob
        Gender gender
        String email
        String phone
        String className
        int intakeYear
        StudentStatus status
    }
    class Course {
        Integer id
        String courseCode
        String name
        int credits
        String description
    }
    class Semester {
        Integer id
        String semesterCode
        String name
        LocalDate startDate
        LocalDate endDate
        boolean open
    }
    class ClassSection {
        Integer id
        String sectionCode
        String lecturerName
        int maxStudents
    }
    class Schedule {
        Integer id
        int dayOfWeek
        int startPeriod
        int endPeriod
        String room
        overlaps(Schedule) boolean
    }
    class Enrollment {
        Integer id
        LocalDateTime registeredAt
        BigDecimal attendance
        BigDecimal midterm
        BigDecimal finalExam
        BigDecimal total
        String letter
        BigDecimal gpa4
    }
    class User {
        Integer id
        String username
        String passwordHash
        Role role
    }
    class StudentStatus {
        <<enumeration>>
        STUDYING
        RESERVED
        DROPPED
        GRADUATED
    }
    class Gender {
        <<enumeration>>
        MALE
        FEMALE
        OTHER
    }
    class Role {
        <<enumeration>>
        ADMIN
        LECTURER
    }
    class AcademicRank {
        <<enumeration>>
        EXCELLENT
        GOOD
        FAIR
        AVERAGE
        WEAK
    }

    ClassSection --> Course : course
    ClassSection --> Semester : semester
    Schedule --> ClassSection : section
    Enrollment --> Student : student
    Enrollment --> ClassSection : section
    Student --> StudentStatus
    Student --> Gender
    User --> Role
```

`Schedule.overlaps` cài đặt quy tắc trùng lịch BR-22: hai buổi trùng khi cùng thứ và `startA ≤ endB && startB ≤ endA`, nên hai buổi kề nhau (tiết 1–3 và 4–6) không tính là trùng. `AcademicRank` quy đổi GPA hệ 4 ra xếp loại học lực (mục 6.3).

### 5.2. Tầng DAO và Service

Sơ đồ dưới lấy phần đăng ký, điểm và GPA làm ví dụ. Các phần sinh viên, học phần, học kỳ, lớp học phần, buổi học có cấu trúc giống hệt: một interface DAO, một lớp `…DAOImpl` dùng JDBC, và một Service.

```mermaid
classDiagram
    direction TB
    class EnrollmentDAO {
        <<interface>>
        register(Connection, Enrollment)
        cancel(Connection, int) boolean
        lockForRegistration(Connection, int, int)
        findByStudentAndSemester(int, int) List~Enrollment~
        findBySection(int) List~Enrollment~
        findByStudent(int) List~Enrollment~
        countBySection(Connection, int) int
        updateGrades(Connection, List~Enrollment~) int[]
    }
    class EnrollmentDAOImpl
    class StudentDAO {
        <<interface>>
        insert(Student)
        update(Student) boolean
        delete(int) boolean
        findByCode(String) Student
        search(String, String) List~Student~
        hasGrades(int) boolean
    }
    class StudentDAOImpl
    class ClassSectionDAO {
        <<interface>>
    }
    class ScheduleDAO {
        <<interface>>
    }

    class EnrollmentService {
        register(int studentId, int sectionId) Enrollment
        cancel(int enrollmentId)
        findByStudentAndSemester(int, int) List~Enrollment~
    }
    class GradeService {
        findBySection(int) List~Enrollment~
        saveSectionGrades(List~Enrollment~)
        parseScore(Object, String)$ BigDecimal
    }
    class GpaCalculator {
        <<utility>>
        calcTotal(BigDecimal, BigDecimal, BigDecimal)$ BigDecimal
        toLetter(BigDecimal)$ String
        toGpa4(BigDecimal)$ BigDecimal
        calcGpa(List~Enrollment~)$ BigDecimal
    }
    class TranscriptService {
        getTranscript(int studentId) Transcript
        buildTranscript(List~Enrollment~)$ Transcript
        isPassed(Enrollment)$ boolean
    }
    class ReportService {
        loadSemester(int) SemesterData
        topByGpa(List~StudentGpa~, int)$ List~StudentGpa~
        rankDistribution(List~StudentGpa~)$ List~RankCount~
        academicWarnings(List~StudentGpa~, BigDecimal)$ List~StudentGpa~
        sectionStats(...)$ List~SectionStats~
    }
    class StudentService {
        add(Student)
        update(Student)
        delete(int) DeleteResult
        search(String, String) List~Student~
    }
    class AuthService {
        login(String, String) User
        hashPassword(String)$ String
    }
    class DBConnection {
        <<utility>>
        getConnection()$ Connection
    }

    EnrollmentDAO <|.. EnrollmentDAOImpl
    StudentDAO <|.. StudentDAOImpl
    EnrollmentService --> EnrollmentDAO
    EnrollmentService --> StudentDAO
    EnrollmentService --> ClassSectionDAO
    EnrollmentService --> ScheduleDAO
    GradeService --> EnrollmentDAO
    GradeService ..> GpaCalculator
    TranscriptService --> EnrollmentDAO
    TranscriptService ..> GpaCalculator
    ReportService --> EnrollmentDAO
    ReportService --> ClassSectionDAO
    ReportService ..> TranscriptService : isPassed
    ReportService ..> GpaCalculator
    StudentService --> StudentDAO
    EnrollmentDAOImpl ..> DBConnection
    StudentDAOImpl ..> DBConnection
```

Các Service có dùng CSDL đều có hai constructor: constructor mặc định dùng DAO thật, constructor nhận DAO dùng cho test (truyền DAO giả lưu dữ liệu trong bộ nhớ, ở `src/test/java/com/qlsv/testutil`).

### 5.3. Tầng Controller và View

Mỗi tab của cửa sổ chính là một cặp `…Panel` (view) và `…Controller`:

| Tab | View | Controller | Service dùng |
|---|---|---|---|
| (cửa sổ đăng nhập) | `LoginFrame`, `LoginPanel` | `LoginController` | `AuthService` |
| Sinh viên | `StudentPanel`, `StudentTableModel` | `StudentController` | `StudentService`, `ExcelExportService` |
| Học phần | `CoursePanel` | `CourseController` | `CourseService` |
| Học kỳ | `SemesterPanel` | `SemesterController` | `SemesterService` |
| Lớp học phần | `ClassSectionPanel` | `ClassSectionController` | `ClassSectionService`, `ScheduleService` |
| Đăng ký | `EnrollmentPanel`, `TimetableTableModel` | `EnrollmentController` | `EnrollmentService` |
| Nhập điểm | `GradePanel`, `GradeTableModel` | `GradeController` | `GradeService`, `ExcelExportService`, `ExcelGradeImportService` |
| Bảng điểm | `TranscriptPanel` | `TranscriptController` | `TranscriptService`, `ExcelExportService` |
| Báo cáo | `ReportPanel` | `ReportController` | `ReportService` |

`MainFrame` tạo các cặp trên và gắn vào `JTabbedPane`. Controller hiển thị hộp thoại qua interface `DialogHandler`, nên test thay được bằng bản ghi lại nội dung thông báo mà không phải mở cửa sổ thật.

## 6. Quy tắc tính điểm và GPA

Cài đặt trong [`GpaCalculator`](../src/main/java/com/qlsv/service/GpaCalculator.java) (điểm, quy đổi, GPA) và [`TranscriptService`](../src/main/java/com/qlsv/service/TranscriptService.java) (chọn lần học tốt nhất khi học lại).

### 6.1. Điểm thành phần và điểm tổng kết

- Ba điểm thành phần: chuyên cần (CC), giữa kỳ (GK), cuối kỳ (CK). Mỗi điểm từ **0 đến 10**, tối đa **1 chữ số thập phân**, có thể để trống khi chưa có (BR-08).
- **Điểm tổng kết = CC × 10% + GK × 30% + CK × 60%**, làm tròn **1 chữ số** theo kiểu **nửa lên** (BR-09). Chỉ tính khi đủ cả 3 điểm; thiếu một điểm thì tổng kết, điểm chữ, hệ 4 đều để trống.
- Tính bằng `BigDecimal` và `RoundingMode.HALF_UP`. Nếu dùng `double`, kết quả của `0.8 + 2.25 + 5.4` thực chất được lưu là `8.4499999999999992…` (số nhị phân không biểu diễn đúng 8.45), nên sẽ bị làm tròn sai thành 8.4.

### 6.2. Quy đổi điểm chữ và hệ 4

Quy đổi dùng điểm tổng kết **sau khi đã làm tròn** (BR-10):

| Điểm tổng kết | 8.5–10 | 8.0–8.4 | 7.0–7.9 | 6.5–6.9 | 5.5–6.4 | 5.0–5.4 | 4.0–4.9 | < 4.0 |
|---|---|---|---|---|---|---|---|---|
| Điểm chữ | A | B+ | B | C+ | C | D+ | D | F |
| Hệ 4 | 4.0 | 3.5 | 3.0 | 2.5 | 2.0 | 1.5 | 1.0 | 0 |

Điểm tổng kết từ 4.0 trở lên là **đạt**; dưới 4.0 (điểm F) là **trượt**, không được cộng tín chỉ tích lũy và phải học lại (BR-11).

### 6.3. GPA và xếp loại

- **GPA = Σ(điểm hệ 4 × số tín chỉ) / Σ số tín chỉ**, làm tròn **2 chữ số**, nửa lên (BR-13).
- Môn điểm F vẫn tính vào GPA với hệ 4 bằng 0. Môn chưa có điểm tổng kết thì không tính. Chưa có môn nào có điểm thì GPA **để trống**, không hiển thị 0.
- **GPA học kỳ** tính mọi môn có điểm trong học kỳ đó.
- **GPA tích lũy** và số tín chỉ tích lũy: mỗi học phần chỉ tính **một lần**, lấy **lần học có điểm tổng kết cao nhất** (BR-12). Học cải thiện mà điểm thấp hơn thì vẫn giữ lần cũ.

| GPA hệ 4 | 3.60–4.00 | 3.20–3.59 | 2.50–3.19 | 2.00–2.49 | < 2.00 |
|---|---|---|---|---|---|
| Xếp loại | Xuất sắc | Giỏi | Khá | Trung bình | Yếu |

### 6.4. Ví dụ tính tay (khớp với phần mềm)

**Sinh viên SV2024002, học kỳ 2025-2** (dữ liệu mẫu, xem ảnh [Bảng điểm](#7-giao-diện)):

| Học phần | Tín chỉ | CC | GK | CK | Tổng kết trước làm tròn | Tổng kết | Chữ | Hệ 4 |
|---|---|---|---|---|---|---|---|---|
| IT101 | 3 | 3.5 | 4.0 | 4.0 | 0.35 + 1.2 + 2.4 = **3.95** | **4.0** | D | 1.0 |
| MATH101 | 4 | 8.0 | 8.5 | 8.5 | 0.8 + 2.55 + 5.1 = **8.45** | **8.5** | A | 4.0 |

GPA học kỳ = (1.0 × 3 + 4.0 × 4) / (3 + 4) = 19 / 7 = 2.714… → **2.71**, xếp loại **Khá**. Hai môn này là hai ca biên làm tròn trong mục 5.4 của đặc tả: 3.95 lên 4.0 nên đạt (D) thay vì trượt, và 8.45 lên 8.5 nên được A thay vì B+.

**Học lại (BR-12):** SV2024003 học IT101 ở học kỳ 2025-2 được 2.6 (F), rồi đăng ký học lại ở học kỳ 2026-1. Khi lần học lại có điểm, GPA tích lũy chỉ tính lần cao hơn; trong lúc chưa có điểm thì vẫn tính lần F (`TranscriptServiceTest#hocLaiSauKhiTruot_chiTinhLanCaoNhat_BR12`).

### 6.5. Bảo đảm tính đúng

- `GpaCalculatorTest` có 20 nhóm test cho công thức, làm tròn, bảng quy đổi và GPA, gồm một test so mọi bộ điểm hợp lệ với cách tính bằng số nguyên.
- CHECK trong bảng `enrollments` tính lại công thức BR-09 và bảng quy đổi BR-10 ngay trong PostgreSQL. Nếu Java lưu một bộ `total/letter/gpa4` không khớp thì lệnh ghi bị từ chối.

## 7. Giao diện

Các ảnh dưới chụp từ `qlsv.jar` với dữ liệu mẫu của `seed.sql`.

**Đăng nhập** (UC01): tài khoản mẫu `admin`/`admin123`.

![Đăng nhập](images/dang-nhap.png)

**Sinh viên** (UC02, UC03): thêm, sửa, xóa, tìm theo tên hoặc mã, lọc theo lớp sinh hoạt, xuất Excel. Chọn một dòng thì form bên trái hiện dữ liệu và khóa ô mã sinh viên (BR-01).

![Quản lý sinh viên](images/sinh-vien.png)

**Học phần** (UC04) và **Học kỳ** (UC05): mỗi lúc chỉ một học kỳ mở đăng ký (BR-26).

![Quản lý học phần](images/hoc-phan.png)

![Quản lý học kỳ](images/hoc-ky.png)

**Lớp học phần và thời khóa biểu** (UC12): mở nhiều lớp cho một học phần, gán giảng viên, sĩ số, các buổi học.

![Lớp học phần](images/lop-hoc-phan.png)

**Đăng ký học phần** (UC06, UC07, UC13): tìm sinh viên, chọn lớp, xem tín chỉ đã đăng ký và thời khóa biểu tuần. SV2024002 đang có 10/12 tín chỉ.

![Đăng ký học phần](images/dang-ky.png)

Đăng ký thêm một lớp 3 tín chỉ thì bị từ chối (BR-04):

![Vượt 12 tín chỉ](images/dang-ky-vuot-12-tin-chi.png)

**Nhập điểm theo lớp học phần** (UC08): sửa trực tiếp ba cột điểm thành phần; tổng kết, điểm chữ, hệ 4 tự tính. Dòng SV2024002 là ca 3.95 → 4.0 (D).

![Nhập điểm](images/nhap-diem.png)

**Bảng điểm cá nhân và GPA** (UC09): nhóm theo học kỳ, có GPA học kỳ, GPA tích lũy, tín chỉ tích lũy và xếp loại.

![Bảng điểm cá nhân](images/bang-diem.png)

**Thống kê, báo cáo** (UC10): top N theo GPA, phân bố xếp loại, tỉ lệ đạt/trượt theo lớp học phần, cảnh báo học vụ; lọc theo lớp sinh hoạt.

![Top theo GPA](images/bao-cao-top.png)

![Phân bố xếp loại](images/bao-cao-xep-loai.png)

![Đạt / trượt theo lớp học phần](images/bao-cao-dat-truot.png)

![Cảnh báo học vụ](images/bao-cao-canh-bao.png)

## 8. Kiểm thử

| Hạng mục | Kết quả |
|---|---|
| Test tự động (`mvn clean test`) | 643 test JUnit 5, 0 lỗi |
| Test case có ghi kết quả | 91 ca trong [`test-cases.md`](test-cases.md), 90 ca đạt, 1 ca chưa chạy (chạy jar trên máy khác) |
| Chạy `java -jar` ở thư mục khác | Đạt: mở app, đăng nhập, kết nối được CSDL |
| Tắt CSDL khi app đang chạy | Đạt: báo lỗi tiếng Việt, app không tắt, bật lại CSDL thì dùng tiếp |

Test được chia theo tầng:
- **Service và `GpaCalculator`, `Validator`:** chạy với DAO giả trong bộ nhớ, phủ mọi quy tắc BR và các ca biên ở mục 5.4 của đặc tả (3.95 → 4.0, 8.45 → 8.5, đúng 12 tín chỉ, 10 + 3 tín chỉ, trùng lịch tiết 1–3 với 3–5, kề lịch 1–3 với 4–6, điểm −0.1 và 10.1).
- **DAO:** chạy trên database riêng `qlsv_test`, không đụng dữ liệu mẫu. Có test nhiều luồng cùng đăng ký chỗ cuối của một lớp.
- **Controller:** dựng panel Swing thật, gõ vào ô rồi gọi hàm của nút bấm, kiểm tra nội dung hộp thoại.

## 9. Đóng gói và triển khai

- `mvn clean package` tạo `target/qlsv.jar` gồm cả thư viện, chạy bằng `java -jar qlsv.jar` trên máy có JDK 17.
- Cấu hình kết nối lấy theo thứ tự: biến môi trường `DB_URL`/`DB_USER`/`DB_PASSWORD`, rồi file `db.properties` đặt cạnh jar, rồi `db.properties` đóng gói trong jar. Hướng dẫn: [`cai-dat.md`](cai-dat.md).
- CSDL chạy bằng Docker Compose; volume trống thì tự tạo bảng và nạp dữ liệu mẫu. Bản sao lưu: [`database/backup/backup.sql`](../database/backup/backup.sql) (cách khôi phục: [`docker.md`](docker.md)).

## 10. Hạn chế và hướng phát triển

- **Chưa phân quyền:** tài khoản Giảng viên vẫn dùng được mọi chức năng của Giáo vụ. Cột `role` đã có trong bảng `users` để làm tiếp (#74). Muốn giảng viên chỉ thấy lớp mình dạy thì cần thêm khóa ngoại `class_sections.lecturer_id` thay cho cột tên giảng viên dạng chữ.
- **Xuất, nhập file chỉ có Excel (.xlsx):** nhóm chọn .xlsx thay cho CSV (#69). Chưa có nhập danh sách sinh viên từ file (#71); hiện chỉ nhập được điểm từ Excel.
- Phần mềm desktop kết nối thẳng tới PostgreSQL, phù hợp cho một phòng giáo vụ trong mạng nội bộ. Nhiều cơ sở dùng chung thì nên chuyển sang mô hình có máy chủ ứng dụng.
