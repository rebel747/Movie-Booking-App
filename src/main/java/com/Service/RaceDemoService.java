package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.DTOs.RaceResult;
import com.scaler.bookMyShow.Exception.ApiException;
import com.scaler.bookMyShow.Model.Booking;
import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import com.scaler.bookMyShow.Model.SeatShow;
import com.scaler.bookMyShow.Model.Show;
import com.scaler.bookMyShow.Model.User;
import com.scaler.bookMyShow.Repository.BookingRepository;
import com.scaler.bookMyShow.Repository.ShowRepository;
import com.scaler.bookMyShow.Repository.ShowSeatRepository;
import com.scaler.bookMyShow.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Sends 50 users after one seat. "locked" uses the real BookingService. "unlocked" repeats this
 * project's first version, which checked the seat and then saved it with no transaction or lock.
 * It runs on a hidden one-seat show, so it can never touch a visitor's booking.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RaceDemoService {
    private final BookingService bookingService;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final TransactionTemplate transactionTemplate;
    private final AtomicBoolean running = new AtomicBoolean();

    public RaceResult run(boolean locked) {
        if (!running.compareAndSet(false, true)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Another visitor is running the race. Try again in a moment.");
        }
        try {
            return race(locked);
        } finally {
            running.set(false);
        }
    }

    private RaceResult race(boolean locked) {
        int showId = showRepository.findFirstByDemoTrue()
                .orElseThrow(() -> ApiException.notFound("The race show has not been set up."))
                .getId();
        int seatId = showSeatRepository.findSeatMap(showId).get(0).getId();
        List<User> users = userRepository.findByEmailStartingWith(DemoDataSeeder.SIM_USER_PREFIX);
        reset(showId);

        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(users.size());
        long startedAt;
        try {
            for (User user : users) {
                pool.submit(() -> {
                    try {
                        start.await();
                        if (locked) {
                            bookingService.hold(user.getId(), showId, List.of(seatId));
                        } else {
                            holdWithoutLock(user, showId, seatId);
                        }
                        succeeded.incrementAndGet();
                    } catch (ApiException e) {
                        rejected.incrementAndGet();
                    } catch (Exception e) {
                        errors.incrementAndGet();
                        log.warn("Race attempt failed unexpectedly", e);
                    }
                });
            }
            startedAt = System.nanoTime();
            start.countDown();
            pool.shutdown();
            if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The race took too long. Try again.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The race was interrupted.");
        } finally {
            pool.shutdownNow();
        }
        long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
        reset(showId);
        return new RaceResult(locked ? "locked" : "unlocked", users.size(),
                succeeded.get(), rejected.get(), errors.get(), durationMs);
    }

    /** Deliberately broken: two users can both read "available" before either one saves. */
    private void holdWithoutLock(User user, int showId, int seatId) {
        Show show = showRepository.findById(showId).orElseThrow();
        SeatShow seat = showSeatRepository.findById(seatId).orElseThrow();
        if (seat.getStatus() != SeatStatus.available) {
            throw ApiException.conflict("Seat not available");
        }
        seat.setStatus(SeatStatus.blocked);
        seat.setBlockedAt(new Date());
        showSeatRepository.save(seat);

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setShow(show);
        booking.setStatus(BookingStatus.Cancelled);
        booking.setBookingDate(new Date());
        bookingRepository.save(booking);
    }

    private void reset(int showId) {
        transactionTemplate.executeWithoutResult(tx -> {
            showSeatRepository.resetShow(showId, SeatStatus.available);
            bookingRepository.deleteForShow(showId);
        });
    }
}
