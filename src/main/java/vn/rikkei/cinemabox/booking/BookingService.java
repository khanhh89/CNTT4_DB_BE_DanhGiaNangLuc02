package vn.rikkei.cinemabox.booking;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
public class BookingService {
    private final BookingRepository bookingRepository;
    public BookingService(BookingRepository bookingRepository){
        this.bookingRepository = bookingRepository;
    }
    @Transactional(readOnly = true)
    public BookingDetailResponse getById(Long id){
        Booking booking = bookingRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Khong tim thay ve cos id la: "+id));
        return BookingDetailResponse.from(booking);
    }
}
