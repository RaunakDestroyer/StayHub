package com.example.Hotel.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Hotel.Entity.Hotel;
import com.example.Hotel.Exception.BadRequestException;
import com.example.Hotel.Exception.DuplicateResourceException;
import com.example.Hotel.Exception.ResourceNotFoundException;
import com.example.Hotel.Repository.HotelRepository;
import com.example.Hotel.dto.Request.HotelRequestDTO;
import com.example.Hotel.dto.Response.HotelResponseDto;
import com.example.Hotel.dto.update.HotelUpdateDTO;
import com.example.Hotel.mapper.MapStruct.HotelMapper;

@ExtendWith(MockitoExtension.class)
class HotelServiceTest {

    @Mock
    private HotelRepository hotelRepository;

    @Mock
    private HotelMapper hotelMapper;

    @InjectMocks
    private HotelService hotelService;

    private Hotel hotel;
    private HotelRequestDTO requestDTO;
    private HotelResponseDto responseDto;

    @BeforeEach
    void setUp() {
        hotel = new Hotel(1L, "Taj Palace", "Mumbai", "A luxury hotel");
        requestDTO = new HotelRequestDTO();
        requestDTO.setName("Taj Palace");
        requestDTO.setLocation("Mumbai");
        requestDTO.setAbout("A luxury hotel");
        responseDto = HotelResponseDto.builder()
                .id(1L)
                .name("Taj Palace")
                .location("Mumbai")
                .about("A luxury hotel")
                .build();
    }

    @Test
    void saveHotel_createsHotel_whenNoDuplicateExists() {
        when(hotelRepository.existsByNameAndLocation(requestDTO.getName(), requestDTO.getLocation()))
                .thenReturn(false);
        when(hotelMapper.toEntity(requestDTO)).thenReturn(hotel);
        when(hotelRepository.save(hotel)).thenReturn(hotel);
        when(hotelMapper.toResponseDTO(hotel)).thenReturn(responseDto);

        HotelResponseDto result = hotelService.saveHotel(requestDTO);

        assertThat(result.getName()).isEqualTo("Taj Palace");
        verify(hotelRepository).save(hotel);
    }

    @Test
    void saveHotel_throwsDuplicateResourceException_whenHotelAlreadyExistsAtLocation() {
        when(hotelRepository.existsByNameAndLocation(requestDTO.getName(), requestDTO.getLocation()))
                .thenReturn(true);

        assertThatThrownBy(() -> hotelService.saveHotel(requestDTO))
                .isInstanceOf(DuplicateResourceException.class);

        verify(hotelRepository, never()).save(any());
    }

    @Test
    void getHotelById_returnsHotel_whenFound() {
        when(hotelRepository.findById(1L)).thenReturn(Optional.of(hotel));
        when(hotelMapper.toResponseDTO(hotel)).thenReturn(responseDto);

        HotelResponseDto result = hotelService.getHotelById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void getHotelById_throwsResourceNotFoundException_whenMissing() {
        when(hotelRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> hotelService.getHotelById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getHotelById_throwsBadRequestException_whenIdIsNotPositive() {
        assertThatThrownBy(() -> hotelService.getHotelById(0L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void getAllHotels_returnsMappedList() {
        when(hotelRepository.findAll()).thenReturn(List.of(hotel));
        when(hotelMapper.toResponseDTO(hotel)).thenReturn(responseDto);

        List<HotelResponseDto> result = hotelService.getAllHotels();

        assertThat(result).hasSize(1).containsExactly(responseDto);
    }

    @Test
    void updateHotel_updatesAndReturnsHotel() {
        HotelUpdateDTO updateDTO = new HotelUpdateDTO();
        updateDTO.setName("Taj Palace");
        updateDTO.setLocation("Mumbai");

        when(hotelRepository.findById(1L)).thenReturn(Optional.of(hotel));
        when(hotelRepository.existsByNameAndLocation(updateDTO.getName(), updateDTO.getLocation()))
                .thenReturn(false);
        when(hotelRepository.save(hotel)).thenReturn(hotel);
        when(hotelMapper.toResponseDTO(hotel)).thenReturn(responseDto);

        HotelResponseDto result = hotelService.updateHotel(1L, updateDTO);

        assertThat(result).isEqualTo(responseDto);
        verify(hotelMapper).updateHotelFromDto(updateDTO, hotel);
    }

    @Test
    void deleteHotel_deletesHotel_whenExists() {
        when(hotelRepository.existsById(1L)).thenReturn(true);

        hotelService.deleteHotel(1L);

        verify(hotelRepository, times(1)).deleteById(1L);
    }

    @Test
    void deleteHotel_throwsResourceNotFoundException_whenMissing() {
        when(hotelRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> hotelService.deleteHotel(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(hotelRepository, never()).deleteById(any());
    }
}
