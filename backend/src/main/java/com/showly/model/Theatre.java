package com.showly.model;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("theatres")
public class Theatre {

    @Id
    private String id;

    private String name;

    private String city;

    private List<Screen> screens;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Screen {
        private String name;
        private SeatLayout seatLayout;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeatLayout {
        private int rows;
        private int seatsPerRow;
        private List<RowTier> tiers;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RowTier {
        private String rowStart;
        private String rowEnd;
        private String tier;
    }
}
