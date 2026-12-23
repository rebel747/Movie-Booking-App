package com.scaler.bookMyShow.Controller;

import com.scaler.bookMyShow.DTOs.BookingRequest;
import com.scaler.bookMyShow.DTOs.BookingView;
import com.scaler.bookMyShow.DTOs.PaymentRequest;
import com.scaler.bookMyShow.Service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {
    private final BookingService bookingService;

    @GetMapping
    public List<BookingView> mine(Authentication auth) {
        return bookingService.history(userId(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingView hold(Authentication auth, @Valid @RequestBody BookingRequest body) {
        return bookingService.hold(userId(auth), body.showId(), body.seatIds());
    }

    @PostMapping("/{bookingId}/pay")
    public BookingView pay(Authentication auth, @PathVariable("bookingId") int bookingId,
                           @Valid @RequestBody PaymentRequest body) {
        return bookingService.pay(userId(auth), bookingId, body);
    }

    @PostMapping("/{bookingId}/cancel")
    public BookingView cancel(Authentication auth, @PathVariable("bookingId") int bookingId) {
        return bookingService.cancelHold(userId(auth), bookingId);
    }

    private static int userId(Authentication auth) {
        return Integer.parseInt(auth.getName());
    }
}
