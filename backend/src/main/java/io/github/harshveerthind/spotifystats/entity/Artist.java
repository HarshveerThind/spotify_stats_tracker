package io.github.harshveerthind.spotifystats.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "artists")
public class Artist {

    @Id
    @Column(name = "artist_id")
    private String artistId;

    @Column(name = "name", nullable = false)
    private String name;

    /** Not filled yet, kept for later (for example a JSON list of genres). */
    @Column(name = "genres")
    private String genres;

    protected Artist() {
        // for JPA
    }

    public Artist(String artistId, String name) {
        this.artistId = artistId;
        this.name = name;
    }

    public String getArtistId() {
        return artistId;
    }

    public String getName() {
        return name;
    }

    public String getGenres() {
        return genres;
    }
}
