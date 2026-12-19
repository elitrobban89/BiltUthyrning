package com.biltuthyrning.api;

import com.biltuthyrning.config.SecurityConfig;
import com.biltuthyrning.service.BookingService;
import com.biltuthyrning.service.CarService;
import com.biltuthyrning.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API:t genom den riktiga filterkedjan. Till 2026-12-19 var hela /api/** öppet: vem som helst
 * kunde läsa kundnamn, boka och avboka utan att logga in.
 *
 * @author Robert Andersson Kopler
 */
@WebMvcTest(controllers = {BookingController.class, CarController.class})
@Import(SecurityConfig.class)
class ApiSecurityTest {

    private static final String BOKNING = """
            {"carId":1,"customerName":"Anna","startDate":"2026-12-20","endDate":"2026-12-24"}""";

    @Autowired private MockMvc mvc;

    @MockitoBean private BookingService bookingService;
    @MockitoBean private CarService carService;
    @MockitoBean private UserService userService;

    @Test
    void bokningarnaKraverInloggning() throws Exception {
        mvc.perform(get("/api/bookings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/bookings/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(BOKNING))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/bookings/1")).andExpect(status().isUnauthorized());

        verifyNoInteractions(bookingService);
    }

    @Test
    void inloggadKommerAtBokningarna() throws Exception {
        when(bookingService.getAllBookings()).thenReturn(List.of());

        mvc.perform(get("/api/bookings").with(user("admin"))).andExpect(status().isOk());
        mvc.perform(post("/api/bookings").with(user("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BOKNING)).andExpect(status().isOk());
        mvc.perform(delete("/api/bookings/1").with(user("admin"))).andExpect(status().isOk());

        verify(bookingService).cancelBooking(1L);
    }

    @Test
    void bilarOchLedigaDatumArFortfarandeOppna() throws Exception {
        when(bookingService.availabilityForAll(any(), any())).thenReturn(Map.of(1L, true));

        mvc.perform(get("/api/cars")).andExpect(status().isOk());
        mvc.perform(get("/api/cars/1")).andExpect(status().isOk());
        mvc.perform(get("/api/bookings/availability").param("start", "2026-12-20").param("end", "2026-12-24"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/bookings/cars/1/availability").param("start", "2026-12-20").param("end", "2026-12-24"))
                .andExpect(status().isOk());
    }

    @Test
    void sidornaSkickasFortfarandeTillInloggningen() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
