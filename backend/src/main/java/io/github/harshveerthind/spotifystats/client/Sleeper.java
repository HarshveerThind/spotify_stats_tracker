package io.github.harshveerthind.spotifystats.client;

import java.time.Duration;

/** Wraps Thread.sleep so retry tests do not have to actually wait. */
@FunctionalInterface
public interface Sleeper {

    void sleep(Duration duration) throws InterruptedException;
}
