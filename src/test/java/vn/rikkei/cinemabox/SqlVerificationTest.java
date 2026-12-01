package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

@SpringBootTest
@Sql(scripts = {"/schema.sql", "/data.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class SqlVerificationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String readSql(String relativePath) throws Exception {
        String raw = Files.readString(Path.of(relativePath));
        return raw.replaceFirst(";\\s*$", "");
    }

    private List<String> lowerKeys(Map<String, Object> row) {
        return row.keySet().stream().map(String::toLowerCase).toList();
    }

    @Test
    void i1PhimDaiDungKetQuaVaThuTu() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i1_phim_dai.sql"));
        assertEquals(3, rows.size());
        assertEquals(List.of("title", "genre", "duration_min"), lowerKeys(rows.get(0)));
        assertEquals("Lời Hứa Năm Ấy", rows.get(0).get("title"));
        assertEquals("Ba Chàng Ngốc Ở Đà Lạt", rows.get(1).get("title"));
        assertEquals("Nụ Cười Mùa Thu", rows.get(2).get("title"));
    }

    @Test
    void i2SuatTheoGiaDungKetQuaVaThuTu() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i2_suat_theo_gia.sql"));
        assertEquals(3, rows.size());
        assertEquals(List.of("title", "room_name", "start_time", "price"), lowerKeys(rows.get(0)));
        assertEquals(110000L, ((Number) rows.get(0).get("price")).longValue());
        assertEquals(100000L, ((Number) rows.get(1).get("price")).longValue());
        assertEquals(90000L, ((Number) rows.get(2).get("price")).longValue());
    }

    @Test
    void i3VeDaHuyDungKetQuaVaThuTu() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i3_ve_da_huy.sql"));
        assertEquals(2, rows.size());
        assertEquals(List.of("booking_id", "full_name", "email", "title", "created_at"), lowerKeys(rows.get(0)));
        assertEquals(8L, ((Number) rows.get(0).get("booking_id")).longValue());
        assertEquals(3L, ((Number) rows.get(1).get("booking_id")).longValue());
    }

    @Test
    void f1PromotionsTaoBangVaRangBuocDung() throws Exception {
        jdbcTemplate.execute("DROP TABLE IF EXISTS promotions");
        try {
            jdbcTemplate.execute(readSql("sql/fresher/f1_promotions.sql"));

            // Chèn hợp lệ (có movie_id và không có movie_id)
            jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "SALE10", 10, 1L, "2026-12-01", "2026-12-10");
            jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "ALL50", 50, null, "2026-12-01", "2026-12-01");

            Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM promotions WHERE code = 'ALL50'");
            assertNotNull(row.get("id"));
            assertNotNull(row.get("created_at"));
            assertNull(row.get("movie_id"));

            // Trùng code
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                    "SALE10", 15, "2026-12-01", "2026-12-05"));

            // discount_percent ngoài 1..50
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                    "BAD0", 0, "2026-12-01", "2026-12-05"));
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                    "BAD51", 51, "2026-12-01", "2026-12-05"));

            // valid_to < valid_from
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                    "BADDATE", 20, "2026-12-10", "2026-12-01"));

            // movie_id không tồn tại
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "BADMOVIE", 20, 9999L, "2026-12-01", "2026-12-05"));

            // code > 20 ký tự
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                    "123456789012345678901", 20, "2026-12-01", "2026-12-05"));
        } finally {
            jdbcTemplate.execute("DROP TABLE IF EXISTS promotions");
        }
    }

    @Test
    void f2DoanhThuTheoPhongDungKetQua() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/fresher/f2_doanh_thu_theo_phong.sql"));
        assertEquals(4, rows.size());
        assertEquals(List.of("room_name", "so_suat", "doanh_thu"), lowerKeys(rows.get(0)));
        assertEquals("Phòng IMAX", rows.get(0).get("room_name"));
        assertEquals(4L, ((Number) rows.get(0).get("so_suat")).longValue());
        assertEquals(1254000L, ((Number) rows.get(0).get("doanh_thu")).longValue());
        assertEquals("Phòng 1", rows.get(1).get("room_name"));
        assertEquals(4L, ((Number) rows.get(1).get("so_suat")).longValue());
        assertEquals(1090000L, ((Number) rows.get(1).get("doanh_thu")).longValue());
    }

    @Test
    void f3PhimBanChayDungKetQua() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/fresher/f3_phim_ban_chay.sql"));
        assertEquals(3, rows.size());
        assertEquals(List.of("title", "so_luot_dat", "tong_ve"), lowerKeys(rows.get(0)));
        assertEquals("Biệt Đội Sấm Sét", rows.get(0).get("title"));
        assertEquals(3L, ((Number) rows.get(0).get("so_luot_dat")).longValue());
        assertEquals(9L, ((Number) rows.get(0).get("tong_ve")).longValue());
    }

    @Test
    void rangBuocAvailableSeatsKhongAmTrongSchema() {
        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("UPDATE showtimes SET available_seats = -1 WHERE id = 1"));
    }
}
