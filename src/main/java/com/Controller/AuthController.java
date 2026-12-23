package com.scaler.bookMyShow.Controller;

import com.scaler.bookMyShow.DTOs.LoginRequest;
import com.scaler.bookMyShow.DTOs.SignUpRequest;
import com.scaler.bookMyShow.DTOs.UserView;
import com.scaler.bookMyShow.Model.User;
import com.scaler.bookMyShow.Service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Logout is handled by Spring Security at POST /api/auth/logout. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;
    private final HttpSessionSecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    @PostMapping("/signup")
    public UserView signUp(@Valid @RequestBody SignUpRequest body, HttpServletRequest req, HttpServletResponse res) {
        return startSession(userService.signUp(body), req, res);
    }

    @PostMapping("/login")
    public UserView login(@Valid @RequestBody LoginRequest body, HttpServletRequest req, HttpServletResponse res) {
        return startSession(userService.login(body.email(), body.password()), req, res);
    }

    @PostMapping("/guest")
    public UserView guest(HttpServletRequest req, HttpServletResponse res) {
        return startSession(userService.createGuest(), req, res);
    }

    /** 204 means "not logged in". */
    @GetMapping("/me")
    public ResponseEntity<UserView> me(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(UserView.of(userService.get(Integer.parseInt(authentication.getName()))));
    }

    private UserView startSession(User user, HttpServletRequest req, HttpServletResponse res) {
        if (req.getSession(false) != null) {
            req.changeSessionId(); // prevents session fixation
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                String.valueOf(user.getId()), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, req, res);
        return UserView.of(user);
    }
}
