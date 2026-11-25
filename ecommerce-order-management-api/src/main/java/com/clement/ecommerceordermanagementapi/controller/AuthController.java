package com.clement.ecommerceordermanagementapi.controller;

import com.clement.ecommerceordermanagementapi.dto.request.LoginRequest;
import com.clement.ecommerceordermanagementapi.dto.request.PasswordChangeRequest;
import com.clement.ecommerceordermanagementapi.dto.request.RegisterRequest;
import com.clement.ecommerceordermanagementapi.dto.response.AuthResponse;
import com.clement.ecommerceordermanagementapi.entity.User;
import com.clement.ecommerceordermanagementapi.service.AuthService;
import jakarta.validation.Valid; import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;


@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor

public class AuthController {
    private final AuthService authService;

    @Operation(summary = "Register a new customer account",
            description = "Creates a new CUSTOMER account and returns a JWT token immediately.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Account created successfully"),
            @ApiResponse(responseCode = "409", description = "Email or username already in use"),
            @ApiResponse(responseCode = "400", description = "Validation failed")
    })
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Authenticate and receive a JWT token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login successful, token returned"),
            @ApiResponse(responseCode = "401", description = "Invalid email or password")
    })
    @PostMapping("/login") public ResponseEntity<AuthResponse> login( @Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Change the authenticated user's password",
            description = "Requires the current password for re-verification before setting a new one.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Password changed successfully"),
            @ApiResponse(responseCode = "400", description = "Current password is incorrect, or validation failed")
    })
    @PatchMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody PasswordChangeRequest request) {

        authService.changePassword(currentUser, request);
        return ResponseEntity.noContent().build();
    }
}
