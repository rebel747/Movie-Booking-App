package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Getter
@Setter
@Entity
public class Booking extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "show_id")
    private Show show;

    @Enumerated(EnumType.STRING)
    private BookingStatus status;

    private int amount;

    /** Seat names at booking time, kept so expired bookings still show what was held. */
    private String seatLabels;

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinColumn(name = "booking_id")
    private List<Payment> payments = new ArrayList<>();

    private Date bookingDate;
    private Date expiresAt;
}
