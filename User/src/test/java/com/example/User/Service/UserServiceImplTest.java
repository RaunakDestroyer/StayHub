package com.example.User.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.User.Entity.User;
import com.example.User.Exception.ResourceAlreadyExistsException;
import com.example.User.Exception.ResourceNotFound;
import com.example.User.Interface.S3Interface;
import com.example.User.MapStruct.UserMapper;
import com.example.User.Repository.UserRepository;
import com.example.User.Request.UserRequestDto;
import com.example.User.Response.ProfilePhotoUploadResponse;
import com.example.User.Response.UserResponseDto;
import com.example.User.enums.UserStatus;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository repository;

    @Mock
    private UserMapper mapper;

    @Mock
    private S3Interface s3Interface;

    @InjectMocks
    private UserServiceImpl userService;

    private User user;
    private UserRequestDto requestDto;
    private UserResponseDto responseDto;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane@example.com")
                .status(UserStatus.ACTIVE)
                .build();
        requestDto = new UserRequestDto();
        requestDto.setName("Jane Doe");
        requestDto.setEmail("Jane@Example.com");
        responseDto = UserResponseDto.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane@example.com")
                .build();
    }

    @Test
    void createUser_normalizesEmail_andCreatesUser_whenEmailNotTaken() {
        when(repository.findByEmail("jane@example.com")).thenReturn(Optional.empty());
        when(mapper.toEntity(requestDto)).thenReturn(user);
        when(repository.save(user)).thenReturn(user);
        when(mapper.toResponseDto(user)).thenReturn(responseDto);

        UserResponseDto result = userService.createUser(requestDto);

        assertThat(result.getEmail()).isEqualTo("jane@example.com");
        assertThat(user.getEmail()).isEqualTo("jane@example.com");
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verify(repository).save(user);
    }

    @Test
    void createUser_throwsResourceAlreadyExistsException_whenEmailTaken() {
        when(repository.findByEmail("jane@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.createUser(requestDto))
                .isInstanceOf(ResourceAlreadyExistsException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void getUserById_returnsUser_whenFound() {
        when(repository.findById(1L)).thenReturn(Optional.of(user));
        when(mapper.toResponseDto(user)).thenReturn(responseDto);

        UserResponseDto result = userService.getUserById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void getUserById_throwsResourceNotFound_whenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(99L))
                .isInstanceOf(ResourceNotFound.class);
    }

    @Test
    void deleteUser_deletesProfilePhotoFromS3_whenPresent() {
        user.setProfilePhotoKey("profile-photos/1/abc");
        when(repository.findById(1L)).thenReturn(Optional.of(user));

        userService.deleteUser(1L);

        verify(s3Interface).deleteObject("profile-photos/1/abc");
        verify(repository).delete(user);
    }

    @Test
    void deleteUser_skipsS3Call_whenNoProfilePhoto() {
        when(repository.findById(1L)).thenReturn(Optional.of(user));

        userService.deleteUser(1L);

        verify(s3Interface, never()).deleteObject(any());
        verify(repository).delete(user);
    }

    @Test
    void generateProfilePhotoUploadUrl_throwsIllegalArgumentException_forUnsupportedContentType() {
        assertThatThrownBy(() -> userService.generateProfilePhotoUploadUrl(1L, "application/pdf"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generateProfilePhotoUploadUrl_returnsPresignedUrl_forAllowedContentType() {
        when(repository.findById(1L)).thenReturn(Optional.of(user));
        when(s3Interface.generateUploadPresignedUrl(any(), any())).thenReturn("https://s3.example.com/presigned");

        ProfilePhotoUploadResponse result = userService.generateProfilePhotoUploadUrl(1L, "image/png");

        assertThat(result.uploadUrl()).isEqualTo("https://s3.example.com/presigned");
        assertThat(result.objectKey()).startsWith("profile-photos/1/");
    }
}
