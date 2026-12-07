package io.github.harshveerthind.spotifystats.repository;

import io.github.harshveerthind.spotifystats.entity.Artist;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArtistRepository extends JpaRepository<Artist, String> {
}
