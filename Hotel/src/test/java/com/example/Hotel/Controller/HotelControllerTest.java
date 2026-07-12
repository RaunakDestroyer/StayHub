package com.example.Hotel.Controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.example.Hotel.Interface.HotelInterface;
import com.example.Hotel.dto.Response.HotelResponseDto;

/**
 * Demonstrates the @WebMvcTest slice-testing pattern: only the web layer is loaded,
 * the service is mocked, and security filters are disabled since this is a pure
 * controller/serialization test, not a security test.
 */
@WebMvcTest(HotelController.class)
@AutoConfigureMockMvc(addFilters = false)
class HotelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private HotelInterface hotelService;

    @Test
    void getHotelById_returns200AndBody() throws Exception {
        HotelResponseDto dto = HotelResponseDto.builder()
                .id(1L)
                .name("Taj Palace")
                .location("Mumbai")
                .about("A luxury hotel")
                .build();
        when(hotelService.getHotelById(1L)).thenReturn(dto);

        mockMvc.perform(get("/hotels/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Taj Palace"));
    }

    @Test
    void createHotel_returns201_whenRequestIsValid() throws Exception {
        HotelResponseDto dto = HotelResponseDto.builder()
                .id(1L).name("Taj Palace").location("Mumbai").about("A luxury hotel").build();
        when(hotelService.saveHotel(any())).thenReturn(dto);

        mockMvc.perform(post("/hotels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Taj Palace","location":"Mumbai","about":"A luxury hotel"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void createHotel_returns400_whenNameIsBlank() throws Exception {
        mockMvc.perform(post("/hotels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","location":"Mumbai"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteHotel_returns200() throws Exception {
        mockMvc.perform(delete("/hotels/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
