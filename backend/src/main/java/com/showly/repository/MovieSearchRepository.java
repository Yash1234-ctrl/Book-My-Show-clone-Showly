package com.showly.repository;

import com.showly.model.Movie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MovieSearchRepository {
    Page<Movie> search(String title, String language, Pageable pageable);
}
