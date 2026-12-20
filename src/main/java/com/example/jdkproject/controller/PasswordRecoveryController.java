package com.example.jdkproject.controller;

import com.example.jdkproject.domain.Response;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.service.PasswordRecoveryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user/reset")
public class PasswordRecoveryController {
    private final PasswordRecoveryService recovery;

    public record Request(@NotBlank @Size(max = 255) String userId,
                          @NotBlank @Email @Size(max = 254) String email) {}

    public record Reset(@NotBlank @Size(max = 255) String userId,
                        @NotBlank @Email @Size(max = 254) String email,
                        @NotBlank @Pattern(regexp = "[a-f0-9-]{36}") String ticket,
                        @NotBlank @Pattern(regexp = "[0-9]{8}") String authCode,
                        @NotBlank @Size(min = 8, max = 128) String newUserPw) {}

    @PostMapping("/code")
    public Response<String> send(@Valid @RequestBody Request request) {
        return new Response<>(recovery.send(request.userId(), request.email()), HttpStatus.OK, 0);
    }

    @PostMapping("/password")
    public Response<String> reset(@Valid @RequestBody Reset request) {
        recovery.reset(request.userId(), request.email(), request.ticket(), request.authCode(), request.newUserPw());
        return new Response<>("success", HttpStatus.OK, 0);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Response<Void>> failure(RuntimeException error) {
        ErrorStatus status = error instanceof CommonErrorException common
                ? common.getErrorStatus() : ErrorStatus.SERVER_ERROR;
        return ResponseEntity.status(status.getStatus()).body(new Response<>(status));
    }
}
