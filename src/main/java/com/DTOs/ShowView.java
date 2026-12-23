package com.scaler.bookMyShow.DTOs;

import java.time.Instant;

public record ShowView(int id, String movie, String theater, String city, String screen,
                       Instant startTime, int fromPrice) {
}
