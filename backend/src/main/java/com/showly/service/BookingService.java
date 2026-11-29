package com.showly.service;

import com.showly.dto.BookingResponse;
import com.showly.exception.BookingOwnershipException;
import com.showly.exception.ResourceNotFoundException;
import com.showly.model.Booking;
import com.showly.model.ShowSeat;
import com.showly.repository.BookingRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final MongoTemplate mongoTemplate;

    public List<BookingResponse> getBookings(String userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(BookingResponse::from)
                .toList();
    }

    public BookingResponse cancel(String bookingId, String userId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
        if (!booking.getUserId().equals(userId)) {
            throw new BookingOwnershipException();
        }
        if (booking.getStatus() == Booking.Status.CANCELLED) {
            return BookingResponse.from(booking);
        }
        Query confirmedBooking = Query.query(new Criteria().andOperator(
                Criteria.where("_id").is(bookingId),
                Criteria.where("userId").is(userId),
                Criteria.where("status").is(Booking.Status.CONFIRMED)));
        Update cancelBooking = new Update().set("status", Booking.Status.CANCELLED);
        Booking cancelled = mongoTemplate.findAndModify(confirmedBooking, cancelBooking,
                org.springframework.data.mongodb.core.FindAndModifyOptions.options().returnNew(true),
                Booking.class);
        if (cancelled == null) {
            Booking current = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
            if (current.getStatus() == Booking.Status.CANCELLED) {
                return BookingResponse.from(current);
            }
            throw new IllegalStateException("Booking could not be cancelled");
        }
        Query seats = Query.query(new Criteria().andOperator(
                Criteria.where("showId").is(cancelled.getShowId()),
                Criteria.where("seatLabel").in(cancelled.getSeats()),
                Criteria.where("status").is(ShowSeat.Status.BOOKED)));
        mongoTemplate.updateMulti(seats, new Update().set("status", ShowSeat.Status.AVAILABLE)
                .unset("heldBy").unset("heldUntil"), ShowSeat.class);
        return BookingResponse.from(cancelled);
    }
}
