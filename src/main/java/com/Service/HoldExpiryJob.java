package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import com.scaler.bookMyShow.Repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

/** Releases seats whose five minutes ran out. Each booking gets its own short transaction. */
@Slf4j
@Component
@RequiredArgsConstructor
public class HoldExpiryJob {
    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    @Scheduled(fixedDelay = 10_000)
    public void releaseExpiredHolds() {
        for (Integer id : bookingRepository.findOverdueIds(BookingStatus.Pending, new Date())) {
            try {
                bookingService.expire(id);
            } catch (RuntimeException e) {
                log.warn("Could not expire booking {}, will retry on the next run", id, e);
            }
        }
    }
}
