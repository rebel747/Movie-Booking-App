package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.Feature;
import com.scaler.bookMyShow.Model.ENUMS.ScreenStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
@Getter
@Setter
@Entity
public class Screen extends BaseEntity{
    private String name;
    @Enumerated(EnumType.STRING)
    private ScreenStatus status;
    @ElementCollection
    private List<Feature> features;
    @OneToMany
    @JoinColumn
    private List<Seat> seats;

    @ManyToOne
    private Theater theater;

}
