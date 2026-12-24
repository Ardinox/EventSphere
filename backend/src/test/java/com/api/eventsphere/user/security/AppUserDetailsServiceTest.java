package com.api.eventsphere.user.security;

import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AppUserDetailsServiceTest {
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AppUserDetailsService userDetailsService;

    @Test
    void loadUserByUsername_shouldReturn_UserDetails() {
        AppUser user= new AppUser();
        user.setFullName("John Doe");
        user.setEmail("john@example.com");
        user.setPasswordHash("hashedPassword");

        when(userRepository.findByEmail("john@example.com"))
                .thenReturn(Optional.of(user));

        UserDetails userDetails=userDetailsService.loadUserByUsername(
                "john@example.com"
        );

        assertEquals("john@example.com", userDetails.getUsername());
        assertEquals("hashedPassword", userDetails.getPassword());

        assertTrue(userDetails.isEnabled());

        assertTrue(userDetails.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        Objects.equals(authority.getAuthority(), "ROLE_USER")
                ));
    }
    @Test
    void loadUserByUsername_shouldThrowWhenUserDoesNotExist() {

        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername(
                        "unknown@example.com"
                )
        );
    }

    @Test
    void loadUserByUsername_shouldNormalizeEmail() {

        AppUser user = new AppUser();

        user.setId(1L);
        user.setEmail("john@example.com");
        user.setPasswordHash("hashedPassword");

        when(userRepository.findByEmail("john@example.com"))
                .thenReturn(Optional.of(user));

        userDetailsService.loadUserByUsername(
                " JOHN@EXAMPLE.COM "
        );

        verify(userRepository).findByEmail("john@example.com");
    }
}

