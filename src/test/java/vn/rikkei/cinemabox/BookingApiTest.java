package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.Booking;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = {"/schema.sql", "/data.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void xemChiTietVeVa404() throws Exception {
        mvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.movieTitle").value("Hành Tinh Cát Đỏ"))
                .andExpect(jsonPath("$.startTime").value("2026-12-04T20:30:00"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(180000))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(get("/api/bookings/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void datVeThanhCongVaGiamGiaGold() throws Exception {
        // Khách 2 (STANDARD), suất 9 (giá 80.000, 100 ghế) -> 2 * 80.000 = 160.000
        String standardBody = """
                { "customerId": 2, "showtimeId": 9, "quantity": 2 }
                """;
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(standardBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(9))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").isNotEmpty());

        assertEquals(98, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Khách 1 (GOLD), suất 3 (giá 75.000, 42 ghế) -> 1 * 75.000 * 85% = 63.750
        String goldBody = """
                { "customerId": 1, "showtimeId": 3, "quantity": 1 }
                """;
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(goldBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(63750))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertEquals(41, showtimeRepository.findById(3L).orElseThrow().getAvailableSeats());
    }

    @Test
    void thanhToanBiTuChoiHoanTacDuLieu() throws Exception {
        // Suất 14 giá 250.000, 40 ghế. Khách 2 (STANDARD) đặt 5 vé -> 1.250.000 > 1.000.000 -> PAYMENT_FAILED
        long initialBookings = bookingRepository.count();
        int initialSeats = showtimeRepository.findById(14L).orElseThrow().getAvailableSeats();

        String body = """
                { "customerId": 2, "showtimeId": 14, "quantity": 5 }
                """;
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertEquals(initialSeats, showtimeRepository.findById(14L).orElseThrow().getAvailableSeats());
        assertEquals(initialBookings, bookingRepository.count());
    }

    @Test
    void datVeDuLieuSaiVaKhongDuGhe() throws Exception {
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9, "quantity": 9 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 9999, "showtimeId": 9, "quantity": 1 }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // Suất 10 có 0 ghế trống
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 10, "quantity": 1 }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));
    }

    @Test
    void huyVeTraLaiGheVaChanHuyLanHai() throws Exception {
        // Đặt vé trước ở suất 9 (100 ghế -> còn 97)
        MvcResult createResult = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9, "quantity": 3 }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String json = createResult.getResponse().getContentAsString();
        long bookingId = Long.parseLong(json.replaceAll(".*\"id\":(\\d+).*", "$1"));
        assertEquals(97, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Huỷ vé -> trả lại 3 ghế -> 100
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(100, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Huỷ lần 2 -> 409 INVALID_STATE
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));

        assertEquals(100, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Huỷ vé không tồn tại -> 404 NOT_FOUND
        mvc.perform(post("/api/bookings/9999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void datVeDongThoiNhieuLuongKhongBanVuotGhe() throws Exception {
        // Suất 7 có 8 ghế, giá 90.000. 15 luồng cùng đặt 1 vé -> đúng 8 vé 201, 7 vé 409 NOT_ENOUGH_SEATS
        int threads = 15;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "customerId": 2, "showtimeId": 7, "quantity": 1 }
                                        """))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        start.countDown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) {
            statuses.add(f.get());
        }
        pool.shutdown();

        assertEquals(8, Collections.frequency(statuses, 201));
        assertEquals(7, Collections.frequency(statuses, 409));

        Showtime showtime = showtimeRepository.findById(7L).orElseThrow();
        assertEquals(0, showtime.getAvailableSeats());

        List<Booking> confirmed = bookingRepository.findAll().stream()
                .filter(b -> b.getShowtime().getId().equals(7L) && "CONFIRMED".equals(b.getStatus()))
                .toList();
        int totalConfirmedSeats = confirmed.stream().mapToInt(Booking::getQuantity).sum();
        // Dữ liệu mẫu có sẵn 1 vé CONFIRMED 2 ghế cho suất 7 + 8 vé mới = 10 ghế
        assertEquals(10, totalConfirmedSeats);
        assertTrue(confirmed.stream().allMatch(b -> b.getPaymentRef() != null && !b.getPaymentRef().isBlank()));
    }

    @Test
    void datVeDongThoiLanThanhToanTuChoiVanDungDuLieuVaMaTraVe() throws Exception {
        // Suất 14 có 40 ghế, giá 250.000, chưa có vé mẫu.
        // 8 luồng đặt 3 vé (750.000 -> 201), 6 luồng đặt 5 vé (1.250.000 -> 402 PAYMENT_FAILED)
        int totalThreads = 14;
        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < 8; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "customerId": 2, "showtimeId": 14, "quantity": 3 }
                                        """))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }
        for (int i = 0; i < 6; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "customerId": 2, "showtimeId": 14, "quantity": 5 }
                                        """))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        start.countDown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) {
            statuses.add(f.get());
        }
        pool.shutdown();

        assertEquals(8, Collections.frequency(statuses, 201));
        assertEquals(6, Collections.frequency(statuses, 402));

        Showtime showtime = showtimeRepository.findById(14L).orElseThrow();
        assertEquals(16, showtime.getAvailableSeats()); // 40 - 8 * 3 = 16

        List<Booking> confirmed = bookingRepository.findAll().stream()
                .filter(b -> b.getShowtime().getId().equals(14L) && "CONFIRMED".equals(b.getStatus()))
                .toList();
        assertEquals(8, confirmed.size());
        assertEquals(24, confirmed.stream().mapToInt(Booking::getQuantity).sum());
    }
}
