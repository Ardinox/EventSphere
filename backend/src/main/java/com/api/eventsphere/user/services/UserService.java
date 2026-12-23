package com.api.eventsphere.user.services;

import com.api.eventsphere.user.dto.request.LoginRequest;
import com.api.eventsphere.user.dto.request.RegisterUserRequest;
import com.api.eventsphere.user.dto.response.LoginResponse;
import com.api.eventsphere.user.dto.response.UserResponse;
import org.apache.catalina.User;

public interface UserService {
    UserResponse registerUser(RegisterUserRequest request);

    LoginResponse login(LoginRequest request);
}
