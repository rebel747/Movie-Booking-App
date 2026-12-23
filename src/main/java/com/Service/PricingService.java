package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.Model.ENUMS.SeatType;
import com.scaler.bookMyShow.Model.Show;
import com.scaler.bookMyShow.Model.ShowSeatType;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.Map;

/** Prices depend on the show and the seat type. They are never taken from the browser. */
@Service
public class PricingService {
    public Map<SeatType, Integer> pricesFor(Show show) {
        Map<SeatType, Integer> prices = new EnumMap<>(SeatType.class);
        for (ShowSeatType t : show.getShowSeatTypes()) {
            prices.put(t.getSeatType(), t.getPrice());
        }
        return prices;
    }
}
