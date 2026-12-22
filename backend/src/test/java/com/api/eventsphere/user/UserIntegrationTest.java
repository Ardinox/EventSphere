package com.api.eventsphere.user;

import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
        import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    @Test
    void registerUser_shouldCreateUserSuccessfully() throws Exception {

        String requestBody = """
                {
                    "fullName": "John Doe",
                    "email": "john@example.com",
                    "password": "SecurePass123"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.fullName").value("John Doe"))
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Verify actual database insertion
        AppUser savedUser = userRepository.findByEmail("john@example.com")
                .orElseThrow();

        assertNotNull(savedUser.getId());

        assertEquals("John Doe", savedUser.getFullName());

        assertEquals("john@example.com", savedUser.getEmail());

        // Verify password was hashed
        assertNotEquals(
                "SecurePass123",
                savedUser.getPasswordHash()
        );

        assertTrue(
                passwordEncoder.matches(
                        "SecurePass123",
                        savedUser.getPasswordHash()
                )
        );

        // Verify timestamps
        assertNotNull(savedUser.getCreatedAt());
        assertNotNull(savedUser.getUpdatedAt());
    }

    @Test
    void registerUser_shouldRejectDuplicateEmail() throws Exception {

        // First, insert a user directly into the test database
        AppUser existingUser = new AppUser();

        existingUser.setFullName("Existing User");
        existingUser.setEmail("duplicate@example.com");
        existingUser.setPasswordHash(
                passwordEncoder.encode("ExistingPass123")
        );

        userRepository.saveAndFlush(existingUser);

        // Now attempt registration with the same email
        String requestBody = """
                {
                    "fullName": "Another User",
                    "email": "duplicate@example.com",
                    "password": "AnotherPass123"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Verify the existing user was not replaced
        assertEquals(
                1,
                userRepository.count()
        );
    }

    @Test
    void registerUser_shouldRejectInvalidRequest() throws Exception {

        String requestBody = """
                {
                    "fullName": "",
                    "email": "invalid-email",
                    "password": "123"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        // Invalid requests must not create database records
        assertEquals(0, userRepository.count());
    }
}