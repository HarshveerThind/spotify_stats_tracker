package io.github.harshveerthind.spotifystats.config;

import io.github.harshveerthind.spotifystats.security.OAuth2LoginFailureHandler;
import io.github.harshveerthind.spotifystats.security.OAuth2LoginSuccessHandler;
import io.github.harshveerthind.spotifystats.security.UnauthorizedEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Login flow:
 * <ol>
 *   <li>GET /login redirects to /oauth2/authorization/spotify (handled by Spring Security)</li>
 *   <li>Spring Security sends the browser to Spotify with a random state value saved in the session</li>
 *   <li>Spotify redirects back to /callback, Spring checks the state, swaps the code for tokens and loads /v1/me</li>
 *   <li>OAuth2LoginSuccessHandler saves the user and refresh token, then redirects to the frontend</li>
 * </ol>
 * After that the session cookie authenticates every /api call.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Keeps Spring's copy of the OAuth2 tokens in the HTTP session instead of server memory. */
    @Bean
    public OAuth2AuthorizedClientRepository authorizedClientRepository() {
        return new HttpSessionOAuth2AuthorizedClientRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   OAuth2LoginSuccessHandler successHandler,
                                                   OAuth2LoginFailureHandler failureHandler,
                                                   OAuth2AuthorizedClientRepository authorizedClientRepository,
                                                   CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                // The SPA obtains the masked token from /api/csrf and sends it on mutations.
                .csrf(csrf -> csrf.csrfTokenRepository(new CookieCsrfTokenRepository()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/index.html", "/assets/**", "/fonts/**", "/favicon.svg", "/api/health", "/api/csrf",
                                "/login", "/callback", "/oauth2/**", "/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(oauth -> oauth
                        .loginPage("/login")
                        .authorizedClientRepository(authorizedClientRepository)
                        .redirectionEndpoint(redirect -> redirect.baseUri("/callback"))
                        .successHandler(successHandler)
                        .failureHandler(failureHandler))
                .logout(logout -> logout.logoutUrl("/logout")
                        .invalidateHttpSession(true).clearAuthentication(true)
                        .deleteCookies("JSESSIONID", "XSRF-TOKEN")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
                // Return 401 JSON instead of redirecting API calls to a login page
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new UnauthorizedEntryPoint()));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties appProperties) {
        CorsConfiguration cors = new CorsConfiguration();
        if (appProperties.frontendUrl().startsWith("http://") || appProperties.frontendUrl().startsWith("https://")) {
            cors.setAllowedOrigins(List.of(appProperties.frontendUrl()));
        }
        cors.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        cors.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
