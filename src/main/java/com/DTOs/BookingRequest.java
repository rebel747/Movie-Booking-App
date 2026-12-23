package com.scaler.bookMyShow.DTOs;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** There is no userId here on purpose: the server takes it from the login session. */
public record BookingRequest(
        int showId,
        @NotEmpty @Size(max = 6) List<@NotNull Integer> seatIds) {
}
