package io.github.harshveerthind.spotifystats.client;

/** Spotify returned an error we could not recover from with a retry. */
public class SpotifyApiException extends RuntimeException {

    private final int status;

    public SpotifyApiException(int status, String body) {
        super("Spotify GET failed " + status + ": " + body);
        this.status = status;
    }

    public SpotifyApiException(String message, Throwable cause) {
        super(message, cause);
        this.status = 0;
    }

    /** HTTP status from Spotify, or 0 when the request never got a response. */
    public int getStatus() {
        return status;
    }
}
