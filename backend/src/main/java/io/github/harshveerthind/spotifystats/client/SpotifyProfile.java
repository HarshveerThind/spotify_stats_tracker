package io.github.harshveerthind.spotifystats.client;

import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Map;

/** The fields we keep from Spotify's /v1/me response. */
public record SpotifyProfile(String id, String displayName, String email, String country, String profileImage) {

    /** Spring Security already fetched /v1/me during login, so we read the profile from the principal. */
    public static SpotifyProfile from(OAuth2User user) {
        return new SpotifyProfile(
                user.getName(),
                user.getAttribute("display_name"),
                user.getAttribute("email"),
                user.getAttribute("country"),
                firstImageUrl(user.getAttribute("images")));
    }

    private static String firstImageUrl(Object images) {
        if (images instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> first) {
            Object url = first.get("url");
            return url == null ? null : url.toString();
        }
        return null;
    }
}
