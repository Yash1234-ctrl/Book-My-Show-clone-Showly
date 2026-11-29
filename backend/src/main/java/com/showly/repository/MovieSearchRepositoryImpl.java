package com.showly.repository;

import com.showly.model.Movie;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

@RequiredArgsConstructor
public class MovieSearchRepositoryImpl implements MovieSearchRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<Movie> search(String title, String language, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        if (title != null && !title.isBlank()) {
            filters.add(Criteria.where("title")
                    .regex(Pattern.quote(title.trim()), "i"));
        }
        if (language != null && !language.isBlank()) {
            filters.add(Criteria.where("language").regex(
                    "^" + Pattern.quote(language.trim()) + "$", "i"));
        }
        Query query = new Query();
        if (!filters.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(filters));
        }
        long count = mongoTemplate.count(query, Movie.class);
        query.with(pageable);
        return new PageImpl<>(mongoTemplate.find(query, Movie.class), pageable, count);
    }
}
