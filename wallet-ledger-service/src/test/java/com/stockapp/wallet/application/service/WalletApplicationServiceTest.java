package com.stockapp.wallet.application.service;

import com.stockapp.wallet.application.port.in.WalletUseCase;
import com.stockapp.wallet.application.port.out.DistributedLockPort;
import com.stockapp.wallet.application.port.out.FxRatePort;
import com.stockapp.wallet.application.port.out.OutboxEventPort;
import com.stockapp.wallet.application.port.out.WalletRepositoryPort;
import com.stockapp.wallet.domain.model.Currency;
import com.stockapp.wallet.domain.model.LedgerEntry;
import com.stockapp.wallet.domain.model.Wallet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletApplicationServiceTest {

    @Mock private WalletRepositoryPort walletRepository;
    @Mock private DistributedLockPort distributedLock;
    @Mock private FxRatePort fxRatePort;
    @Mock private OutboxEventPort outbox;

    private WalletApplicationService service;

    @BeforeEach
    void setUp() {
        lenient().when(distributedLock.executeWithLock(anyString(), any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        service = new WalletApplicationService(walletRepository, distributedLock, fxRatePort, outbox);
    }

    @Test
    void exchangesThbToUsdAtomicallyUsingServerSideRateAndAppendsBothLedgerEntries() {
        UUID userId = UUID.randomUUID();
        Wallet thb = new Wallet(UUID.randomUUID(), userId, new BigDecimal("34000.0000"), BigDecimal.ZERO, "THB", 0L, Instant.now());
        Wallet usd = new Wallet(UUID.randomUUID(), userId, new BigDecimal("100.0000"), BigDecimal.ZERO, "USD", 0L, Instant.now());

        when(fxRatePort.getUsdThbRate()).thenReturn(new BigDecimal("34.0000"));
        when(walletRepository.findByUserIdAndCurrencyForUpdate(userId, "THB")).thenReturn(Optional.of(thb));
        when(walletRepository.findByUserIdAndCurrencyForUpdate(userId, "USD")).thenReturn(Optional.of(usd));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletUseCase.ExchangeResult result = service.exchange(userId, Currency.THB, Currency.USD, new BigDecimal("3400.00"));

        assertEquals(new BigDecimal("3400.0000"), result.debitedAmount());
        assertEquals(new BigDecimal("100.0000"), result.creditedAmount());
        assertEquals(new BigDecimal("30600.0000"), result.sourceWallet().getAvailableBalance());
        assertEquals(new BigDecimal("200.0000"), result.targetWallet().getAvailableBalance());

        ArgumentCaptor<LedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(walletRepository, times(2)).appendLedger(ledgerCaptor.capture());
        List<LedgerEntry> entries = ledgerCaptor.getAllValues();
        assertEquals("FX_CONVERT_OUT", entries.get(0).entryType());
        assertEquals("THB", entries.get(0).currency());
        assertEquals(new BigDecimal("34.0000"), entries.get(0).fxRate());
        assertEquals("FX_CONVERT_IN", entries.get(1).entryType());
        assertEquals("USD", entries.get(1).currency());
    }
}
