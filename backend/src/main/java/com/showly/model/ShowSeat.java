package com.showly.model;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("show_seats")
@CompoundIndex(name = "show_seat_unique", def = "{'showId': 1, 'seatLabel': 1}", unique = true)
public class ShowSeat {

    @Id
    private String id;

    private String showId;

    private String seatLabel;

    private String tier;

    private Status status;

    private String heldBy;

    private Instant heldUntil;

    public enum Status {
        AVAILABLE,
        HELD,
        BOOKED
    }
}
