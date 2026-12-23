package com.scaler.bookMyShow.DTOs;

import com.scaler.bookMyShow.Model.ENUMS.PaymentMode;
import jakarta.validation.constraints.NotNull;

/** simulateFailure lets a visitor see what happens when a payment is declined. */
public record PaymentRequest(@NotNull PaymentMode mode, boolean simulateFailure) {
}
