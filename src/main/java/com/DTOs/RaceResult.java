package com.scaler.bookMyShow.DTOs;

/** "succeeded" counts how many users were told they got the same seat. The right answer is 1. */
public record RaceResult(String mode, int attempts, int succeeded, int rejected, int errors, long durationMs) {
}
