package com.example.Aggregator.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Aggregator.Dto.FullUserProfileDto;
import com.example.Aggregator.Dto.HotelResponseDto;
import com.example.Aggregator.Dto.HotelWithRatingsDto;
import com.example.Aggregator.Dto.RatingResponseDto;
import com.example.Aggregator.Dto.UserAddressResponseDto;
import com.example.Aggregator.Dto.UserDashboardDto;
import com.example.Aggregator.Dto.UserResponseDto;

@ExtendWith(MockitoExtension.class)
class AggregatorServiceTest {

    @Mock
    private AggregatorFeignService feignService;

    @InjectMocks
    private AggregatorService aggregatorService;

    private UserResponseDto user;
    private UserAddressResponseDto address;
    private RatingResponseDto rating;
    private HotelResponseDto hotel;

    @BeforeEach
    void setUp() {
        user = new UserResponseDto();
        user.setId(1L);
        address = new UserAddressResponseDto();
        address.setCity("Mumbai");
        rating = new RatingResponseDto(1L, 1L, 20L, 5, "Great stay");
        hotel = new HotelResponseDto(20L, "Taj Palace", "Mumbai", "A luxury hotel");
    }

    @Test
    void getFullUserProfile_composesUserAddressAndRatings() {
        when(feignService.fetchUser(1L)).thenReturn(user);
        when(feignService.fetchAddress(1L)).thenReturn(address);
        when(feignService.fetchRatingsByUser(1L)).thenReturn(List.of(rating));

        FullUserProfileDto result = aggregatorService.getFullUserProfile(1L);

        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.getAddress()).isEqualTo(address);
        assertThat(result.getRatings()).containsExactly(rating);
    }

    @Test
    void getHotelWithRatings_composesHotelAndItsRatings() {
        when(feignService.fetchHotel(20L)).thenReturn(hotel);
        when(feignService.fetchRatingsByHotel(20L)).thenReturn(List.of(rating));

        HotelWithRatingsDto result = aggregatorService.getHotelWithRatings(20L);

        assertThat(result.getHotel()).isEqualTo(hotel);
        assertThat(result.getRatings()).containsExactly(rating);
    }

    @Test
    void getUserDashboard_composesUserAddressRatingsAndTheirHotels() {
        when(feignService.fetchUser(1L)).thenReturn(user);
        when(feignService.fetchAddress(1L)).thenReturn(address);
        when(feignService.fetchRatingsByUser(1L)).thenReturn(List.of(rating));
        when(feignService.fetchHotel(20L)).thenReturn(hotel);

        UserDashboardDto result = aggregatorService.getUserDashboard(1L);

        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.getHotels()).containsExactly(hotel);
    }
}
