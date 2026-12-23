package com.scaler.bookMyShow;

import com.scaler.bookMyShow.DTOs.BookingView;
import com.scaler.bookMyShow.DTOs.PaymentRequest;
import com.scaler.bookMyShow.DTOs.RaceResult;
import com.scaler.bookMyShow.DTOs.SeatMapView;
import com.scaler.bookMyShow.DTOs.SignUpRequest;
import com.scaler.bookMyShow.Exception.ApiException;
import com.scaler.bookMyShow.Model.Booking;
import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import com.scaler.bookMyShow.Model.ENUMS.PaymentMode;
import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import com.scaler.bookMyShow.Model.User;
import com.scaler.bookMyShow.Repository.BookingRepository;
import com.scaler.bookMyShow.Service.BookingService;
import com.scaler.bookMyShow.Service.CatalogService;
import com.scaler.bookMyShow.Service.HoldExpiryJob;
import com.scaler.bookMyShow.Service.RaceDemoService;
import com.scaler.bookMyShow.Service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class BookingFlowTests {
    @Autowired BookingService bookingService;
    @Autowired CatalogService catalogService;
    @Autowired UserService userService;
    @Autowired RaceDemoService raceDemoService;
    @Autowired HoldExpiryJob holdExpiryJob;
    @Autowired BookingRepository bookingRepository;

    @Test
    void fiftyUsersOneSeatExactlyOneWins() {
        for (int round = 0; round < 10; round++) {
            RaceResult result = raceDemoService.run(true);
            assertEquals(50, result.attempts());
            assertEquals(1, result.succeeded());
            assertEquals(49, result.rejected());
            assertEquals(0, result.errors());
        }
    }

    @Test
    void payingConfirmsSeatsAndIsSafeToRepeat() {
        int userId = userService.createGuest().getId();
        int showId = anyShow();
        List<SeatMapView.SeatView> seats = freeSeats(showId, 2);
        BookingView held = hold(userId, showId, seats);
        assertEquals(seats.get(0).price() + seats.get(1).price(), held.amount());
        assertEquals(SeatStatus.blocked, status(showId, seats.get(0).id()));

        BookingView declined = bookingService.pay(userId, held.id(), new PaymentRequest(PaymentMode.UPI, true));
        assertEquals(BookingStatus.Pending, declined.status());

        BookingView paid = bookingService.pay(userId, held.id(), new PaymentRequest(PaymentMode.UPI, false));
        BookingView again = bookingService.pay(userId, held.id(), new PaymentRequest(PaymentMode.UPI, false));
        assertEquals(BookingStatus.Confirmed, paid.status());
        assertEquals(paid.paymentRef(), again.paymentRef());
        assertEquals(SeatStatus.booked, status(showId, seats.get(0).id()));
    }

    @Test
    void takenSeatRejectsTheWholeRequest() {
        int showId = anyShow();
        List<SeatMapView.SeatView> seats = freeSeats(showId, 2);
        hold(userService.createGuest().getId(), showId, seats.subList(0, 1));
        int second = userService.createGuest().getId();
        assertThrows(ApiException.class, () -> hold(second, showId, seats));
        assertEquals(SeatStatus.available, status(showId, seats.get(1).id()));
    }

    @Test
    void expiredHoldReleasesSeats() {
        int userId = userService.createGuest().getId();
        int showId = anyShow();
        List<SeatMapView.SeatView> seats = freeSeats(showId, 1);
        BookingView held = hold(userId, showId, seats);
        Booking booking = bookingRepository.findById(held.id()).orElseThrow();
        booking.setExpiresAt(new Date(System.currentTimeMillis() - 5_000));
        bookingRepository.save(booking);

        assertThrows(ApiException.class,
                () -> bookingService.pay(userId, held.id(), new PaymentRequest(PaymentMode.UPI, false)));
        holdExpiryJob.releaseExpiredHolds();
        assertEquals(SeatStatus.available, status(showId, seats.get(0).id()));
    }

    @Test
    void cannotPayForSomeoneElsesBooking() {
        int showId = anyShow();
        BookingView held = hold(userService.createGuest().getId(), showId, freeSeats(showId, 1));
        int stranger = userService.createGuest().getId();
        assertThrows(ApiException.class,
                () -> bookingService.pay(stranger, held.id(), new PaymentRequest(PaymentMode.UPI, false)));
    }

    @Test
    void signUpHashesPasswordAndRejectsDuplicateEmail() {
        SignUpRequest request = new SignUpRequest("Asha", "Asha" + System.nanoTime() + "@example.com", "correct-horse");
        User user = userService.signUp(request);
        assertNotEquals("correct-horse", user.getPassword());
        assertEquals(user.getId(), userService.login(request.email(), "correct-horse").getId());
        assertThrows(ApiException.class, () -> userService.login(request.email(), "wrong-password"));
        assertThrows(ApiException.class, () -> userService.signUp(request));
    }

    private int anyShow() {
        List<com.scaler.bookMyShow.DTOs.ShowView> shows = catalogService.upcomingMovies().get(0).shows();
        return shows.get(shows.size() - 1).id();
    }

    private List<SeatMapView.SeatView> freeSeats(int showId, int count) {
        return catalogService.seatMap(showId).seats().stream()
                .filter(s -> s.status() == SeatStatus.available).limit(count).toList();
    }

    private BookingView hold(int userId, int showId, List<SeatMapView.SeatView> seats) {
        return bookingService.hold(userId, showId, seats.stream().map(SeatMapView.SeatView::id).toList());
    }

    private SeatStatus status(int showId, int seatId) {
        return catalogService.seatMap(showId).seats().stream()
                .filter(s -> s.id() == seatId).findFirst().orElseThrow().status();
    }
}
