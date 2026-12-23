package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.DTOs.BookingView;
import com.scaler.bookMyShow.DTOs.PaymentRequest;
import com.scaler.bookMyShow.Exception.ApiException;
import com.scaler.bookMyShow.Model.Booking;
import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import com.scaler.bookMyShow.Model.ENUMS.PaymentGateway;
import com.scaler.bookMyShow.Model.ENUMS.PaymentStatus;
import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import com.scaler.bookMyShow.Model.ENUMS.SeatType;
import com.scaler.bookMyShow.Model.Payment;
import com.scaler.bookMyShow.Model.SeatShow;
import com.scaler.bookMyShow.Model.Show;
import com.scaler.bookMyShow.Model.User;
import com.scaler.bookMyShow.Repository.BookingRepository;
import com.scaler.bookMyShow.Repository.ShowRepository;
import com.scaler.bookMyShow.Repository.ShowSeatRepository;
import com.scaler.bookMyShow.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Seat lifecycle: available -> blocked (held while paying) -> booked.
 * A cancelled or expired hold puts the seat back to available.
 */
@Service
@RequiredArgsConstructor
public class BookingService {
    private final UserRepository userRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final BookingRepository bookingRepository;
    private final PricingService pricingService;

    @Value("${app.hold-seconds:300}")
    private int holdSeconds;

    /**
     * Holds the seats for one user, all or nothing. The status check is only safe because
     * lockSeats() has already locked the rows, so nobody can change them until we commit.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingView hold(int userId, int showId, Collection<Integer> requestedSeatIds) {
        TreeSet<Integer> seatIds = new TreeSet<>(requestedSeatIds);
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("User not found."));
        Show show = showRepository.findById(showId).orElseThrow(() -> ApiException.notFound("Show not found."));
        Date now = new Date();
        if (show.getStartTime().before(now)) {
            throw ApiException.conflict("This show has already started.");
        }
        if (bookingRepository.countForUser(userId, BookingStatus.Pending) > 0) {
            throw ApiException.conflict("Pay for or cancel the seats you are already holding first.");
        }

        List<SeatShow> seats = showSeatRepository.lockSeats(showId, seatIds);
        if (seats.size() != seatIds.size()) {
            throw ApiException.notFound("One of those seats is not part of this show.");
        }
        if (seats.stream().anyMatch(s -> s.getStatus() != SeatStatus.available)) {
            throw ApiException.conflict("Someone just took one of those seats. Pick another.");
        }

        Map<SeatType, Integer> prices = pricingService.pricesFor(show);
        Booking booking = new Booking();
        booking.setUser(user);
        booking.setShow(show);
        booking.setStatus(BookingStatus.Pending);
        booking.setAmount(seats.stream().mapToInt(s -> prices.get(s.getSeat().getSeatType())).sum());
        booking.setSeatLabels(seats.stream().map(s -> s.getSeat().label()).collect(Collectors.joining(", ")));
        booking.setBookingDate(now);
        booking.setExpiresAt(new Date(now.getTime() + holdSeconds * 1000L));
        bookingRepository.save(booking);

        for (SeatShow seat : seats) {
            seat.setStatus(SeatStatus.blocked);
            seat.setBlockedAt(now);
            seat.setBooking(booking);
        }
        return BookingView.of(booking);
    }

    /** Mock payment. Paying twice returns the same confirmed booking instead of charging again. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingView pay(int userId, int bookingId, PaymentRequest request) {
        Booking booking = lockOwned(userId, bookingId);
        if (booking.getStatus() == BookingStatus.Confirmed) {
            return BookingView.of(booking);
        }
        if (booking.getStatus() != BookingStatus.Pending || booking.getExpiresAt().before(new Date())) {
            throw ApiException.conflict("This hold has ended. Choose your seats again.");
        }

        Payment payment = new Payment();
        payment.setAmount((double) booking.getAmount());
        payment.setPaymentDate(new Date());
        payment.setPaymentGateway(PaymentGateway.RazorPay);
        payment.setPaymentMode(request.mode());
        payment.setRefNumber("MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setPaymentStatus(request.simulateFailure() ? PaymentStatus.Failed : PaymentStatus.Completed);
        booking.getPayments().add(payment);

        // A declined payment keeps the hold, so the user can retry until it expires.
        if (!request.simulateFailure()) {
            showSeatRepository.lockByBooking(bookingId).forEach(s -> s.setStatus(SeatStatus.booked));
            booking.setStatus(BookingStatus.Confirmed);
        }
        return BookingView.of(booking);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingView cancelHold(int userId, int bookingId) {
        Booking booking = lockOwned(userId, bookingId);
        if (booking.getStatus() == BookingStatus.Confirmed) {
            throw ApiException.conflict("This booking is already paid for.");
        }
        if (booking.getStatus() == BookingStatus.Pending) {
            release(booking, BookingStatus.Cancelled);
        }
        return BookingView.of(booking);
    }

    /** Re-checks under the lock, because the user may have paid since the job listed this id. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void expire(int bookingId) {
        bookingRepository.lockById(bookingId)
                .filter(b -> b.getStatus() == BookingStatus.Pending && b.getExpiresAt().before(new Date()))
                .ifPresent(b -> release(b, BookingStatus.Expired));
    }

    @Transactional(readOnly = true)
    public List<BookingView> history(int userId) {
        return bookingRepository.findHistory(userId).stream().map(BookingView::of).toList();
    }

    private Booking lockOwned(int userId, int bookingId) {
        return bookingRepository.lockById(bookingId)
                .filter(b -> b.getUser().getId() == userId)
                .orElseThrow(() -> ApiException.notFound("Booking not found."));
    }

    private void release(Booking booking, BookingStatus status) {
        for (SeatShow seat : showSeatRepository.lockByBooking(booking.getId())) {
            seat.setStatus(SeatStatus.available);
            seat.setBlockedAt(null);
            seat.setBooking(null);
        }
        booking.setStatus(status);
    }
}
