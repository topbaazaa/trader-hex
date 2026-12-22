package com.stockapp.market.adapter.out.persistence;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "watchlists")
@IdClass(WatchlistJpaEntity.WatchlistId.class)
public class WatchlistJpaEntity {
    @Id
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Id
    @Column(name = "symbol", length = 20, nullable = false)
    private String symbol;

    public WatchlistJpaEntity() {}
    public WatchlistJpaEntity(String userId, String symbol) {
        this.userId = userId;
        this.symbol = symbol;
    }

    public String getUserId() { return userId; }
    public String getSymbol() { return symbol; }

    public static class WatchlistId implements Serializable {
        private String userId;
        private String symbol;
        public WatchlistId() {}
        public WatchlistId(String userId, String symbol) {
            this.userId = userId;
            this.symbol = symbol;
        }
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof WatchlistId that)) return false;
            return Objects.equals(userId, that.userId) && Objects.equals(symbol, that.symbol);
        }
        @Override
        public int hashCode() { return Objects.hash(userId, symbol); }
    }
}
