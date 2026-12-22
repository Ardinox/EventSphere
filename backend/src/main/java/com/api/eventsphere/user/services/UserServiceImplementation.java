package com.api.eventsphere.user.services;

import com.api.eventsphere.common.exception.EmailAlreadyExistsException;
import com.api.eventsphere.user.dto.request.RegisterUserRequest;
import com.api.eventsphere.user.dto.response.UserResponse;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserServiceImplementation implements UserService{

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserServiceImplementation(UserRepository userRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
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
    private UserResponse mapToResponse(AppUser user){
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getCreatedAt()
        );
    }
}
