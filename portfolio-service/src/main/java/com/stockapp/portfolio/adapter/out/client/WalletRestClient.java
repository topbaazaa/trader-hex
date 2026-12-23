package com.stockapp.portfolio.adapter.out.client;

import com.stockapp.portfolio.application.port.out.WalletClientPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

@Component
public class WalletRestClient implements WalletClientPort {

    private static final Logger log = LoggerFactory.getLogger(WalletRestClient.class);
    private final RestClient restClient;

    public WalletRestClient(@Value("${clients.wallet-service-url}") String walletServiceUrl) {
        this.restClient = RestClient.builder().baseUrl(walletServiceUrl).build();
    }

    @Override
    public WalletBalances getBalances(String bearerToken) {
        try {
            List<WalletDto> wallets = restClient.get()
                    .uri("/api/wallets")
                    .header(HttpHeaders.AUTHORIZATION, bearerToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            BigDecimal thbAvail = BigDecimal.ZERO, thbLocked = BigDecimal.ZERO;
            BigDecimal usdAvail = BigDecimal.ZERO, usdLocked = BigDecimal.ZERO;
            if (wallets != null) {
                for (WalletDto w : wallets) {
                    if ("THB".equalsIgnoreCase(w.currency())) {
                        thbAvail = nz(w.availableBalance());
                        thbLocked = nz(w.lockedBalance());
                    } else if ("USD".equalsIgnoreCase(w.currency())) {
                        usdAvail = nz(w.availableBalance());
                        usdLocked = nz(w.lockedBalance());
                    }
                }
            }
            return new WalletBalances(thbAvail, thbLocked, usdAvail, usdLocked);
        } catch (Exception ex) {
            log.warn("Unable to fetch wallet balances from wallet-ledger-service: {}", ex.getMessage());
            return new WalletBalances(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private record WalletDto(String currency, BigDecimal availableBalance, BigDecimal lockedBalance) {}
}
