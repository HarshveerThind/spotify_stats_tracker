package io.github.harshveerthind.spotifystats;

import io.github.harshveerthind.spotifystats.client.SpotifyApiClient;
import io.github.harshveerthind.spotifystats.client.SpotifyAuthClient;
import io.github.harshveerthind.spotifystats.repository.ArtistRepository;
import io.github.harshveerthind.spotifystats.repository.DailyTotalRepository;
import io.github.harshveerthind.spotifystats.repository.PlayRepository;
import io.github.harshveerthind.spotifystats.repository.TrackRepository;
import io.github.harshveerthind.spotifystats.repository.UserInfoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Shared setup for tests that need the full Spring context and the H2 database.
 * The two Spotify clients are mocked so no test ever calls the real Spotify API.
 * All subclasses share one cached context, and every test starts with empty tables.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    @MockitoBean
    protected SpotifyApiClient spotifyApiClient;

    @MockitoBean
    protected SpotifyAuthClient spotifyAuthClient;

    @Autowired
    protected UserInfoRepository userRepository;

    @Autowired
    protected ArtistRepository artistRepository;

    @Autowired
    protected TrackRepository trackRepository;

    @Autowired
    protected PlayRepository playRepository;

    @Autowired
    protected DailyTotalRepository dailyTotalRepository;

    @BeforeEach
    protected void cleanDatabase() {
        // Children before parents because of the foreign keys
        dailyTotalRepository.deleteAllInBatch();
        playRepository.deleteAllInBatch();
        trackRepository.deleteAllInBatch();
        artistRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
    }
}
