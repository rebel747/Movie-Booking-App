package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.SeatType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
public class Seat extends BaseEntity {
    private int seatNumber;
    private int rowValue;
    private int columnValue;

    @Enumerated(EnumType.STRING)
    private SeatType seatType;

    /** Row 0, column 3 becomes "A4". */
    public String label() {
        return (char) ('A' + rowValue) + String.valueOf(columnValue + 1);
    }
}
