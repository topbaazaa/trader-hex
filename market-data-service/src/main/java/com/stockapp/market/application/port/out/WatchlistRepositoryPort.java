package com.stockapp.market.application.port.out;

import java.util.List;
import java.util.UUID;

public interface WatchlistRepositoryPort {
    List<String> findSymbolsByUserId(UUID userId);
    void add(UUID userId, String symbol);
    void remove(UUID userId, String symbol);
}
