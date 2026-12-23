package com.scaler.bookMyShow.DTOs;

import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import com.scaler.bookMyShow.Model.ENUMS.SeatType;

import java.util.List;

public record SeatMapView(ShowView show, List<SeatView> seats) {
    public record SeatView(int id, String label, int row, int column, SeatType type, int price, SeatStatus status) {
    }
}
