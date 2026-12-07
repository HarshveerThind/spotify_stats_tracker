package io.github.harshveerthind.spotifystats.repository.projection;

/** Total listening time for one track inside a time window. */
public record TrackMinutesRow(String trackId, String title, Long totalMs) {
}
