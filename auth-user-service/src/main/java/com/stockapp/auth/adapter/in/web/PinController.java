package com.stockapp.auth.adapter.in.web;

import com.stockapp.auth.application.port.in.TradingPinUseCase;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth/pin")
@Tag(name = "Trading PIN", description = "Set and verify 6-digit Trading PIN with Redis lockout")
public class PinController {

    private final TradingPinUseCase tradingPinUseCase;

    public PinController(TradingPinUseCase tradingPinUseCase) {
        this.tradingPinUseCase = tradingPinUseCase;
    }

    @GetMapping("/status")
    public TradingPinUseCase.PinStatus status(Authentication authentication) {
        return tradingPinUseCase.getPinStatus(UUID.fromString(authentication.getName()));
    }

    @PostMapping
    public StatusResponse setPin(Authentication authentication, @Valid @RequestBody SetPinRequest req) {
        tradingPinUseCase.setPin(UUID.fromString(authentication.getName()), req.currentPassword(), req.newPin());
        return new StatusResponse(true, "Trading PIN updated");
    }

    @PostMapping("/verify")
    public VerifyResponse verify(Authentication authentication, @Valid @RequestBody VerifyPinRequest req) {
        boolean verified = tradingPinUseCase.verifyPin(UUID.fromString(authentication.getName()), req.pin());
        return new VerifyResponse(verified);
    }

    public record SetPinRequest(
            @NotBlank String currentPassword,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "PIN must be 6 digits") String newPin
    ) {}

    public record VerifyPinRequest(@NotBlank String pin) {}
    public record StatusResponse(boolean success, String message) {}
    public record VerifyResponse(boolean verified) {}
}
