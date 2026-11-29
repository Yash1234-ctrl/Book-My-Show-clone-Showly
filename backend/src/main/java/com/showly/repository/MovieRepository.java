package com.showly.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.showly.model.Movie;
import java.util.List;
import java.util.Optional;

public interface MovieRepository extends MongoRepository<Movie, String>, MovieSearchRepository {
    Optional<Movie> findFirstByTitleIgnoreCaseAndLanguageIgnoreCase(String title, String language);
    List<Movie> findAllByTitleIgnoreCaseAndLanguageIgnoreCase(String title, String language);
}
