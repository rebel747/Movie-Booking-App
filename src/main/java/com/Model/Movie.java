package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.Language;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
@Entity
@Getter
@Setter
public class Movie extends BaseEntity{
    private String movieName;
    private int rating;
    @ElementCollection
    @Enumerated(EnumType.STRING)
    private List<Language> languages;
}
