package com.scaler.bookMyShow.Repository;

import com.scaler.bookMyShow.Model.Show;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface ShowRepository extends JpaRepository<Show, Integer> {

    /** Loads everything the listing needs in one query, avoiding one extra query per show. */
    @Query("""
            select distinct s from Show s
            join fetch s.movie
            join fetch s.screen
            join fetch s.theater t
            join fetch t.city
            left join fetch s.showSeatTypes
            where s.demo = false and s.startTime > :now
            order by s.startTime
            """)
    List<Show> findUpcoming(@Param("now") Date now);

    Optional<Show> findFirstByDemoTrue();

    boolean existsByDemoFalseAndStartTimeBetween(Date from, Date to);
}
