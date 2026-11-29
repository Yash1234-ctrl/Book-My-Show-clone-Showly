package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.showly.model.Movie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class PosterServiceTest {

    private static final String API_URL = "https://www.omdbapi.com/";

    @Test
    void fetchesPosterByTitleAndYear() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(API_URL + "?t=Neon%20City&y=2025&apikey=test-key"))
                .andRespond(withSuccess("""
                        {"Response":"True","Poster":"https://img.example/poster.jpg"}
                        """, MediaType.APPLICATION_JSON));
        PosterService service = new PosterService(restTemplate, "test-key");

        assertThat(service.fetchPosterUrl(movie())).contains("https://img.example/poster.jpg");
        server.verify();
    }

    @Test
    void retriesOnceWithoutYearWhenNoPosterWasFound() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(API_URL + "?t=Neon%20City&y=2025&apikey=test-key"))
                .andRespond(withSuccess("""
                        {"Response":"False","Error":"Movie not found!"}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(API_URL + "?t=Neon%20City&apikey=test-key"))
                .andRespond(withSuccess("""
                        {"Response":"True","Poster":"https://img.example/poster.jpg"}
                        """, MediaType.APPLICATION_JSON));
        PosterService service = new PosterService(restTemplate, "test-key");

        assertThat(service.fetchPosterUrl(movie())).contains("https://img.example/poster.jpg");
        server.verify();
    }

    @Test
    void ignoresMissingKeyAndInvalidOmdbPoster() {
        RestTemplate missingKeyClient = new RestTemplate();
        MockRestServiceServer missingKeyServer = MockRestServiceServer.bindTo(missingKeyClient).build();
        PosterService missingKeyService = new PosterService(missingKeyClient, "");
        assertThat(missingKeyService.fetchPosterUrl(movie())).isEmpty();
        missingKeyServer.verify();

        RestTemplate invalidPosterClient = new RestTemplate();
        MockRestServiceServer invalidPosterServer = MockRestServiceServer.bindTo(invalidPosterClient).build();
        invalidPosterServer.expect(requestTo(API_URL + "?t=Neon%20City&y=2025&apikey=test-key"))
                .andRespond(withSuccess("""
                        {"Response":"True","Poster":"N/A"}
                        """, MediaType.APPLICATION_JSON));
        invalidPosterServer.expect(requestTo(API_URL + "?t=Neon%20City&apikey=test-key"))
                .andRespond(withSuccess("""
                        {"Response":"False","Error":"Movie not found!"}
                        """, MediaType.APPLICATION_JSON));
        assertThat(new PosterService(invalidPosterClient, "test-key")
                .fetchPosterUrl(movie())).isEmpty();
        invalidPosterServer.verify();
    }

    @Test
    void doesNotCallOmdbWhenMovieAlreadyHasAPoster() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        Movie movie = movie();
        movie.setPosterUrl("/poster/manual.jpg");

        assertThat(new PosterService(restTemplate, "test-key").fetchPosterUrl(movie))
                .isEmpty();
        server.verify();
    }

    @Test
    void omdbErrorsDoNotEscapeTheService() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(API_URL + "?t=Neon%20City&y=2025&apikey=test-key"))
                .andRespond(withServerError());

        assertThat(new PosterService(restTemplate, "test-key").fetchPosterUrl(movie())).isEmpty();
        server.verify();
    }

    private Movie movie() {
        return new Movie("movie-1", "Neon City", "English", "Science Fiction",
                142, "", "A detective story", 2025);
    }
}
