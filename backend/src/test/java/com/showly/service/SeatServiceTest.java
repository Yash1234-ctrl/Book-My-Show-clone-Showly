package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.showly.dto.PaymentRequest;
import com.showly.exception.HoldExpiredException;
import com.showly.exception.SeatUnavailableException;
import com.showly.model.Booking;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.repository.BookingRepository;
import com.showly.repository.ShowRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

class SeatServiceTest {

    private MongoTemplate mongoTemplate;
    private ShowRepository showRepository;
    private BookingRepository bookingRepository;
    private SeatService service;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        showRepository = mock(ShowRepository.class);
        bookingRepository = mock(BookingRepository.class);
        service = new SeatService(mongoTemplate, showRepository, bookingRepository, new HoldRateLimiter());
    }

    @Test
    void oneOfOneHundredConcurrentRequestsCanHoldTheSameSeat() throws Exception {
        when(showRepository.existsById("show-1")).thenReturn(true);
        AtomicBoolean seatAvailable = new AtomicBoolean(true);
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(ShowSeat.class)))
                .thenAnswer(invocation -> {
                    if (seatAvailable.compareAndSet(true, false)) {
                        return new ShowSeat("seat-1", "show-1", "D5", "Gold",
                                ShowSeat.Status.HELD, "user-1", Instant.now().plusSeconds(480));
                    }
                    return null;
                });

        ExecutorService executor = Executors.newFixedThreadPool(100);
        CountDownLatch ready = new CountDownLatch(100);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> outcomes = java.util.stream.IntStream.range(0, 100)
                .mapToObj(index -> executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        service.hold("show-1", "user-" + index, List.of("D5"));
                        return true;
                    } catch (SeatUnavailableException exception) {
                        return false;
                    }
                })).toList();
        ready.await();
        start.countDown();
        int successes = 0;
        for (Future<Boolean> outcome : outcomes) {
            if (outcome.get()) {
                successes++;
            }
        }
        executor.shutdownNow();

        assertThat(successes).isEqualTo(1);
    }

    @Test
    void rollsBackPreviouslyClaimedSeatsWhenAnySeatIsUnavailable() {
        when(showRepository.existsById("show-1")).thenReturn(true);
        AtomicInteger claims = new AtomicInteger();
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(ShowSeat.class)))
                .thenAnswer(invocation -> claims.getAndIncrement() == 0
                        ? new ShowSeat("seat-1", "show-1", "D5", "Gold",
                                ShowSeat.Status.HELD, "user-1", Instant.now().plusSeconds(480))
                        : null);

        assertThatThrownBy(() -> service.hold("show-1", "user-1", List.of("D5", "D6")))
                .isInstanceOf(SeatUnavailableException.class)
                .hasMessageContaining("D6");

        verify(mongoTemplate).updateMulti(any(Query.class), any(Update.class), eq(ShowSeat.class));
    }

    @Test
    void cannotConfirmAnExpiredHold() {
        when(bookingRepository.findByPaymentId("payment-1")).thenReturn(Optional.empty());
        when(showRepository.findById("show-1")).thenReturn(Optional.of(
                new Show("show-1", "movie-1", "theatre-1", "Screen 1", Instant.now(),
                        Map.of("Gold", new BigDecimal("260")))));
        when(mongoTemplate.findOne(any(Query.class), eq(ShowSeat.class)))
                .thenReturn(new ShowSeat("seat-1", "show-1", "D5", "Gold",
                        ShowSeat.Status.HELD, "user-1", Instant.now().minusSeconds(1)));

        assertThatThrownBy(() -> service.confirm("user-1",
                new PaymentRequest("payment-1", "show-1", List.of("D5"))))
                .isInstanceOf(HoldExpiredException.class);
        verify(mongoTemplate, never()).findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(ShowSeat.class));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void confirmsHeldSeatsAndUsesPaymentIdForIdempotentRetries() {
        Show show = new Show("show-1", "movie-1", "theatre-1", "Screen 1", Instant.now(),
                Map.of("Silver", new BigDecimal("180"), "Gold", new BigDecimal("260")));
        ShowSeat heldSeat = new ShowSeat("seat-1", "show-1", "D5", "Gold",
                ShowSeat.Status.HELD, "user-1", Instant.now().plusSeconds(480));
        when(bookingRepository.findByPaymentId("payment-1")).thenReturn(Optional.empty(), Optional.of(
                new Booking("booking-1", "user-1", "show-1", List.of("D5"),
                        new BigDecimal("295.40"), new BigDecimal("260"),
                        new BigDecimal("30"), new BigDecimal("5.40"),
                        Booking.Status.CONFIRMED, Instant.now(), "payment-1")));
        when(showRepository.findById("show-1")).thenReturn(Optional.of(show));
        when(mongoTemplate.findOne(any(Query.class), eq(ShowSeat.class))).thenReturn(heldSeat);
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(ShowSeat.class)))
                .thenReturn(new ShowSeat("seat-1", "show-1", "D5", "Gold",
                        ShowSeat.Status.BOOKED, null, null));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking booking = invocation.getArgument(0);
            booking.setId("booking-1");
            return booking;
        });

        var firstResponse = service.confirm("user-1",
                new PaymentRequest("payment-1", "show-1", List.of("D5")));
        var retryResponse = service.confirm("user-1",
                new PaymentRequest("payment-1", "show-1", List.of("D5")));

        assertThat(firstResponse.totalAmount()).isEqualByComparingTo("295.40");
        assertThat(firstResponse.ticketSubtotal()).isEqualByComparingTo("260");
        assertThat(firstResponse.convenienceFee()).isEqualByComparingTo("30");
        assertThat(firstResponse.taxAmount()).isEqualByComparingTo("5.40");
        assertThat(retryResponse.id()).isEqualTo(firstResponse.id());
        verify(bookingRepository).save(any(Booking.class));
    }
}
