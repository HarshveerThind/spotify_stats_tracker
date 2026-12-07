package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.client.SpotifyProfile;
import io.github.harshveerthind.spotifystats.entity.UserInfo;
import io.github.harshveerthind.spotifystats.repository.UserInfoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class UserService {

    private final UserInfoRepository users;

    public UserService(UserInfoRepository users) {
        this.users = users;
    }

    /** Creates or updates the user after login. A new refresh token always replaces the old one. */
    @Transactional
    public UserInfo upsertFromLogin(SpotifyProfile profile, String refreshToken) {
        UserInfo user = users.findById(profile.id()).orElse(null);
        if (user == null) {
            if (refreshToken == null) {
                throw new IllegalStateException("Spotify did not return a refresh token for a new user");
            }
            user = new UserInfo(profile.id(), refreshToken);
        } else if (refreshToken != null) {
            user.setRefreshToken(refreshToken);
        }
        user.setDisplayName(profile.displayName());
        user.setEmail(profile.email());
        user.setCountry(profile.country());
        user.setProfileImage(profile.profileImage());
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public Optional<String> findRefreshToken(String userId) {
        return users.findById(userId)
                .map(UserInfo::getRefreshToken)
                .filter(token -> !token.isBlank());
    }

    /** Spotify can rotate refresh tokens; the newest one must be kept or future refreshes fail. */
    @Transactional
    public void updateRefreshToken(String userId, String refreshToken) {
        users.findById(userId).ifPresent(user -> user.setRefreshToken(refreshToken));
    }

    @Transactional(readOnly = true)
    public List<UserInfo> findAll() {
        return users.findAll();
    }
}
