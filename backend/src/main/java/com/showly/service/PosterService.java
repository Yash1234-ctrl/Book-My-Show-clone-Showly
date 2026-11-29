package com.showly.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.showly.model.Movie;
import java.net.URI;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Service
public class PosterService {

    private static final String OMDB_URL = "https://www.omdbapi.com/";

    private final RestTemplate restTemplate;
    private final String apiKey;

    public PosterService(RestTemplate restTemplate,
                         @Value("${omdb.api-key:}") String apiKey) {
        this.restTemplate = restTemplate;
        this.apiKey = apiKey;
    }

    public Optional<String> fetchPosterUrl(Movie movie) {
        if (movie.getPosterUrl() != null && !movie.getPosterUrl().isBlank()) {
            return isValidPosterUrl(movie.getPosterUrl())
                    ? Optional.of(movie.getPosterUrl().trim()) : Optional.empty();
        }
        if (apiKey == null || apiKey.isBlank()) {
            log.info("OMDb poster lookup skipped because OMDB_API_KEY is not configured");
            return Optional.empty();
        }
        LookupResult lookup = requestPoster(movie, movie.getReleaseYear());
        if (lookup.poster().isPresent() || !lookup.retryWithoutYear()
                || movie.getReleaseYear() == null) {
            return lookup.poster();
        }
        return requestPoster(movie, null).poster();
    }

    public static boolean isValidPosterUrl(String value) {
        if (value == null || value.isBlank() || "N/A".equalsIgnoreCase(value.trim())) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            return ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private LookupResult requestPoster(Movie movie, Integer year) {
        try {
            URI uri = UriComponentsBuilder.fromUriString(OMDB_URL)
                    .queryParam("t", movie.getTitle())
                    .queryParamIfPresent("y", Optional.ofNullable(year))
                    .queryParam("apikey", apiKey)
                    .build()
                    .encode()
                    .toUri();
            OmdbResponse response = restTemplate.getForObject(uri, OmdbResponse.class);
            if (response != null && "True".equalsIgnoreCase(response.response())
                    && isValidPosterUrl(response.poster())) {
                return new LookupResult(Optional.of(response.poster().trim()), false);
            }
            log.info("OMDb did not provide a poster for movie '{}'", movie.getTitle());
            return new LookupResult(Optional.empty(), true);
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn("OMDb poster lookup failed for movie '{}': {}", movie.getTitle(),
                    exception.getMessage());
            return new LookupResult(Optional.empty(), false);
        }
    }

    private record LookupResult(Optional<String> poster, boolean retryWithoutYear) {
    }

    private record OmdbResponse(
            @JsonProperty("Response") String response,
            @JsonProperty("Poster") String poster) {
    }
}
