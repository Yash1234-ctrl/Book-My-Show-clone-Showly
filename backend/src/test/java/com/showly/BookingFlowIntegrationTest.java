package com.showly;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.showly.config.DataSeeder;
import com.showly.model.Booking;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.model.User;
import com.showly.model.Movie;
import com.showly.repository.BookingRepository;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.LocalDate;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
class BookingFlowIntegrationTest {

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.secret", () -> Base64.getEncoder().encodeToString(new byte[32]));
        registry.add("spring.data.mongodb.uri", () -> "mongodb://localhost:27017/showly");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private DataSeeder dataSeeder;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ShowRepository showRepository;

    @MockitoBean
    private MovieRepository movieRepository;

    @MockitoBean
    private BookingRepository bookingRepository;

    @MockitoSpyBean
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void setUp() {
        User user = new User("user-1", "Test User", "test@example.com",
                passwordEncoder.encode("password123"), User.Role.USER);
        when(userRepository.findByEmailIgnoreCase("test@example.com"))
                .thenReturn(Optional.of(user));
        when(showRepository.existsById("show-1")).thenReturn(true);
        when(showRepository.findById("show-1")).thenReturn(Optional.of(new Show(
                "show-1", "movie-1", "theatre-1", "Screen 1", Instant.now().plusSeconds(3600),
                Map.of("Gold", new BigDecimal("260.00")))));
        List<Movie> featuredMovies = List.of(
                new Movie("ramayana", "Ramayana: Part 1", "Hindi", "Epic Fantasy", 165,
                        "/poster/ramayana.jpg", "A prince begins a journey.", 2026,
                        LocalDate.of(2026, 11, 5), Movie.Status.NOW_SHOWING),
                new Movie("avengers", "Avengers: Doomsday", "English", "Superhero", 155,
                        "/poster/avengers-doomsday.jpg", "Heroes unite.", 2026,
                        LocalDate.of(2026, 12, 18), Movie.Status.COMING_SOON),
                new Movie("om", "O.M", "Tamil", "Science Fiction Thriller", 138,
                        "/poster/om.jpg", "An observatory receives a signal.", 2026,
                        LocalDate.of(2026, 11, 20), Movie.Status.NOW_SHOWING));
        when(movieRepository.search(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(featuredMovies));
        Booking booking = new Booking("booking-1", "user-1", "show-1", List.of("D5"),
                new BigDecimal("295.40"), new BigDecimal("260"),
                new BigDecimal("30"), new BigDecimal("5.40"),
                Booking.Status.CONFIRMED, Instant.now(), "pay-flow-1");
        when(bookingRepository.findByPaymentId("pay-flow-1")).thenReturn(Optional.empty());
        when(bookingRepository.findByUserIdOrderByCreatedAtDesc("user-1")).thenReturn(List.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking created = invocation.getArgument(0);
            created.setId("booking-1");
            return created;
        });
        doReturn(new ShowSeat("seat-1", "show-1", "D5", "Gold", ShowSeat.Status.HELD,
                        "user-1", Instant.now().plusSeconds(480)))
                .when(mongoTemplate).findOne(any(Query.class), eq(ShowSeat.class));
        doReturn(new ShowSeat("seat-1", "show-1", "D5", "Gold",
                ShowSeat.Status.HELD, "user-1", Instant.now().plusSeconds(480)))
                .when(mongoTemplate).findAndModify(any(Query.class), any(Update.class),
                        any(FindAndModifyOptions.class), eq(ShowSeat.class));
    }

    @Test
    void authenticatedCustomerCanHoldPayAndViewABooking() throws Exception {
        String loginJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"test@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginJson).get("accessToken").asText();

        mockMvc.perform(post("/api/shows/show-1/hold")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"seatLabels":["D5"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seatLabels[0]").value("D5"));

        mockMvc.perform(post("/api/payments/mock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentId":"pay-flow-1","showId":"show-1","seatLabels":["D5"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.totalAmount").value(295.4))
                .andExpect(jsonPath("$.ticketSubtotal").value(260.0))
                .andExpect(jsonPath("$.convenienceFee").value(30.0))
                .andExpect(jsonPath("$.taxAmount").value(5.40));

        mockMvc.perform(get("/api/bookings/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].seats[0]").value("D5"));
    }

    @Test
    void seededFeaturedMoviesAreBrowsableAndAllThreeShowsCanBeBooked() throws Exception {
        String loginJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"test@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginJson).get("accessToken").asText();

        mockMvc.perform(get("/api/movies")
                        .param("page", "0")
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.title == 'Ramayana: Part 1')]").exists())
                .andExpect(jsonPath("$.content[?(@.title == 'Avengers: Doomsday')]").exists())
                .andExpect(jsonPath("$.content[?(@.title == 'O.M')]").exists());

        for (int index = 1; index <= 3; index++) {
            String showId = "show-feature-" + index;
            when(showRepository.existsById(showId)).thenReturn(true);
            when(showRepository.findById(showId)).thenReturn(Optional.of(new Show(
                    showId, "movie-" + index, "theatre-" + index, "Screen 1",
                    Instant.now().plusSeconds(3600), Map.of("Gold", new BigDecimal("260.00")))));
            mockMvc.perform(post("/api/shows/" + showId + "/hold")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"seatLabels":["D5"]}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.seatLabels[0]").value("D5"));
            mockMvc.perform(post("/api/payments/mock")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"paymentId":"featured-pay-%d","showId":"%s","seatLabels":["D5"]}
                                    """.formatted(index, showId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CONFIRMED"))
                    .andExpect(jsonPath("$.ticketSubtotal").value(260.0))
                    .andExpect(jsonPath("$.convenienceFee").value(30.0))
                    .andExpect(jsonPath("$.taxAmount").value(5.40));
        }
    }
}
