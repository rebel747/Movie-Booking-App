package com.scaler.bookMyShow.Service;

import com.scaler.bookMyShow.DTOs.SignUpRequest;
import com.scaler.bookMyShow.Exception.ApiException;
import com.scaler.bookMyShow.Model.User;
import com.scaler.bookMyShow.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {
    public static final String NO_PASSWORD = "!";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public User signUp(SignUpRequest request) {
        String email = normalise(request.email());
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("That email already has an account. Log in instead.");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        return userRepository.save(user);
    }

    public User login(String email, String password) {
        return userRepository.findByEmail(normalise(email))
                .filter(u -> !NO_PASSWORD.equals(u.getPassword()))
                .filter(u -> passwordEncoder.matches(password, u.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
    }

    /** Lets a visitor try the app without signing up. */
    public User createGuest() {
        User user = new User();
        user.setName("Guest");
        user.setEmail("guest-" + UUID.randomUUID() + "@guest.invalid");
        user.setPassword(NO_PASSWORD);
        user.setGuest(true);
        return userRepository.save(user);
    }

    public User get(int id) {
        return userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
