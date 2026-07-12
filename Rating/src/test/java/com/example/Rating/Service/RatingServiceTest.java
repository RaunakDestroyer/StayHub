package com.example.Rating.Service;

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

import com.example.Rating.Entity.Rating;
import com.example.Rating.Exception.BadRequestException;
import com.example.Rating.Exception.DuplicateResourceException;
import com.example.Rating.Exception.ResourceNotFoundException;
import com.example.Rating.Mapper.MapStruct.RatingMapper;
import com.example.Rating.Repository.RatingRepository;
import com.example.Rating.dto.Response.RatingResponseDTO;
import com.example.Rating.dto.Update.RatingUpdateDTO;
import com.example.Rating.dto.request.RatingRequestDTO;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    @Mock
    private RatingRepository ratingRepository;

    @Mock
    private RatingMapper ratingMapper;

    @InjectMocks
    private RatingService ratingService;

    private Rating rating;
    private RatingRequestDTO requestDTO;
    private RatingResponseDTO responseDTO;

    @BeforeEach
    void setUp() {
        rating = new Rating(1L, 10L, 20L, 5, "Excellent stay, would come back!");
        requestDTO = new RatingRequestDTO();
        requestDTO.setUserId(10L);
        requestDTO.setHotelId(20L);
        requestDTO.setRating(5);
        requestDTO.setFeedback("Excellent stay, would come back!");
        responseDTO = new RatingResponseDTO(1L, 10L, 20L, 5, "Excellent stay, would come back!");
    }

    @Test
    void saveRating_createsRating_whenUserHasNotRatedHotelBefore() {
        when(ratingRepository.existsByUserIdAndHotelId(10L, 20L)).thenReturn(false);
        when(ratingMapper.toEntity(requestDTO)).thenReturn(rating);
        when(ratingRepository.save(rating)).thenReturn(rating);
        when(ratingMapper.toResponseDTO(rating)).thenReturn(responseDTO);

        RatingResponseDTO result = ratingService.saveRating(requestDTO);

        assertThat(result.getRating()).isEqualTo(5);
        verify(ratingRepository).save(rating);
    }

    @Test
    void saveRating_throwsDuplicateResourceException_whenUserAlreadyRatedHotel() {
        when(ratingRepository.existsByUserIdAndHotelId(10L, 20L)).thenReturn(true);

        assertThatThrownBy(() -> ratingService.saveRating(requestDTO))
                .isInstanceOf(DuplicateResourceException.class);

        verify(ratingRepository, never()).save(any());
    }

    @Test
    void getRatingsByHotelId_returnsMappedList() {
        when(ratingRepository.findByHotelId(20L)).thenReturn(List.of(rating));
        when(ratingMapper.toResponseDTO(rating)).thenReturn(responseDTO);

        List<RatingResponseDTO> result = ratingService.getRatingsByHotelId(20L);

        assertThat(result).containsExactly(responseDTO);
    }

    @Test
    void getRatingsByUserId_throwsResourceNotFoundException_whenNoneExist() {
        when(ratingRepository.findByUserId(10L)).thenReturn(List.of());

        assertThatThrownBy(() -> ratingService.getRatingsByUserId(10L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getRatingsByUserId_throwsBadRequestException_whenUserIdNotPositive() {
        assertThatThrownBy(() -> ratingService.getRatingsByUserId(0L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void updateRating_updatesAndReturnsRating() {
        RatingUpdateDTO updateDTO = new RatingUpdateDTO();
        updateDTO.setRating(4);
        updateDTO.setFeedback("Good, but room was small");

        when(ratingRepository.findById(1L)).thenReturn(Optional.of(rating));
        when(ratingRepository.save(rating)).thenReturn(rating);
        when(ratingMapper.toResponseDTO(rating)).thenReturn(responseDTO);

        RatingResponseDTO result = ratingService.updateRating(1L, updateDTO);

        assertThat(result).isEqualTo(responseDTO);
        verify(ratingMapper).updateRatingFromDto(updateDTO, rating);
    }

    @Test
    void deleteRating_deletesRating_whenExists() {
        when(ratingRepository.existsById(1L)).thenReturn(true);

        ratingService.deleteRating(1L);

        verify(ratingRepository, times(1)).deleteById(1L);
    }

    @Test
    void deleteRating_throwsResourceNotFoundException_whenMissing() {
        when(ratingRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> ratingService.deleteRating(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(ratingRepository, never()).deleteById(any());
    }
}
