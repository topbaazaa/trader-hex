package com.stockapp.wallet.adapter.in.web;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/wallet")
@Tag(name = "Wallet & Ledger", description = "Balances, deposit/withdraw, and append-only ledger")
public class WalletController {

    private final WalletUseCase walletUseCase;

    public WalletController(WalletUseCase walletUseCase) {
        this.walletUseCase = walletUseCase;
    }

    @GetMapping
    public WalletResponse getWallet(Authentication auth) {
        return WalletResponse.from(walletUseCase.getWallet(UUID.fromString(auth.getName())));
    }

    @PostMapping("/deposit")
    public WalletResponse deposit(Authentication auth, @Valid @RequestBody CashRequest req) {
        return WalletResponse.from(walletUseCase.deposit(UUID.fromString(auth.getName()), req.amount(), req.description()));
    }

    @PostMapping("/withdraw")
    public WalletResponse withdraw(Authentication auth, @Valid @RequestBody CashRequest req) {
        return WalletResponse.from(walletUseCase.withdraw(UUID.fromString(auth.getName()), req.amount(), req.description()));
    }

    @GetMapping("/ledger")
    public List<LedgerEntry> ledger(Authentication auth) {
        return walletUseCase.getLedger(UUID.fromString(auth.getName()));
    }

    public record CashRequest(
            @NotNull @DecimalMin(value = "1.00", message = "Amount must be at least 1.00") BigDecimal amount,
            String description
    ) {}

    public record WalletResponse(
            String userId,
            BigDecimal availableBalance,
            BigDecimal lockedBalance,
            BigDecimal totalBalance,
            String currency,
            Instant updatedAt
    ) {
        static WalletResponse from(Wallet w) {
            return new WalletResponse(
                    w.getUserId().toString(),
                    w.getAvailableBalance(),
                    w.getLockedBalance(),
                    w.getTotalBalance(),
                    w.getCurrency(),
                    w.getUpdatedAt()
            );
        }
    }
}
