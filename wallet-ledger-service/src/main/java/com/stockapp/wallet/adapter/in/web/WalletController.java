package com.stockapp.wallet.adapter.in.web;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.domain.model.Currency;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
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
@RequestMapping({"/api/wallets", "/api/wallet"})
@Tag(name = "Wallet & FX Exchange", description = "Multi-currency wallets (THB & USD), server-side FX conversion, and append-only ledger")
public class WalletController {

    private final WalletUseCase walletUseCase;

    public WalletController(WalletUseCase walletUseCase) {
        this.walletUseCase = walletUseCase;
    }

    @GetMapping
    @Operation(summary = "List user's multi-currency wallets (auto-creates THB & USD if missing)")
    public List<WalletResponse> getWallets(Authentication auth) {
        return walletUseCase.getWallets(UUID.fromString(auth.getName())).stream()
                .map(WalletResponse::from).toList();
    }

    @GetMapping("/{currency}")
    @Operation(summary = "Get a specific currency wallet (THB or USD)")
    public WalletResponse getWalletByCurrency(Authentication auth, @PathVariable Currency currency) {
        return WalletResponse.from(walletUseCase.getWallet(UUID.fromString(auth.getName()), currency));
    }

    @PostMapping("/deposit")
    @Operation(summary = "Deposit cash into THB or USD wallet")
    public WalletResponse deposit(Authentication auth, @Valid @RequestBody CashRequest req) {
        Currency cur = req.currency() == null ? Currency.THB : req.currency();
        return WalletResponse.from(walletUseCase.deposit(UUID.fromString(auth.getName()), cur, req.amount(), req.description()));
    }

    @PostMapping("/withdraw")
    @Operation(summary = "Withdraw cash from THB or USD wallet")
    public WalletResponse withdraw(Authentication auth, @Valid @RequestBody CashRequest req) {
        Currency cur = req.currency() == null ? Currency.THB : req.currency();
        return WalletResponse.from(walletUseCase.withdraw(UUID.fromString(auth.getName()), cur, req.amount(), req.description()));
    }

    @PostMapping("/exchange")
    @Operation(
            summary = "Convert funds between THB and USD using live Redis USD/THB rate",
            description = "Backend fetches authoritative rate from Redis market:fx:USDTHB; locks both wallets atomically and appends FX_CONVERT_OUT & FX_CONVERT_IN ledger entries."
    )
    public ExchangeResponse exchange(Authentication auth, @Valid @RequestBody ExchangeRequest req) {
        WalletUseCase.ExchangeResult r = walletUseCase.exchange(
                UUID.fromString(auth.getName()), req.fromCurrency(), req.toCurrency(), req.amount()
        );
        return new ExchangeResponse(
                r.fromCurrency(), r.toCurrency(), r.debitedAmount(), r.creditedAmount(), r.fxRate(),
                WalletResponse.from(r.sourceWallet()), WalletResponse.from(r.targetWallet())
        );
    }

    @GetMapping("/ledger")
    @Operation(summary = "Get append-only multi-currency ledger entries")
    public List<LedgerEntry> ledger(Authentication auth) {
        return walletUseCase.getLedger(UUID.fromString(auth.getName()));
    }

    @Schema(description = "Deposit or withdrawal request")
    public record CashRequest(
            @Schema(description = "Wallet currency (THB or USD)", example = "THB") Currency currency,
            @NotNull @DecimalMin(value = "1.00", message = "Amount must be at least 1.00") BigDecimal amount,
            String description
    ) {}

    @Schema(description = "FX conversion request (rate always resolved server-side from Redis)")
    public record ExchangeRequest(
            @NotNull @Schema(example = "THB") Currency fromCurrency,
            @NotNull @Schema(example = "USD") Currency toCurrency,
            @NotNull @DecimalMin(value = "1.00", message = "Amount must be at least 1.00") BigDecimal amount
    ) {}

    public record ExchangeResponse(
            String fromCurrency,
            String toCurrency,
            BigDecimal debitedAmount,
            BigDecimal creditedAmount,
            BigDecimal fxRate,
            WalletResponse sourceWallet,
            WalletResponse targetWallet
    ) {}

    public record WalletResponse(
            String id,
            String userId,
            String currency,
            BigDecimal availableBalance,
            BigDecimal lockedBalance,
            BigDecimal totalBalance,
            Instant updatedAt
    ) {
        static WalletResponse from(Wallet w) {
            return new WalletResponse(
                    w.getId().toString(),
                    w.getUserId().toString(),
                    w.getCurrency(),
                    w.getAvailableBalance(),
                    w.getLockedBalance(),
                    w.getTotalBalance(),
                    w.getUpdatedAt()
            );
        }
    }
}
