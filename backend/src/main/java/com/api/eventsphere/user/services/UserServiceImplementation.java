package com.api.eventsphere.user.services;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserServiceImplementation implements UserService{

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public UserServiceImplementation(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public UserResponse registerUser(RegisterUserRequest request) {
        String normalizedEmail=request.email().trim().toLowerCase();

        if(userRepository.existsByEmail(normalizedEmail)){
            throw new EmailAlreadyExistsException(
                    "An account with this email already exists"
            );
        }

        String hashedPassword = passwordEncoder.encode(request.password());

        AppUser user=new AppUser();

        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(hashedPassword);

        AppUser savedUser;
        try{
            savedUser=userRepository.saveAndFlush(user);
        }catch(DataIntegrityViolationException e){
            throw new EmailAlreadyExistsException(
                    "An account with this email already exists"
            );
        }

        return mapToResponse(savedUser);
    }

    @Override
    public LoginResponse  login(LoginRequest request){
        String normalizedEmail=request.email().trim().toLowerCase();

        try{
            Authentication authentication=authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            normalizedEmail,
                            request.password()
                    )
            );
            AppUserDetails userDetails=(AppUserDetails) authentication.getPrincipal();

            String role = userDetails.getAuthorities().iterator().next().getAuthority();

            String accessToken = jwtService.generateAccessToken(
                    userDetails.getUserId(),
                    userDetails.getUsername(),
                    role
            );

            return new LoginResponse(
                    userDetails.getUserId(),
                    userDetails.getFullName(),
                    userDetails.getUsername(),
                    "Login successful",
                    accessToken,
                    "Bearer"
            );
        }catch(AuthenticationException e){
            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }
    }

    private UserResponse mapToResponse(AppUser user){
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getCreatedAt()
        );
    }
}
