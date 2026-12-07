package com.pamplona.authcore.infrastructure.adapters.in.rest;

import com.pamplona.authcore.application.ports.in.AssignRoleUseCase;
import com.pamplona.authcore.application.ports.in.ListUsersUseCase;
import com.pamplona.authcore.application.ports.in.LoginUseCase;
import com.pamplona.authcore.application.ports.in.RegisterUserUseCase;
import com.pamplona.authcore.application.ports.in.RequestRoleChangeUseCase;
import com.pamplona.authcore.application.ports.in.ResendVerificationUseCase;
import com.pamplona.authcore.application.ports.in.RoleChangeChallengeResult;
import com.pamplona.authcore.application.ports.in.VerifyEmailUseCase;
import com.pamplona.authcore.application.ports.out.Pagina;
import com.pamplona.authcore.application.ports.out.Paginacion;
import com.pamplona.authcore.domain.User;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.AdminCreateUserRequest;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.AssignRoleRequest;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.LoginRequest;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.LoginResponse;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.RegisterRequest;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.RegisterResponse;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.ResendVerificationRequest;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.RoleChallengeRequest;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.RoleChallengeResponse;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.UserResponse;
import com.pamplona.authcore.infrastructure.adapters.in.rest.dto.UsuariosR;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Adaptador de entrada REST. Este es el UNICO punto de contacto que
 * dominio-service (y cualquier cliente) tiene con authcore-service.
 * Contrato: ver README.md
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final RegisterUserUseCase registerUserUseCase;
    private final LoginUseCase loginUseCase;
    private final AssignRoleUseCase assignRoleUseCase;
    private final RequestRoleChangeUseCase requestRoleChangeUseCase;
    private final ListUsersUseCase listUsersUseCase;
    private final VerifyEmailUseCase verifyEmailUseCase;
    private final ResendVerificationUseCase resendVerificationUseCase;

    public AuthController(RegisterUserUseCase registerUserUseCase,
                           LoginUseCase loginUseCase,
                           AssignRoleUseCase assignRoleUseCase,
                           RequestRoleChangeUseCase requestRoleChangeUseCase,
                           ListUsersUseCase listUsersUseCase,
                           VerifyEmailUseCase verifyEmailUseCase,
                           ResendVerificationUseCase resendVerificationUseCase) {
        this.registerUserUseCase = registerUserUseCase;
        this.loginUseCase = loginUseCase;
        this.assignRoleUseCase = assignRoleUseCase;
        this.requestRoleChangeUseCase = requestRoleChangeUseCase;
        this.listUsersUseCase = listUsersUseCase;
        this.verifyEmailUseCase = verifyEmailUseCase;
        this.resendVerificationUseCase = resendVerificationUseCase;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        User created = registerUserUseCase.register(request.username(), request.password(), request.email(),
                request.imageUrl());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new RegisterResponse(created.getId(), created.getUsername(), created.getImageUrl(),
                        created.needsEmailVerification()));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        String token = loginUseCase.login(request.username(), request.password());
        return ResponseEntity.ok(new LoginResponse(token));
    }

    @GetMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@RequestParam String token) {
        verifyEmailUseCase.verifyEmail(token);
        return ResponseEntity.ok(Map.of("mensaje", "Correo verificado correctamente"));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Void> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        resendVerificationUseCase.resendVerification(request.username());
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }

    @PostMapping("/users/{id}/role-challenge")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoleChallengeResponse> requestRoleChange(Authentication authentication,
                                                                   @PathVariable Long id,
                                                                   @Valid @RequestBody RoleChallengeRequest request) {
        RoleChangeChallengeResult result = requestRoleChangeUseCase.requestRoleChange(
                authentication.getName(), id, request.password());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new RoleChallengeResponse(result.maskedEmail(), result.expiresInMinutes()));
    }

    @PostMapping("/users/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> assignRole(Authentication authentication, @PathVariable Long id,
                                           @Valid @RequestBody AssignRoleRequest request) {
        assignRoleUseCase.assignRole(authentication.getName(), id, request.role(), request.code());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RegisterResponse> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        User created = registerUserUseCase.register(request.username(), request.password(), request.email(),
                request.imageUrl());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new RegisterResponse(created.getId(), created.getUsername(), created.getImageUrl(),
                        created.needsEmailVerification()));
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuariosR listUsers(@RequestParam(required = false) String q,
                               @RequestParam(required = false) String rol,
                               @RequestParam(defaultValue = "1") int pagina,
                               @RequestParam(defaultValue = "20") int tamano) {
        Pagina<User> p = listUsersUseCase.listUsers(q, rol, Paginacion.de(pagina, tamano));
        return new UsuariosR(p.total(), p.pagina(), p.tamano(), p.totalPaginas(),
                p.contenido().stream().map(UserResponse::from).toList());
    }
}
