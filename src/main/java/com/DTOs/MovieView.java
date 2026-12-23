package com.scaler.bookMyShow.DTOs;

import com.scaler.bookMyShow.Model.ENUMS.Language;

import java.util.List;

public record MovieView(int id, String name, int rating, List<Language> languages, List<ShowView> shows) {
}
