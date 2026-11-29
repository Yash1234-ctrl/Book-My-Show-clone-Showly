package com.showly.service;

import com.showly.dto.BookingResponse;
import com.showly.dto.HoldResponse;
import com.showly.dto.PaymentRequest;
import com.showly.dto.ReleaseResponse;
import com.showly.exception.HoldExpiredException;
import com.showly.exception.IdempotencyConflictException;
import com.showly.exception.ResourceNotFoundException;
import com.showly.exception.SeatUnavailableException;
import com.showly.model.Booking;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.repository.BookingRepository;
import com.showly.repository.ShowRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeatService {

    private static final Duration HOLD_DURATION = Duration.ofMinutes(8);
    private static final BigDecimal CONVENIENCE_FEE_PER_SEAT = new BigDecimal("30.00");
    private static final BigDecimal FEE_TAX_RATE = new BigDecimal("0.18");

    private final MongoTemplate mongoTemplate;
    private final ShowRepository showRepository;
    private final BookingRepository bookingRepository;
    private final HoldRateLimiter holdRateLimiter;

    public HoldResponse hold(String showId, String userId, List<String> seatLabels) {
        validateSeatLabels(seatLabels);
        if (!showRepository.existsById(showId)) {
            throw new ResourceNotFoundException("Show", showId);
        }
        holdRateLimiter.checkLimit(userId);
        Instant heldUntil = Instant.now().plus(HOLD_DURATION);
        List<String> claimedSeats = new ArrayList<>();
        for (String seatLabel : seatLabels) {
            Instant now = Instant.now();
            Query claimableSeat = Query.query(new Criteria().andOperator(
                    Criteria.where("showId").is(showId),
                    Criteria.where("seatLabel").is(seatLabel),
                    new Criteria().orOperator(
                            Criteria.where("status").is(ShowSeat.Status.AVAILABLE),
                            new Criteria().andOperator(
                                    Criteria.where("status").is(ShowSeat.Status.HELD),
                                    Criteria.where("heldUntil").lt(now)))));
            Update claim = new Update()
                    .set("status", ShowSeat.Status.HELD)
                    .set("heldBy", userId)
                    .set("heldUntil", heldUntil);
            ShowSeat claimed = mongoTemplate.findAndModify(claimableSeat, claim,
                    FindAndModifyOptions.options().returnNew(true), ShowSeat.class);
            if (claimed == null) {
                rollbackHold(showId, userId, claimedSeats, heldUntil);
                throw new SeatUnavailableException(seatLabel);
            }
            claimedSeats.add(seatLabel);
        }
        log.info("Held {} seats for show {} and user {}", claimedSeats.size(), showId, userId);
        return new HoldResponse(showId, List.copyOf(claimedSeats), heldUntil);
    }

    public ReleaseResponse release(String showId, String userId, List<String> seatLabels) {
        validateSeatLabels(seatLabels);
        Query ownedHolds = Query.query(new Criteria().andOperator(
                Criteria.where("showId").is(showId),
                Criteria.where("seatLabel").in(seatLabels),
                Criteria.where("status").is(ShowSeat.Status.HELD),
                Criteria.where("heldBy").is(userId)));
        Update release = new Update()
                .set("status", ShowSeat.Status.AVAILABLE)
                .unset("heldBy")
                .unset("heldUntil");
        int released = (int) mongoTemplate.updateMulti(ownedHolds, release, ShowSeat.class)
                .getModifiedCount();
        return new ReleaseResponse(released);
    }

    public BookingResponse confirm(String userId, PaymentRequest request) {
        validateSeatLabels(request.seatLabels());
        var existingPayment = bookingRepository.findByPaymentId(request.paymentId());
        if (existingPayment.isPresent()) {
            return existingPaymentResponse(existingPayment.get(), userId);
        }
        Show show = showRepository.findById(request.showId())
                .orElseThrow(() -> new ResourceNotFoundException("Show", request.showId()));

        Instant now = Instant.now();
        Map<String, ShowSeat> originalSeats = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (String label : request.seatLabels()) {
            Query seatQuery = Query.query(Criteria.where("showId").is(request.showId())
                    .and("seatLabel").is(label));
            ShowSeat seat = mongoTemplate.findOne(seatQuery, ShowSeat.class);
            if (seat == null || seat.getStatus() != ShowSeat.Status.HELD
                    || !userId.equals(seat.getHeldBy()) || seat.getHeldUntil() == null
                    || !seat.getHeldUntil().isAfter(now)) {
                throw new HoldExpiredException(label);
            }
            BigDecimal price = show.getPriceByTier().get(seat.getTier());
            if (price == null || price.signum() < 0) {
                throw new IllegalStateException("No valid price configured for tier " + seat.getTier());
            }
            originalSeats.put(label, seat);
            total = total.add(price);
        }

        List<String> bookedSeats = new ArrayList<>();
        try {
            for (String label : request.seatLabels()) {
                Query heldSeat = Query.query(new Criteria().andOperator(
                        Criteria.where("showId").is(request.showId()),
                        Criteria.where("seatLabel").is(label),
                        Criteria.where("status").is(ShowSeat.Status.HELD),
                        Criteria.where("heldBy").is(userId),
                        Criteria.where("heldUntil").gt(now)));
                Update book = new Update().set("status", ShowSeat.Status.BOOKED)
                        .unset("heldBy").unset("heldUntil");
                ShowSeat updated = mongoTemplate.findAndModify(heldSeat, book,
                        FindAndModifyOptions.options().returnNew(true), ShowSeat.class);
                if (updated == null) {
                    throw new HoldExpiredException(label);
                }
                bookedSeats.add(label);
            }

            BigDecimal convenienceFee = CONVENIENCE_FEE_PER_SEAT
                    .multiply(BigDecimal.valueOf(request.seatLabels().size()));
            BigDecimal taxAmount = convenienceFee.multiply(FEE_TAX_RATE)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal grandTotal = total.add(convenienceFee).add(taxAmount);
            Booking booking = new Booking(null, userId, request.showId(),
                    List.copyOf(request.seatLabels()), grandTotal, total, convenienceFee, taxAmount,
                    Booking.Status.CONFIRMED, Instant.now(), request.paymentId());
            return BookingResponse.from(bookingRepository.save(booking));
        } catch (DuplicateKeyException exception) {
            rollbackBooking(request.showId(), userId, originalSeats, bookedSeats);
            return bookingRepository.findByPaymentId(request.paymentId())
                    .map(existing -> existingPaymentResponse(existing, userId))
                    .orElseThrow(() -> exception);
        } catch (RuntimeException exception) {
            rollbackBooking(request.showId(), userId, originalSeats, bookedSeats);
            throw exception;
        }
    }

    private BookingResponse existingPaymentResponse(Booking booking, String userId) {
        if (!booking.getUserId().equals(userId)) {
            throw new IdempotencyConflictException();
        }
        return BookingResponse.from(booking);
    }

    private void rollbackHold(String showId, String userId, List<String> seats, Instant heldUntil) {
        if (seats.isEmpty()) {
            return;
        }
        Query rollback = Query.query(new Criteria().andOperator(
                Criteria.where("showId").is(showId),
                Criteria.where("seatLabel").in(seats),
                Criteria.where("status").is(ShowSeat.Status.HELD),
                Criteria.where("heldBy").is(userId),
                Criteria.where("heldUntil").is(heldUntil)));
        mongoTemplate.updateMulti(rollback, availableUpdate(), ShowSeat.class);
    }

    private void rollbackBooking(String showId, String userId, Map<String, ShowSeat> originalSeats,
                                 List<String> bookedSeats) {
        for (String label : bookedSeats) {
            ShowSeat original = originalSeats.get(label);
            Query rollback = Query.query(new Criteria().andOperator(
                    Criteria.where("showId").is(showId),
                    Criteria.where("seatLabel").is(label),
                    Criteria.where("status").is(ShowSeat.Status.BOOKED)));
            Update restore = new Update().set("status", ShowSeat.Status.HELD)
                    .set("heldBy", userId).set("heldUntil", original.getHeldUntil());
            mongoTemplate.updateFirst(rollback, restore, ShowSeat.class);
        }
    }

    private Update availableUpdate() {
        return new Update().set("status", ShowSeat.Status.AVAILABLE)
                .unset("heldBy").unset("heldUntil");
    }

    private void validateSeatLabels(List<String> labels) {
        if (labels == null || labels.isEmpty() || labels.size() > 12
                || new HashSet<>(labels).size() != labels.size()) {
            throw new IllegalArgumentException("Select between one and twelve unique seats");
        }
    }
}
