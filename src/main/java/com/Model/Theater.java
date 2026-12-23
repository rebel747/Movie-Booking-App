package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.TheaterStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
@Entity
@Getter
@Setter
public class Theater extends BaseEntity{
    private String theaterName;
    @ManyToOne
    @JoinColumn(name = "city_id")
    private City city;

    @Enumerated(EnumType.STRING)
    private TheaterStatus status;
}
