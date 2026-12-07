package io.github.harshveerthind.spotifystats.repository;

import io.github.harshveerthind.spotifystats.entity.Track;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackRepository extends JpaRepository<Track, String> {
}
