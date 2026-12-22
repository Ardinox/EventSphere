package com.api.eventsphere.user.controller;

import com.api.eventsphere.common.exception.EmailAlreadyExistsException;
import com.api.eventsphere.common.exception.GlobalExceptionHandler;
import com.api.eventsphere.user.controllers.UserController;
import com.api.eventsphere.user.dto.request.RegisterUserRequest;
import com.api.eventsphere.user.dto.response.UserResponse;
import com.api.eventsphere.user.services.UserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@ExtendWith(MockitoExtension.class)
public class UserControllerTest {
    @Mock
    private UserService userService;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    public void setUp() {
        UserController userController = new UserController(userService);

        mockMvc = MockMvcBuilders
                .standaloneSetup(userController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void registerUser_shouldReturnCreated() throws Exception {
        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        UserResponse response = new UserResponse(
                1L,
                "John Doe",
                "john@example.com",
                LocalDateTime.now()
        );

        when(userService.registerUser(any(RegisterUserRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("John Doe"))
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(userService).registerUser(any(RegisterUserRequest.class));
    }

    @Test
    void registerUser_shouldReturnConflictWhenEmailExists() throws Exception {

        RegisterUserRequest request = new RegisterUserRequest(
                "John Doe",
                "john@example.com",
                "SecurePass123"
        );

        when(userService.registerUser(any(RegisterUserRequest.class)))
                .thenThrow(new EmailAlreadyExistsException(
                        "An account with this email already exists"
                ));

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void registerUser_shouldReturnBadRequestForInvalidInput() throws Exception {

        String invalidRequest = """
                {
                    "fullName": "",
                    "email": "invalid-email",
                    "password": "123"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }
}
