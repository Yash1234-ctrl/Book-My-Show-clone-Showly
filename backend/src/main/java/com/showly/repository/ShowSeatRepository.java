package com.showly.repository;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.showly.model.ShowSeat;

public interface ShowSeatRepository extends MongoRepository<ShowSeat, String> {
    List<ShowSeat> findByShowIdOrderBySeatLabelAsc(String showId);
    List<ShowSeat> findByShowIdIn(List<String> showIds);
    long countByShowId(String showId);
    long countByShowIdAndStatus(String showId, ShowSeat.Status status);
}
