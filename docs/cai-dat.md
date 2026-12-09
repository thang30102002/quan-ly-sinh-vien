# Cài đặt môi trường

> Issue: [#3](https://github.com/thang30102002/quan-ly-sinh-vien/issues/3) · Chi tiết về Docker: [`docker.md`](docker.md)

Mỗi thành viên làm theo các bước dưới đây, đến khi `mvn test` pass trên máy mình.

## 1. Cài phần mềm

| Phần mềm | Bắt buộc | Windows | macOS |
|---|---|---|---|
| JDK 17 | Có | `winget install EclipseAdoptium.Temurin.17.JDK` | `brew install --cask temurin@17` |
| Docker Desktop | Có | [Tải tại đây](https://www.docker.com/products/docker-desktop/) | [Tải tại đây](https://www.docker.com/products/docker-desktop/) |
| Maven | Không (có thể chạy bằng Docker) | `winget install Apache.Maven` hoặc dùng Maven có sẵn trong NetBeans | `brew install maven` |
| Git | Có | `winget install Git.Git` | có sẵn |

Cài xong thì **mở terminal mới** để nhận PATH mới, rồi kiểm tra lại:

```bash
java -version      # phải là 17.x
docker --version
mvn -version       # nếu đã cài Maven
```

## 2. Bật database

Mở Docker Desktop trước, sau đó ở thư mục gốc của repo:

```bash
cp .env.example .env          # Windows PowerShell: copy .env.example .env
docker compose up -d
docker compose ps             # qlsv-db phải "healthy"
```

Lần đầu khởi động, Docker tạo hai database:

| Database | Nội dung | Dùng cho |
|---|---|---|
| `qlsv` | `schema.sql` + `seed.sql` (có dữ liệu mẫu) | Chạy app, xem dữ liệu bằng pgAdmin |
| `qlsv_test` | Chỉ `schema.sql` (bảng trống) | `mvn test`. Test DAO xóa dữ liệu trước và sau mỗi test, nên không được chạy trên `qlsv` |

`qlsv_test` do `database/test-db.sh` tạo. Script này **chỉ tự chạy khi volume còn trống**. Nếu bạn đã bật Docker từ trước khi có script (trước #7), tạo tay một lần:

```bash
docker compose exec -T db createdb -U qlsv qlsv_test
docker compose exec -T db psql -U qlsv -d qlsv_test -v ON_ERROR_STOP=1 -q < database/schema.sql
```

Hoặc xóa volume để Docker tạo lại cả hai database từ đầu (mất dữ liệu đã thêm vào `qlsv`): `docker compose down -v && docker compose up -d`.

## 3. Cấu hình kết nối

`src/main/resources/db.properties` đã trỏ sẵn tới database Docker:

```properties
db.url=jdbc:postgresql://localhost:5435/qlsv
db.user=qlsv
db.password=qlsv
```

Khi chạy test, Maven dùng `src/test/resources/db.properties` thay cho file trên. File này trỏ tới `qlsv_test`:

```properties
db.url=jdbc:postgresql://localhost:5435/qlsv_test
```

Đổi `DB_PORT` trong `.env` thì phải sửa cổng ở **cả hai** file `db.properties`.

`DBConnection` ưu tiên dùng biến môi trường `DB_URL`, `DB_USER`, `DB_PASSWORD` nếu có. Nếu không có thì mới đọc file `db.properties`. Bình thường không cần đặt các biến đó. Nếu tự đặt `DB_URL` trong terminal thì nhớ trỏ tới `qlsv_test` trước khi chạy `mvn test`.

## 4. Chạy test

```bash
mvn test                                  # máy đã cài Maven
docker compose run --rm maven mvn test    # máy chưa cài Maven
```

Kết quả đúng: mọi dòng `Tests run: ...` đều có `Failures: 0, Errors: 0`, cuối cùng là `BUILD SUCCESS`.

## 5. Build và chạy file jar

```bash
mvn clean package            # chạy test rồi build target/qlsv.jar (gồm cả thư viện, #75)
java -jar target/qlsv.jar    # mở app; database Docker phải đang chạy
```

Muốn build nhanh khi chưa cần chạy test thì thêm `-DskipTests`. Khi đang sửa code có thể chạy thẳng mà không cần build jar:

```bash
mvn -q compile exec:java -Dexec.mainClass=com.qlsv.Main
```

File `qlsv.jar` chạy được ở bất kỳ thư mục nào và mang sẵn cấu hình `db.properties` (`localhost:5435`). Nếu database ở máy khác hoặc khác cổng, đặt một file `db.properties` **cùng thư mục với `qlsv.jar`**, chỉ cần ghi các khóa muốn đổi, không phải build lại:

```properties
db.url=jdbc:postgresql://192.168.1.10:5435/qlsv
```

Thứ tự ưu tiên: biến môi trường `DB_URL`/`DB_USER`/`DB_PASSWORD` → `db.properties` cạnh jar → `db.properties` trong jar. File cạnh jar chỉ được đọc khi chạy bằng `java -jar`, còn khi chạy test thì không, để test không trỏ nhầm sang database `qlsv` thật.

App mở màn hình đăng nhập trước (#18). Tài khoản mẫu trong `seed.sql`:

| Tên đăng nhập | Mật khẩu | Vai trò |
|---|---|---|
| `admin` | `admin123` | Giáo vụ |
| `giangvien` | `gv123` | Giảng viên |

Chưa phân quyền theo vai trò, nên tài khoản nào cũng dùng được mọi chức năng. Nếu database của bạn tạo từ trước #18 (chưa có bảng `users`), chạy lại `schema.sql` + `seed.sql` cho `qlsv` và `schema.sql` cho `qlsv_test` theo [`docker.md`](docker.md) mục 3 (dữ liệu mẫu được tạo lại từ đầu).

## 6. Lỗi hay gặp

| Lỗi | Cách xử lý |
|---|---|
| `Ports are not available ... address already in use` khi `docker compose up` | Cổng 5435 đã có chương trình khác dùng. Đổi `DB_PORT` trong `.env` (vd `5436`), chạy lại `docker compose up -d`, rồi sửa cổng trong `db.url` của `db.properties` cho khớp |
| Đăng nhập báo `relation "users" does not exist` | Database tạo từ trước #18. Chạy lại `schema.sql` + `seed.sql` (xem mục 4) |
| App báo "không kết nối được tới CSDL" | Database chưa chạy (`docker compose up -d`), hoặc cổng/địa chỉ trong `db.properties` (trong jar hoặc cạnh jar) không đúng |
| `Connection refused` khi chạy test | Database chưa chạy, hoặc cổng trong `db.properties` không khớp `DB_PORT`. Kiểm tra bằng `docker compose ps` |
| `database "qlsv_test" does not exist` khi chạy test | Volume được tạo trước khi có `database/test-db.sh`. Tạo tay theo mục 2 |
| `relation "students" does not exist` khi chạy test | `qlsv_test` có nhưng chưa có bảng. Chạy lệnh `psql ... -d qlsv_test ... < database/schema.sql` ở mục 2 |
| `password authentication failed` | Nhầm sang PostgreSQL cài sẵn trên máy ở cổng 5432. Database Docker dùng cổng **5435** |
| `no main manifest attribute, in target/qlsv.jar` | Jar build từ trước #75. Chạy lại `mvn clean package` |
| `Tests run: 0` | `pom.xml` thiếu `maven-surefire-plugin` 3.x |
| `java`/`mvn`/`docker` không phải là lệnh hợp lệ | Terminal được mở trước khi cài, nên chưa nhận PATH mới. Mở terminal mới (hoặc khởi động lại VS Code / NetBeans) |
| `Cannot connect to the Docker daemon` | Docker Desktop chưa được mở |
| `release version 17 not supported` | Maven đang chạy bằng JDK cũ. Kiểm tra `mvn -version` và đặt `JAVA_HOME` trỏ tới JDK 17 |
