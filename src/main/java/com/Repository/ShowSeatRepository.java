package com.scaler.bookMyShow.Repository;

import com.scaler.bookMyShow.Model.ENUMS.SeatStatus;
import com.scaler.bookMyShow.Model.SeatShow;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ShowSeatRepository extends JpaRepository<SeatShow, Integer> {

    /**
     * SELECT ... FOR UPDATE. A second transaction asking for any of these rows waits here
     * until the first one commits, then reads the committed status. Ordering by id makes
     * every transaction take its locks in the same order, which avoids deadlocks.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SeatShow s where s.show.id = :showId and s.id in :ids order by s.id")
    List<SeatShow> lockSeats(@Param("showId") int showId, @Param("ids") Collection<Integer> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SeatShow s where s.booking.id = :bookingId order by s.id")
    List<SeatShow> lockByBooking(@Param("bookingId") int bookingId);

    @Query("""
            select s from SeatShow s join fetch s.seat seat
            where s.show.id = :showId order by seat.rowValue, seat.columnValue
            """)
    List<SeatShow> findSeatMap(@Param("showId") int showId);

    @Modifying(clearAutomatically = true)
    @Query("update SeatShow s set s.status = :status, s.booking = null, s.blockedAt = null where s.show.id = :showId")
    void resetShow(@Param("showId") int showId, @Param("status") SeatStatus status);
}
