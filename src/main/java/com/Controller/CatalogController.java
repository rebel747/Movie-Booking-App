package com.scaler.bookMyShow.Controller;

import com.scaler.bookMyShow.DTOs.MovieView;
import com.scaler.bookMyShow.DTOs.SeatMapView;
import com.scaler.bookMyShow.Service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService catalogService;

    @GetMapping("/movies")
    public List<MovieView> movies() {
        return catalogService.upcomingMovies();
    }

    @GetMapping("/shows/{showId}/seats")
    public SeatMapView seats(@PathVariable("showId") int showId) {
        return catalogService.seatMap(showId);
    }
}
