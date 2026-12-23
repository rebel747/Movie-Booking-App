package com.scaler.bookMyShow.Repository;

import com.scaler.bookMyShow.Model.Booking;
import com.scaler.bookMyShow.Model.ENUMS.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Integer> {

    /** Locks the booking so paying, cancelling and expiring can never overlap. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> lockById(@Param("id") int id);

    @Query("""
            select b from Booking b
            join fetch b.show s join fetch s.movie join fetch s.theater join fetch s.screen
            where b.user.id = :userId order by b.id desc
            """)
    List<Booking> findHistory(@Param("userId") int userId);

    @Query("select count(b) from Booking b where b.user.id = :userId and b.status = :status")
    long countForUser(@Param("userId") int userId, @Param("status") BookingStatus status);

    @Query("select b.id from Booking b where b.status = :status and b.expiresAt < :now")
    List<Integer> findOverdueIds(@Param("status") BookingStatus status, @Param("now") Date now);

    @Modifying(clearAutomatically = true)
    @Query("delete from Booking b where b.show.id = :showId")
    void deleteForShow(@Param("showId") int showId);
}
