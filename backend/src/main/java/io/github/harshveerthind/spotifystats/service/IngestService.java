package io.github.harshveerthind.spotifystats.service;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.harshveerthind.spotifystats.client.SpotifyApiClient;
import io.github.harshveerthind.spotifystats.client.TokenRefresher;
import io.github.harshveerthind.spotifystats.dto.SyncCounts;
import io.github.harshveerthind.spotifystats.entity.Artist;
import io.github.harshveerthind.spotifystats.entity.Play;
import io.github.harshveerthind.spotifystats.entity.Track;
import io.github.harshveerthind.spotifystats.entity.UserInfo;
import io.github.harshveerthind.spotifystats.repository.ArtistRepository;
import io.github.harshveerthind.spotifystats.repository.PlayRepository;
import io.github.harshveerthind.spotifystats.repository.TrackRepository;
import io.github.harshveerthind.spotifystats.repository.UserInfoRepository;
import io.github.harshveerthind.spotifystats.util.PlayTiming;
import io.github.harshveerthind.spotifystats.util.TimeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Pulls "recently played" from Spotify and stores it. Split in two steps so the
 * Spotify HTTP calls happen outside the database transaction:
 * <ol>
 *   <li>{@link #fetchNewPlays} calls Spotify and normalizes the items</li>
 *   <li>{@link #persist} writes artists, tracks and plays, then works out listening time and skips</li>
 * </ol>
 */
@Service
public class IngestService {

    private final SpotifyApiClient spotify;
    private final UserInfoRepository users;
    private final ArtistRepository artists;
    private final TrackRepository tracks;
    private final PlayRepository plays;

    public IngestService(SpotifyApiClient spotify, UserInfoRepository users, ArtistRepository artists,
                         TrackRepository tracks, PlayRepository plays) {
        this.spotify = spotify;
        this.users = users;
        this.artists = artists;
        this.tracks = tracks;
        this.plays = plays;
    }

    /** Fetches everything played since the user's cursor, oldest first. */
    public List<NormalizedPlay> fetchNewPlays(String userId, String accessToken, TokenRefresher refresher) {
        Instant cursor = users.findById(userId).map(UserInfo::getLastRecentCursor).orElse(null);
        List<JsonNode> items = spotify.fetchRecentlyPlayed(accessToken, cursor, refresher);
        return normalize(items);
    }

    /** Keeps music tracks only (podcast episodes are skipped) and sorts them oldest first. */
    static List<NormalizedPlay> normalize(List<JsonNode> items) {
        List<NormalizedPlay> result = new ArrayList<>();
        for (JsonNode item : items) {
            JsonNode track = item.path("track");
            if (!"track".equals(track.path("type").asText())) {
                continue;
            }
            // Local files have no Spotify id and cannot be stored against the tracks table
            String trackId = textOrNull(track.get("id"));
            JsonNode firstArtist = track.path("artists").path(0);
            String artistId = textOrNull(firstArtist.get("id"));
            if (trackId == null || artistId == null) {
                continue;
            }
            result.add(new NormalizedPlay(
                    TimeUtil.parseSpotifyTimestamp(item.path("played_at").asText()),
                    trackId,
                    textOrNull(track.get("name")),
                    textOrNull(track.path("album").get("name")),
                    track.path("duration_ms").asInt(0),
                    artistId,
                    textOrNull(firstArtist.get("name"))));
        }
        result.sort(Comparator.comparing(NormalizedPlay::playedAt));
        return result;
    }

    /**
     * Stores a batch of plays (sorted oldest first) for one user.
     * Safe to run on overlapping batches: plays already stored are not inserted twice.
     */
    @Transactional
    public IngestResult persist(String userId, List<NormalizedPlay> batch) {
        if (batch.isEmpty()) {
            return IngestResult.empty();
        }
        // Page-open, manual and scheduled syncs can overlap. Serialize writes for
        // this user before checking duplicates or advancing their cursor.
        UserInfo user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException("Unknown user " + userId));

        int newArtists = saveNewArtists(batch);
        int newTracks = saveNewTracks(batch);
        int newPlays = saveNewPlays(userId, batch);

        // Listening time for each play = gap until the next play, capped at the track length.
        // The newest play in the batch has no "next" yet, so it stays null until a later sync.
        int updatedElapsed = 0;
        for (int i = 0; i < batch.size() - 1; i++) {
            NormalizedPlay current = batch.get(i);
            NormalizedPlay next = batch.get(i + 1);
            int elapsed = PlayTiming.elapsedMs(current.playedAt(), next.playedAt(), current.durationMs());
            boolean skipped = PlayTiming.isSkip(elapsed, current.durationMs());
            Optional<Play> play = plays.findByUserIdAndPlayedAt(userId, current.playedAt());
            if (play.isPresent()) {
                play.get().recordListening(elapsed, skipped);
                updatedElapsed++;
            }
        }

        TreeSet<Instant> touchedDays = new TreeSet<>();
        for (NormalizedPlay play : batch) {
            touchedDays.add(TimeUtil.utcMidnight(play.playedAt()));
        }

        // The newest play from the previous sync was left without a listening time.
        // Now that we know what came after it, fill it in.
        Instant firstNewTime = batch.get(0).playedAt();
        Optional<Play> previousNewest = plays.findFirstByUserIdAndPlayedAtBeforeOrderByPlayedAtDesc(userId, firstNewTime);
        if (previousNewest.isPresent() && previousNewest.get().getElapsedMs() == null) {
            Play previous = previousNewest.get();
            Integer storedDuration = previous.getTrack().getDurationMs();
            int duration = storedDuration == null ? 0 : storedDuration;
            int elapsed = PlayTiming.elapsedMs(previous.getPlayedAt(), firstNewTime, duration);
            // Without a known track length the skip rule cannot be applied
            Boolean skipped = duration == 0 ? null : PlayTiming.isSkip(elapsed, duration);
            previous.recordListening(elapsed, skipped);
            updatedElapsed++;
            touchedDays.add(TimeUtil.utcMidnight(previous.getPlayedAt()));
        }

        // Next sync asks Spotify only for plays after the newest one we have
        Instant newest = batch.get(batch.size() - 1).playedAt();
        if (user.getLastRecentCursor() == null || newest.isAfter(user.getLastRecentCursor())) {
            user.setLastRecentCursor(newest);
        }

        return new IngestResult(
                new SyncCounts(newPlays, newArtists, newTracks, updatedElapsed),
                List.copyOf(touchedDays));
    }

    private int saveNewArtists(List<NormalizedPlay> batch) {
        Map<String, String> namesById = new LinkedHashMap<>();
        for (NormalizedPlay play : batch) {
            namesById.putIfAbsent(play.artistId(), play.artistName());
        }
        int created = 0;
        for (Map.Entry<String, String> artist : namesById.entrySet()) {
            if (!artists.existsById(artist.getKey())) {
                artists.save(new Artist(artist.getKey(), artist.getValue()));
                created++;
            }
        }
        return created;
    }

    private int saveNewTracks(List<NormalizedPlay> batch) {
        Map<String, NormalizedPlay> firstSeenById = new LinkedHashMap<>();
        for (NormalizedPlay play : batch) {
            firstSeenById.putIfAbsent(play.trackId(), play);
        }
        int created = 0;
        for (NormalizedPlay play : firstSeenById.values()) {
            if (!tracks.existsById(play.trackId())) {
                Artist artist = artists.getReferenceById(play.artistId());
                tracks.save(new Track(play.trackId(), artist, play.trackTitle(), play.albumName(), play.durationMs()));
                created++;
            }
        }
        return created;
    }

    /** A play is identified by (user, played_at), so re-fetched plays are skipped. */
    private int saveNewPlays(String userId, List<NormalizedPlay> batch) {
        int created = 0;
        for (NormalizedPlay play : batch) {
            if (!plays.existsByUserIdAndPlayedAt(userId, play.playedAt())) {
                plays.save(new Play(userId, tracks.getReferenceById(play.trackId()), play.playedAt()));
                created++;
            }
        }
        return created;
    }

    private static String textOrNull(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }
}
