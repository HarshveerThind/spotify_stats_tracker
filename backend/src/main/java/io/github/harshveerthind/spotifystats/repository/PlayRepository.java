package io.github.harshveerthind.spotifystats.repository;

import io.github.harshveerthind.spotifystats.entity.Play;
import io.github.harshveerthind.spotifystats.repository.projection.ArtistMinutesRow;
import io.github.harshveerthind.spotifystats.repository.projection.DayPlayRow;
import io.github.harshveerthind.spotifystats.repository.projection.RecentPlayRow;
import io.github.harshveerthind.spotifystats.repository.projection.SkippedTrackRow;
import io.github.harshveerthind.spotifystats.repository.projection.TrackMinutesRow;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * All window queries use a half-open range: start inclusive, end exclusive.
 * Sums use coalesce so a window with no listening time returns 0 instead of null,
 * which also keeps the "order by total desc" queries correct on PostgreSQL
 * (where nulls would otherwise sort first).
 */
public interface PlayRepository extends JpaRepository<Play, Long> {

    boolean existsByUserIdAndPlayedAt(String userId, Instant playedAt);

    Optional<Play> findByUserIdAndPlayedAt(String userId, Instant playedAt);

    /** The newest play strictly before the given time. */
    Optional<Play> findFirstByUserIdAndPlayedAtBeforeOrderByPlayedAtDesc(String userId, Instant before);

    @Query("""
            select coalesce(sum(p.elapsedMs), 0L) from Play p
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            """)
    long sumElapsedMs(@Param("userId") String userId, @Param("start") Instant start, @Param("end") Instant end);

    @Query("""
            select count(p) from Play p
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            """)
    long countPlays(@Param("userId") String userId, @Param("start") Instant start, @Param("end") Instant end);

    @Query("""
            select count(distinct p.track.trackId) from Play p
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            """)
    long countDistinctTracks(@Param("userId") String userId, @Param("start") Instant start, @Param("end") Instant end);

    @Query("""
            select count(p) from Play p
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end and p.skipped = true
            """)
    long countSkips(@Param("userId") String userId, @Param("start") Instant start, @Param("end") Instant end);

    /** Tracks ranked by total listening time. Ties are broken by id so results are stable. */
    @Query("""
            select new io.github.harshveerthind.spotifystats.repository.projection.TrackMinutesRow(
                t.trackId, t.title, coalesce(sum(p.elapsedMs), 0L))
            from Play p join p.track t
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            group by t.trackId, t.title
            order by coalesce(sum(p.elapsedMs), 0L) desc, t.trackId
            """)
    List<TrackMinutesRow> topTracks(@Param("userId") String userId, @Param("start") Instant start,
                                    @Param("end") Instant end, Pageable pageable);

    /** Artists ranked by total listening time. Ties are broken by id so results are stable. */
    @Query("""
            select new io.github.harshveerthind.spotifystats.repository.projection.ArtistMinutesRow(
                a.artistId, a.name, coalesce(sum(p.elapsedMs), 0L))
            from Play p join p.track t join t.artist a
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            group by a.artistId, a.name
            order by coalesce(sum(p.elapsedMs), 0L) desc, a.artistId
            """)
    List<ArtistMinutesRow> topArtists(@Param("userId") String userId, @Param("start") Instant start,
                                      @Param("end") Instant end, Pageable pageable);

    @Query("""
            select new io.github.harshveerthind.spotifystats.repository.projection.RecentPlayRow(
                p.playedAt, p.elapsedMs, p.skipped, t.title, a.name, t.albumName)
            from Play p join p.track t join t.artist a
            where p.userId = :userId
            order by p.playedAt desc
            """)
    List<RecentPlayRow> recentPlays(@Param("userId") String userId, Pageable pageable);

    /** Tracks with the most skips first, then the most plays. */
    @Query("""
            select new io.github.harshveerthind.spotifystats.repository.projection.SkippedTrackRow(
                t.trackId, t.title, a.name, count(p),
                sum(case when p.skipped = true then 1L else 0L end),
                coalesce(sum(p.elapsedMs), 0L))
            from Play p join p.track t join t.artist a
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            group by t.trackId, t.title, a.name
            order by sum(case when p.skipped = true then 1L else 0L end) desc, count(p) desc, t.trackId
            """)
    List<SkippedTrackRow> mostSkipped(@Param("userId") String userId, @Param("start") Instant start,
                                      @Param("end") Instant end, Pageable pageable);

    /** Every play in a window with track and artist ids, oldest first. */
    @Query("""
            select new io.github.harshveerthind.spotifystats.repository.projection.DayPlayRow(
                p.playedAt, p.elapsedMs, p.skipped, t.trackId, t.title, a.artistId, a.name, t.albumName)
            from Play p join p.track t join t.artist a
            where p.userId = :userId and p.playedAt >= :start and p.playedAt < :end
            order by p.playedAt asc
            """)
    List<DayPlayRow> playsBetween(@Param("userId") String userId, @Param("start") Instant start,
                                  @Param("end") Instant end);
}
