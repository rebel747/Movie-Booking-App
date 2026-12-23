package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.DTOs.MovieView;
import com.scaler.bookMyShow.DTOs.SeatMapView;
import com.scaler.bookMyShow.DTOs.ShowView;
import com.scaler.bookMyShow.Exception.ApiException;
import com.scaler.bookMyShow.Model.ENUMS.SeatType;
import com.scaler.bookMyShow.Model.Movie;
import com.scaler.bookMyShow.Model.Show;
import com.scaler.bookMyShow.Repository.ShowRepository;
import com.scaler.bookMyShow.Repository.ShowSeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final PricingService pricingService;

    public List<MovieView> upcomingMovies() {
        Map<Integer, MovieView> movies = new LinkedHashMap<>();
        for (Show show : showRepository.findUpcoming(new Date())) {
            Movie m = show.getMovie();
            movies.computeIfAbsent(m.getId(), id -> new MovieView(id, m.getMovieName(), m.getRating(),
                    List.copyOf(m.getLanguages()), new ArrayList<>())).shows().add(view(show));
        }
        return List.copyOf(movies.values());
    }

    public SeatMapView seatMap(int showId) {
        Show show = showRepository.findById(showId)
                .filter(s -> !s.isDemo())
                .orElseThrow(() -> ApiException.notFound("Show not found."));
        Map<SeatType, Integer> prices = pricingService.pricesFor(show);
        List<SeatMapView.SeatView> seats = showSeatRepository.findSeatMap(showId).stream()
                .map(s -> new SeatMapView.SeatView(s.getId(), s.getSeat().label(), s.getSeat().getRowValue(),
                        s.getSeat().getColumnValue(), s.getSeat().getSeatType(),
                        prices.get(s.getSeat().getSeatType()), s.getStatus()))
                .toList();
        return new SeatMapView(view(show), seats);
    }

    private ShowView view(Show s) {
        int fromPrice = pricingService.pricesFor(s).values().stream().mapToInt(Integer::intValue).min().orElse(0);
        return new ShowView(s.getId(), s.getMovie().getMovieName(), s.getTheater().getTheaterName(),
                s.getTheater().getCity().getName(), s.getScreen().getName(),
                Instant.ofEpochMilli(s.getStartTime().getTime()), fromPrice);
    }
}
