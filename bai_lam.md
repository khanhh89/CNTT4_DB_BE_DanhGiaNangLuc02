# Bài làm CinemaBox – Database + Backend

Họ tên: Đào Xuân Khánh

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/bookings/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có): Đã sửa lỗi chính tả tên cột/dấu `;` trong các tệp SQL Pha 1 và hoàn thiện `CustomerController`, `CustomerService`, `CustomerResponse`, `CreateCustomerRequest`, `GlobalExceptionHandler` ở Pha 2.

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

- Dùng khoá bi quan (`@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `ShowtimeRepository.findByIdForUpdate`, tương đương `SELECT ... FOR UPDATE`) bên trong `@Transactional` của `BookingService.create`.
- Khi nhiều request đặt cùng một suất chiếu đến đồng thời, các giao dịch được tuần tự hoá trên đúng dòng `showtimes` đó nên không đọc phải số ghế cũ và không bị từ chối nhầm khi còn ghế (khác với optimistic locking dễ gây lỗi xung đột hàng loạt).
- Bổ sung ràng buộc `CONSTRAINT ck_showtimes_available_seats CHECK (available_seats >= 0)` trong `schema.sql` làm lớp bảo vệ cuối cùng ở tầng CSDL.
- Đã kiểm chứng bằng hai test đa luồng (`ExecutorService` + `CountDownLatch`) trong `BookingApiTest`: 15 luồng đặt 1 vé vào suất còn 8 ghế (đúng 8 request trả 201, 7 request trả 409 `NOT_ENOUGH_SEATS`, `available_seats == 0`), và 14 luồng vừa đặt hợp lệ vừa thanh toán vượt hạn mức 1.000.000 đồng.

### Cách bạn hoàn tác khi thanh toán lỗi

- Toàn bộ nghiệp vụ `BookingService.create` chạy trong một `@Transactional` và gọi `PaymentGateway.charge(customerId, totalAmount)` trước khi trừ `availableSeats` và lưu `Booking`.
- Khi cổng thanh toán từ chối và ném `PaymentFailedException` (một `RuntimeException`), Spring tự động rollback transaction, giữ nguyên `available_seats` và không lưu bất kỳ bản ghi `CONFIRMED` nào, đồng thời `GlobalExceptionHandler` trả về HTTP 402 `PAYMENT_FAILED`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

- `SqlVerificationTest`:
  - `i1PhimDaiDungKetQuaVaThuTu`: kiểm tra câu SQL I1 về lọc `DRAMA`/`COMEDY`, biên `>= 100`, tên cột và thứ tự sắp xếp.
  - `i2SuatTheoGiaDungKetQuaVaThuTu`: kiểm tra câu SQL I2 về JOIN 3 bảng, khoảng giá `90000..110000`, `available_seats >= 1`, tên cột và thứ tự sắp xếp.
  - `i3VeDaHuyDungKetQuaVaThuTu`: kiểm tra câu SQL I3 về JOIN 4 bảng, lọc `CANCELLED`, tên cột và thứ tự sắp xếp.
  - `f1PromotionsTaoBangVaRangBuocDung`: kiểm tra `CREATE TABLE promotions` và các ràng buộc `UNIQUE`, `CHECK`, `FOREIGN KEY`, `NOT NULL`, `DEFAULT`.
  - `f2DoanhThuTheoPhongDungKetQua`: kiểm tra SQL F2 về `LEFT JOIN`, `COUNT(DISTINCT s.id)`, `COALESCE` khi phòng chưa có vé `CONFIRMED`.
  - `f3PhimBanChayDungKetQua`: kiểm tra SQL F3 về `GROUP BY` + `HAVING COUNT(b.id) >= 2`.
  - `rangBuocAvailableSeatsKhongAmTrongSchema`: kiểm tra CSDL chặn `available_seats < 0`.
- `CustomerApiTest`:
  - `taoKhachHangHopLeMacDinhStandard`: kiểm tra `POST /api/customers` trả 201, mặc định `STANDARD`.
  - `taoKhachHangDuLieuSaiTra400ValidationFailed`: kiểm tra 400 `VALIDATION_FAILED` kèm `details` cho các trường sai.
  - `taoKhachHangEmailTrungTra409Conflict`: kiểm tra trùng email trả 409 `CONFLICT`.
  - `xemChiTietKhachHangVa404`: kiểm tra `GET /api/customers/{id}` trả 200 và 404.
  - `danhSachPhanTrangVaThamSoSai`: kiểm tra phân trang mặc định, sắp xếp `createdAt` giảm dần, trang vượt quá, tham số sai và JSON hỏng trả 400.
- `BookingApiTest`:
  - `xemChiTietVeVa404`: kiểm tra `GET /api/bookings/{id}` (7 trường) và 404.
  - `datVeThanhCongVaGiamGiaGold`: kiểm tra `POST /api/bookings` cho khách `STANDARD` và giảm 15% cho khách `GOLD`.
  - `thanhToanBiTuChoiHoanTacDuLieu`: kiểm tra giao dịch > 1.000.000 trả 402 `PAYMENT_FAILED` và hoàn tác dữ liệu.
  - `datVeDuLieuSaiVaKhongDuGhe`: kiểm tra 400 `VALIDATION_FAILED`, 404 `NOT_FOUND`, 409 `NOT_ENOUGH_SEATS`.
  - `huyVeTraLaiGheVaChanHuyLanHai`: kiểm tra `POST /api/bookings/{id}/cancel` trả 200, cộng lại ghế và chặn huỷ lại bằng 409 `INVALID_STATE`.
  - `datVeDongThoiNhieuLuongKhongBanVuotGhe`: kiểm tra 15 luồng đặt cùng lúc vào suất 8 ghế.
  - `datVeDongThoiLanThanhToanTuChoiVanDungDuLieuVaMaTraVe`: kiểm tra 14 luồng đồng thời lẫn thanh toán thành công và bị từ chối.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Rà soát phần Pha 1 còn thiếu và lỗi còn sót | Chỉ ra lỗi chính tả cột trong `i1`, `i2`, `i3`, thiếu `;` trong SQL, lỗi tên trường `member_level` -> `memberLevel`, thiếu `createdAt` trong `CustomerResponse`, `Customer.setName` rỗng, thiếu `CustomerController` và các `@ExceptionHandler` | Giữ toàn bộ phần sửa và bổ sung vì khớp đặc tả API và cấu trúc `ApiError`; kiểm chứng bằng `SqlVerificationTest` và `CustomerApiTest`. |
| 2 | Thiết kế `POST /api/bookings`, xử lý đồng thời và hoàn tác khi thanh toán lỗi | Dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `Showtime` trong `@Transactional`, tính giảm 15% bằng số nguyên `(price * qty * 85L) / 100L`, thêm `CHECK (available_seats >= 0)` trong `schema.sql` | Giữ thiết kế pessimistic lock và DB constraint vì tránh bán vượt ghế và tránh từ chối nhầm khi có giao dịch lỗi thanh toán; kiểm chứng bằng test đa luồng trong `BookingApiTest`. |
| 3 | Bổ sung `POST /api/bookings/{id}/cancel` và bộ test JUnit 5 tự động | Khoá bi quan `Booking` rồi `Showtime` khi huỷ vé, viết 3 lớp test (`SqlVerificationTest`, `CustomerApiTest`, `BookingApiTest`) có `@Sql` reset DB | Giữ nguyên vì đảm bảo huỷ đồng thời không hoàn ghế 2 lần và test chạy độc lập nhau; kiểm chứng bằng `./gradlew test`. |
