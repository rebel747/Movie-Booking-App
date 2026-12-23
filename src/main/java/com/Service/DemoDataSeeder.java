package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.Model.*;
import com.scaler.bookMyShow.Model.ENUMS.Language;
import com.scaler.bookMyShow.Model.ENUMS.ScreenStatus;
import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import com.scaler.bookMyShow.Model.ENUMS.SeatType;
import com.scaler.bookMyShow.Model.ENUMS.TheaterStatus;
import com.scaler.bookMyShow.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Creates invented movies and keeps three days of shows open, so the live demo is never empty. */
@Component
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {
    public static final String SIM_USER_PREFIX = "sim-user-";
    public static final int SIM_USERS = 50;
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int DAYS_OPEN = 3;
    private static final int COLUMNS = 10;

    private final MovieRepository movieRepository;
    private final CityRepository cityRepository;
    private final TheaterRepository theaterRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final ShowSeatTypeRepository showSeatTypeRepository;
    private final UserRepository userRepository;
    private final TransactionTemplate transactionTemplate;

    @Override
    public void run(ApplicationArguments args) {
        openShows();
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void openShows() {
        transactionTemplate.executeWithoutResult(tx -> {
            if (movieRepository.count() == 0) {
                createCatalog();
            }
            LocalDate today = LocalDate.now(INDIA);
            for (int day = 0; day < DAYS_OPEN; day++) {
                createShowsOn(today.plusDays(day));
            }
        });
    }

    private void createCatalog() {
        movie("The Last Lighthouse", 9, Language.English, Language.Hindi);
        movie("Monsoon Express", 8, Language.Hindi);
        movie("Paper Satellites", 7, Language.English);

        screen("Marigold Cinema", "New Delhi", "Screen 1", 6);
        screen("Lakeside Talkies", "Bengaluru", "Screen 2", 6);

        Screen raceScreen = screen("Race Lab", "Demo", "One seat", 0);
        Show race = show(movieRepository.findAll().get(0), raceScreen,
                Date.from(ZonedDateTime.now(INDIA).plusYears(20).toInstant()));
        race.setDemo(true);
        addSeats(race, raceScreen);

        List<User> users = new ArrayList<>();
        for (int i = 1; i <= SIM_USERS; i++) {
            User user = new User();
            user.setName("Simulated user " + i);
            user.setEmail(SIM_USER_PREFIX + i + "@demo.invalid");
            user.setPassword(UserService.NO_PASSWORD);
            users.add(user);
        }
        userRepository.saveAll(users);
    }

    private void createShowsOn(LocalDate day) {
        Date from = at(day, LocalTime.MIN);
        Date to = at(day, LocalTime.of(23, 59, 59));
        if (showRepository.existsByDemoFalseAndStartTimeBetween(from, to)) {
            return;
        }
        List<Movie> movies = movieRepository.findAll();
        LocalTime[] slots = {LocalTime.of(11, 0), LocalTime.of(16, 15), LocalTime.of(20, 30)};
        int offset = 0;
        for (Screen screen : screenRepository.findAll()) {
            if (screen.getSeats().size() == 1) {
                continue; // the race screen
            }
            for (int i = 0; i < slots.length; i++) {
                Show show = show(movies.get((i + offset) % movies.size()), screen, at(day, slots[i]));
                addSeats(show, screen);
            }
            offset++;
        }
    }

    private void movie(String name, int rating, Language... languages) {
        Movie movie = new Movie();
        movie.setMovieName(name);
        movie.setRating(rating);
        movie.setLanguages(new ArrayList<>(List.of(languages)));
        movieRepository.save(movie);
    }

    /** rows = 0 makes a screen with a single seat, used by the race. */
    private Screen screen(String theaterName, String cityName, String name, int rows) {
        City city = new City();
        city.setName(cityName);
        cityRepository.save(city);

        Theater theater = new Theater();
        theater.setTheaterName(theaterName);
        theater.setCity(city);
        theater.setStatus(TheaterStatus.Available);
        theaterRepository.save(theater);

        List<Seat> seats = new ArrayList<>();
        if (rows == 0) {
            seats.add(seat(0, 0, SeatType.Gold));
        }
        for (int row = 0; row < rows; row++) {
            SeatType type = row < 2 ? SeatType.Silver : row < 5 ? SeatType.Gold : SeatType.Platinum;
            for (int column = 0; column < COLUMNS; column++) {
                seats.add(seat(row, column, type));
            }
        }

        Screen screen = new Screen();
        screen.setName(name);
        screen.setTheater(theater);
        screen.setStatus(ScreenStatus.Available);
        screen.setSeats(new ArrayList<>(seatRepository.saveAll(seats)));
        return screenRepository.save(screen);
    }

    private static Seat seat(int row, int column, SeatType type) {
        Seat seat = new Seat();
        seat.setRowValue(row);
        seat.setColumnValue(column);
        seat.setSeatNumber(row * COLUMNS + column + 1);
        seat.setSeatType(type);
        return seat;
    }

    private Show show(Movie movie, Screen screen, Date start) {
        Show show = new Show();
        show.setMovie(movie);
        show.setScreen(screen);
        show.setTheater(screen.getTheater());
        show.setStartTime(start);
        show.setEndTime(new Date(start.getTime() + 150 * 60_000L));
        return showRepository.save(show);
    }

    private void addSeats(Show show, Screen screen) {
        price(show, SeatType.Silver, 180);
        price(show, SeatType.Gold, 260);
        price(show, SeatType.Platinum, 420);
        List<SeatShow> seats = new ArrayList<>();
        for (Seat seat : screen.getSeats()) {
            SeatShow seatShow = new SeatShow();
            seatShow.setShow(show);
            seatShow.setSeat(seat);
            seatShow.setStatus(SeatStatus.available);
            seats.add(seatShow);
        }
        showSeatRepository.saveAll(seats);
    }

    private void price(Show show, SeatType type, int amount) {
        ShowSeatType price = new ShowSeatType();
        price.setShow(show);
        price.setSeatType(type);
        price.setPrice(amount);
        showSeatTypeRepository.save(price);
    }

    private static Date at(LocalDate day, LocalTime time) {
        return Date.from(day.atTime(time).atZone(INDIA).toInstant());
    }
}
