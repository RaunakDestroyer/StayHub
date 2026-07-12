package com.example.User.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.User.Entity.User;
import com.example.User.Entity.UserAddress;
import com.example.User.Exception.ResourceAlreadyExistsException;
import com.example.User.Exception.ResourceNotFound;
import com.example.User.MapStruct.AddressMapper;
import com.example.User.Repository.UserAddressRepository;
import com.example.User.Repository.UserRepository;
import com.example.User.Request.UserAddressRequestDto;
import com.example.User.Response.UserAddressResponseDto;

@ExtendWith(MockitoExtension.class)
class AddressServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserAddressRepository addressRepository;

    @Mock
    private AddressMapper addressMapper;

    @InjectMocks
    private AddressServiceImpl addressService;

    private User user;
    private UserAddress address;
    private UserAddressRequestDto requestDto;
    private UserAddressResponseDto responseDto;

    @BeforeEach
    void setUp() {
        user = User.builder().id(1L).build();
        address = UserAddress.builder().id(1L).user(user).city("Mumbai").build();
        requestDto = new UserAddressRequestDto();
        requestDto.setStreet("123 Main St");
        requestDto.setCity("Mumbai");
        requestDto.setState("Maharashtra");
        requestDto.setCountry("India");
        requestDto.setPincode("400001");
        responseDto = UserAddressResponseDto.builder().id(1L).city("Mumbai").build();
    }

    @Test
    void createAddress_createsAddress_whenUserHasNoAddressYet() {
        when(addressRepository.existsByUserId(1L)).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(addressMapper.toEntity(requestDto)).thenReturn(address);
        when(addressRepository.save(address)).thenReturn(address);
        when(addressMapper.toResponseDto(address)).thenReturn(responseDto);

        UserAddressResponseDto result = addressService.createAddress(1L, requestDto);

        assertThat(result.getCity()).isEqualTo("Mumbai");
        assertThat(address.getUser()).isEqualTo(user);
    }

    @Test
    void createAddress_throwsResourceAlreadyExistsException_whenAddressAlreadyExists() {
        when(addressRepository.existsByUserId(1L)).thenReturn(true);

        assertThatThrownBy(() -> addressService.createAddress(1L, requestDto))
                .isInstanceOf(ResourceAlreadyExistsException.class);
    }

    @Test
    void createAddress_throwsResourceNotFound_whenUserMissing() {
        when(addressRepository.existsByUserId(1L)).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.createAddress(1L, requestDto))
                .isInstanceOf(ResourceNotFound.class);
    }

    @Test
    void getAddressByUserId_throwsResourceNotFound_whenNoAddressExists() {
        when(addressRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.getAddressByUserId(1L))
                .isInstanceOf(ResourceNotFound.class);
    }

    @Test
    void deleteAddress_deletesAddress_whenUserAndAddressExist() {
        when(userRepository.existsById(1L)).thenReturn(true);
        when(addressRepository.findByUserId(1L)).thenReturn(Optional.of(address));

        addressService.deleteAddress(1L);
    }

    @Test
    void deleteAddress_throwsResourceNotFound_whenUserMissing() {
        when(userRepository.existsById(1L)).thenReturn(false);

        assertThatThrownBy(() -> addressService.deleteAddress(1L))
                .isInstanceOf(ResourceNotFound.class);
    }
}
