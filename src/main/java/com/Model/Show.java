package com.scaler.bookMyShow.Model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "shows")
public class Show extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    private Date startTime;
    private Date endTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "screen_id")
    private Screen screen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "theater_id")
    private Theater theater;

    /** True only for the one-seat show used by the 50-user race. Hidden from listings. */
    private boolean demo;

    @OneToMany(mappedBy = "show")
    private List<SeatShow> seatShows;

    @OneToMany(mappedBy = "show")
    private List<ShowSeatType> showSeatTypes;
}
