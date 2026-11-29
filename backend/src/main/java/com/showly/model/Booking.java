package com.showly.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("bookings")
public class Booking {

    @Id
    private String id;

    private String userId;

    private String showId;

    private List<String> seats;

    private BigDecimal totalAmount;

    private BigDecimal ticketSubtotal;

    private BigDecimal convenienceFee;

    private BigDecimal taxAmount;

    private Status status;

    private Instant createdAt;

    @Indexed(unique = true, sparse = true)
    private String paymentId;

    public enum Status {
        CONFIRMED,
        CANCELLED
    }

    public Booking(String id, String userId, String showId, List<String> seats,
                   BigDecimal totalAmount, Status status, Instant createdAt, String paymentId) {
        this(id, userId, showId, seats, totalAmount, totalAmount, BigDecimal.ZERO,
                BigDecimal.ZERO, status, createdAt, paymentId);
    }
}
