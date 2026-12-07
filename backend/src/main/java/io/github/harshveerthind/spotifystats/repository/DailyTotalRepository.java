package io.github.harshveerthind.spotifystats.repository;

import io.github.harshveerthind.spotifystats.entity.DailyTotal;
import io.github.harshveerthind.spotifystats.entity.DailyTotalId;
import io.github.harshveerthind.spotifystats.repository.projection.DailyTotalRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface DailyTotalRepository extends JpaRepository<DailyTotal, DailyTotalId> {

    /**
     * Daily rows between two UTC days (both inclusive), with the top track and artist names.
     * Left joins because a day can have no top track (for example only one unfinished play).
     */
    @Query("""
            select new io.github.harshveerthind.spotifystats.repository.projection.DailyTotalRow(
                d.id.day, d.minutesListened, d.repeats, d.skips,
                d.topTrackId, d.topArtistId, t.title, a.name)
            from DailyTotal d
            left join Track t on t.trackId = d.topTrackId
            left join Artist a on a.artistId = d.topArtistId
            where d.id.userId = :userId and d.id.day >= :start and d.id.day <= :end
            order by d.id.day asc
            """)
    List<DailyTotalRow> findDays(@Param("userId") String userId, @Param("start") Instant start,
                                 @Param("end") Instant end);
}
