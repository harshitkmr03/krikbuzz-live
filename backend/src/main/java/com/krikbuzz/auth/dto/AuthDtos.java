package com.krikbuzz.auth.dto;

import com.krikbuzz.auth.Role;
import com.krikbuzz.auth.User;
import com.krikbuzz.auth.UserPrincipal;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record SignupRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Valid email is required")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
            String password,

            @NotBlank(message = "Name is required")
            @Size(min = 1, max = 100, message = "Name is required")
            String name
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Valid email is required")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record UserDto(String id, String email, String name, Role role) {
        public static UserDto from(User user) {
            return new UserDto(user.getId(), user.getEmail(), user.getName(), user.getRole());
        }

        public static UserDto from(UserPrincipal p) {
            return new UserDto(p.id(), p.email(), p.name(), p.role());
        }
    }

    public record AuthResponse(String token, UserDto user) {}
}
