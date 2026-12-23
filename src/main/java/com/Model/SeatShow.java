package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;

/** One physical seat in one show. This is the row that gets locked during booking. */
@Getter
@Setter
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"show_id", "seat_id"}))
public class SeatShow extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_id")
    private Seat seat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "show_id")
    private Show show;

    /** The booking that currently owns this seat, or null when it is available. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @Enumerated(EnumType.STRING)
    private SeatStatus status;

    private Date blockedAt;
}
