package com.dukaclose.api.platform;

import com.dukaclose.api.auth.AppUserDetails;
import com.dukaclose.api.auth.MeResponse;
import com.dukaclose.api.auth.MeService;
import com.dukaclose.api.auth.Sessions;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;

/** The public signup. Open to everyone (SecurityConfig), so SignupService limits itself. */
@RestController
@RequestMapping("/api/v1/signup")
@RequiredArgsConstructor
public class SignupController {

    private final SignupService signups;
    private final Sessions sessions;
    private final MeService meService;

    @GetMapping("/options")
    public SignupService.Options options() {
        return signups.options();
    }

    /** Creates the account and signs the new owner in, so the app can show them where they stand at once. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeResponse signup(@Valid @RequestBody SignupService.Signup body,
                             HttpServletRequest request, HttpServletResponse response) {
        AppUserDetails owner = signups.signup(body, request.getRemoteAddr());
        sessions.start(UsernamePasswordAuthenticationToken.authenticated(owner, null, owner.getAuthorities()),
                request, response);
        return meService.me(owner);
    }
}
