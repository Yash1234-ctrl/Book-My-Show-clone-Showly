package com.showly.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.showly.model.Theatre;
import java.util.Optional;

public interface TheatreRepository extends MongoRepository<Theatre, String> {
    Optional<Theatre> findFirstByNameIgnoreCaseAndCityIgnoreCase(String name, String city);
}
