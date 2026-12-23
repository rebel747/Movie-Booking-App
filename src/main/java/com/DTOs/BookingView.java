package com.scaler.bookMyShow.DTOs;

import com.scaler.bookMyShow.Model.Booking;
import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import com.scaler.bookMyShow.Model.ENUMS.PaymentStatus;
import com.scaler.bookMyShow.Model.Payment;

import java.time.Instant;

public record BookingView(int id, BookingStatus status, String seats, int amount, String movie, String theater,
                          String screen, Instant startTime, long secondsLeft, String paymentRef) {

    /** Call inside a transaction, because it reads lazily loaded relations. */
    public static BookingView of(Booking b) {
        long secondsLeft = b.getStatus() == BookingStatus.Pending
                ? Math.max(0, (b.getExpiresAt().getTime() - System.currentTimeMillis()) / 1000)
                : 0;
        String paymentRef = b.getPayments().stream()
                .filter(p -> p.getPaymentStatus() == PaymentStatus.Completed)
                .map(Payment::getRefNumber)
                .findFirst().orElse(null);
        return new BookingView(b.getId(), b.getStatus(), b.getSeatLabels(), b.getAmount(),
                b.getShow().getMovie().getMovieName(), b.getShow().getTheater().getTheaterName(),
                b.getShow().getScreen().getName(), Instant.ofEpochMilli(b.getShow().getStartTime().getTime()),
                secondsLeft, paymentRef);
    }
}
