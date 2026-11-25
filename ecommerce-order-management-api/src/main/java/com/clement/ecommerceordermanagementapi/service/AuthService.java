package com.clement.ecommerceordermanagementapi.service;

import com.clement.ecommerceordermanagementapi.dto.request.LoginRequest;
import com.clement.ecommerceordermanagementapi.dto.request.PasswordChangeRequest;
import com.clement.ecommerceordermanagementapi.dto.request.RegisterRequest;
import com.clement.ecommerceordermanagementapi.dto.response.AuthResponse;
import com.clement.ecommerceordermanagementapi.entity.Cart;
import com.clement.ecommerceordermanagementapi.entity.Role;
import com.clement.ecommerceordermanagementapi.entity.User;
import com.clement.ecommerceordermanagementapi.exception.DuplicateResourceException;
import com.clement.ecommerceordermanagementapi.exception.InvalidCurrentPasswordException;
import com.clement.ecommerceordermanagementapi.exception.ResourceNotFoundException;
import com.clement.ecommerceordermanagementapi.repository.CartRepository;
import com.clement.ecommerceordermanagementapi.repository.UserRepository;
import com.clement.ecommerceordermanagementapi.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {
    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthResponse register(RegisterRequest request) {

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("User", "email", request.getEmail());
        }

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("User", "username", request.getUsername());
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.CUSTOMER)
                .build();

        User savedUser = userRepository.save(user);

        Cart cart = Cart.builder()
                .user(savedUser)
                .build();
        cartRepository.save(cart);

        String token = jwtService.generateToken(savedUser);

        return AuthResponse.builder()
                .token(token)
                .username(savedUser.getActualUsername())
                .email(savedUser.getEmail())
                .role(savedUser.getRole().name())
                .build();
    }
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", request.getEmail()));

        String token = jwtService.generateToken(user);

        return AuthResponse.builder()
                .token(token)
                .username(user.getActualUsername())
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
    }
    public void changePassword(User currentUser, PasswordChangeRequest request) {

        if (!passwordEncoder.matches(request.getCurrentPassword(), currentUser.getPassword())) {
            throw new InvalidCurrentPasswordException();
        }
        currentUser.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(currentUser);

        log.info("Password changed successfully for user: {}", currentUser.getActualUsername());
    }
}