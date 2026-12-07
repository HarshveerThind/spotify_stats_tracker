package io.github.harshveerthind.spotifystats.repository.projection;

/** Total listening time for one artist inside a time window. */
public record ArtistMinutesRow(String artistId, String name, Long totalMs) {
}
