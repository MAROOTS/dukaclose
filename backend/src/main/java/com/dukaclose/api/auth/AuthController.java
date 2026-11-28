package com.dukaclose.api.auth;

import com.dukaclose.api.common.ApiError;
import com.dukaclose.api.common.PhoneNumbers;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final MeService meService;
    private final LoginThrottle throttle;
    private final AccountService accounts;
    private final SecurityContextHolderStrategy holderStrategy = SecurityContextHolder.getContextHolderStrategy();

    @PostMapping("/auth/login")
    public MeResponse login(@Valid @RequestBody LoginRequest body,
                            HttpServletRequest request, HttpServletResponse response) {
        String identifier = PhoneNumbers.lenient(body.identifier());
        String ip = request.getRemoteAddr();

        throttle.requireNotLocked(identifier, ip);          // 429 while locked, and the password is not even checked

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(identifier, body.password()));
        } catch (AuthenticationException e) {
            throttle.recordFailure(identifier, ip);         // wrong password, unknown phone and inactive user all count
            throw e;
        }
        throttle.clear(identifier);

        establish(authentication, request, response);
        return meService.me((AppUserDetails) authentication.getPrincipal());
    }

    /** Changes the person's own password, ends all their other sessions, and keeps this one signed in. */
    @PostMapping("/auth/change-password")
    public MeResponse changePassword(@AuthenticationPrincipal AppUserDetails me,
                                     @Valid @RequestBody ChangePasswordRequest body,
                                     HttpServletRequest request, HttpServletResponse response) {
        AppUserDetails fresh = accounts.changePassword(me.userId(), request.getRemoteAddr(),
                body.currentPassword(), body.newPassword());
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(fresh, null, fresh.getAuthorities());
        establish(authentication, request, response);
        return meService.me(fresh);
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AppUserDetails principal) {
        return meService.me(principal);
    }

    /** A new session id on every sign-in or password change (session fixation), saved into the session. */
    private void establish(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = holderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        holderStrategy.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    // One generic message for wrong password, unknown phone and inactive account
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> badLogin(AuthenticationException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError("INVALID_CREDENTIALS", "Invalid phone or password"));
    }
}