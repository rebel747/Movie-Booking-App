package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.SeatType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
public class ShowSeatType extends BaseEntity{
    private int price;
    @ManyToOne
    @JoinColumn(name = "show_id")
    private Show show;
    @Enumerated(EnumType.STRING)
    private SeatType seatType;
}
