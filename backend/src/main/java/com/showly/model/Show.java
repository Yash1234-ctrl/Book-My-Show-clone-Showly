package com.showly.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("shows")
public class Show {

    @Id
    private String id;

    private String movieId;

    private String theatreId;

    private String screenName;

    private Instant startTime;

    private Map<String, BigDecimal> priceByTier;
}
