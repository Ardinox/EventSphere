package com.api.eventsphere.user.service;

import com.api.eventsphere.common.exception.EmailAlreadyExistsException;
import com.api.eventsphere.common.exception.InvalidCredentialsException;
import com.api.eventsphere.security.JwtService;
import com.api.eventsphere.user.dto.request.LoginRequest;
import com.api.eventsphere.user.dto.request.RegisterUserRequest;
import com.api.eventsphere.user.dto.response.LoginResponse;
import com.api.eventsphere.user.dto.response.UserResponse;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import com.api.eventsphere.user.security.AppUserDetails;
import com.api.eventsphere.user.services.UserServiceImplementation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UserServiceImplementation userService;

    @Spy
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void registerUser_shouldRegisterSuccessfully() {
        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        when(userRepository.existsByEmail("john@example.com"))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(AppUser.class)))
        .thenAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });

        UserResponse response = userService.registerUser(request);

        assertNotNull(response);
        assertEquals(1L, response.id());

        assertEquals("John Doe", response.fullName());
        assertEquals("john@example.com", response.email());

        verify(userRepository).existsByEmail("john@example.com");
        verify(userRepository).saveAndFlush(any(AppUser.class));
    }

    @Test
    void registerUser_shouldHashPassword() {

        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        when(userRepository.existsByEmail(anyString()))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        userService.registerUser(request);

        ArgumentCaptor<AppUser> captor =
                ArgumentCaptor.forClass(AppUser.class);

        verify(userRepository).saveAndFlush(captor.capture());

        AppUser savedUser = captor.getValue();

        assertNotEquals("SecurePass123", savedUser.getPasswordHash());

        assertTrue(
                passwordEncoder.matches(
                        "SecurePass123",
                        savedUser.getPasswordHash()
                )
        );
    }

    @Test
    void registerUser_shouldNormalizeEmail() {

        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "  JOHN@EXAMPLE.COM  ",
                "SecurePass123"
        );

        when(userRepository.existsByEmail("john@example.com"))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        userService.registerUser(request);

        ArgumentCaptor<AppUser> captor =
                ArgumentCaptor.forClass(AppUser.class);

        verify(userRepository).saveAndFlush(captor.capture());

        assertEquals(
                "john@example.com",
                captor.getValue().getEmail()
        );
    }

    @Test
    void registerUser_shouldTrimFullName() {

        RegisterUserRequest request = new RegisterUserRequest(
                "  John Doe  ",
                "john@example.com",
                "SecurePass123"
        );

        when(userRepository.existsByEmail(anyString()))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.registerUser(request);

        assertEquals("John Doe", response.fullName());
    }

    @Test
    void registerUser_shouldThrowExceptionWhenEmailExists() {

        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        when(userRepository.existsByEmail("john@example.com"))
                .thenReturn(true);

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.registerUser(request)
        );

        verify(userRepository, never()).saveAndFlush(any(AppUser.class));
    }

    @Test
    void registerUser_shouldNotReturnPasswordHash() {

        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        when(userRepository.existsByEmail(anyString()))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.registerUser(request);

        assertNotNull(response);
        assertEquals("john@example.com", response.email());
    }

    @Test
    void registerUser_shouldHandleDatabaseDuplicateEmail() {

        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        when(userRepository.existsByEmail("john@example.com"))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Unique constraint violation"
                ));

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.registerUser(request)
        );

        verify(userRepository).saveAndFlush(any(AppUser.class));
    }

    @Test
    void login_shouldSucceedWithValidCredentials() {

        AppUserDetails userDetails = new AppUserDetails(
                createSampleUser()
        );

        Authentication authenticatedToken =
                UsernamePasswordAuthenticationToken.authenticated(
                        userDetails,
                        null,
                        userDetails.getAuthorities()
                );

        when(authenticationManager.authenticate(any()))
                .thenReturn(authenticatedToken);

        when(jwtService.generateAccessToken(
                1L,
                "john@example.com",
                "ROLE_USER"
        )).thenReturn("mock-jwt-token");

        LoginRequest request = new LoginRequest(
                "john@example.com",
                "SecurePass123"
        );

        LoginResponse response = userService.login(request);

        assertEquals(1L, response.id());
        assertEquals("John Doe", response.fullName());
        assertEquals("john@example.com", response.email());
        assertEquals("mock-jwt-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());

        verify(authenticationManager).authenticate(any());
        verify(jwtService).generateAccessToken(
                1L,
                "john@example.com",
                "ROLE_USER"
        );
    }

    @Test
    void login_shouldFailWithIncorrectPassword() {

        LoginRequest request = new LoginRequest(
                "john@example.com",
                "WrongPassword123"
        );

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(
                InvalidCredentialsException.class,
                () -> userService.login(request)
        );
    }

    @Test
    void login_shouldFailWhenUserDoesNotExist() {

        LoginRequest request = new LoginRequest(
                "unknown@example.com",
                "SecurePass123"
        );

        when(authenticationManager.authenticate(any()))
                .thenThrow(new UsernameNotFoundException("User not found"));

        assertThrows(
                InvalidCredentialsException.class,
                () -> userService.login(request)
        );
    }

    private AppUser createSampleUser() {

        AppUser user = new AppUser();

        user.setId(1L);
        user.setFullName("John Doe");
        user.setEmail("john@example.com");
        user.setPasswordHash("hashedPassword");

        return user;
    }
}
