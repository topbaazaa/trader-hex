package com.stockapp.portfolio.application.service;

import com.stockapp.portfolio.application.port.in.PortfolioUseCase;
import com.stockapp.portfolio.application.port.out.HoldingRepositoryPort;
import com.stockapp.portfolio.application.port.out.MarketPriceClientPort;
import com.stockapp.portfolio.application.port.out.OutboxEventPort;
import com.stockapp.portfolio.domain.model.Holding;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class PortfolioApplicationService implements PortfolioUseCase {

    private final HoldingRepositoryPort holdingRepository;
    private final MarketPriceClientPort marketPriceClient;
    private final OutboxEventPort outbox;

    public PortfolioApplicationService(HoldingRepositoryPort holdingRepository,
                                       MarketPriceClientPort marketPriceClient,
                                       OutboxEventPort outbox) {
        this.holdingRepository = holdingRepository;
        this.marketPriceClient = marketPriceClient;
        this.outbox = outbox;
    }

    @Override
    public PortfolioSummary getPortfolio(UUID userId) {
        List<Holding> holdings = holdingRepository.findByUserId(userId);
        List<HoldingView> views = new ArrayList<>();
        BigDecimal totalValue = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;

        for (Holding h : holdings) {
            if (h.getTotalQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            var quoteOpt = marketPriceClient.getQuote(h.getSymbol());
            BigDecimal currentPrice = quoteOpt.map(MarketPriceClientPort.StockQuote::price)
                    .orElse(h.getAverageCost());
            String name = quoteOpt.map(MarketPriceClientPort.StockQuote::name)
                    .orElse(h.getSymbol());
            BigDecimal totalQty = h.getTotalQuantity();
            BigDecimal marketValue = currentPrice.multiply(totalQty).setScale(4, RoundingMode.HALF_UP);
            BigDecimal costBasis = h.getAverageCost().multiply(totalQty).setScale(4, RoundingMode.HALF_UP);
            BigDecimal pnl = marketValue.subtract(costBasis).setScale(4, RoundingMode.HALF_UP);
            BigDecimal pnlPct = costBasis.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                    : pnl.multiply(BigDecimal.valueOf(100)).divide(costBasis, 4, RoundingMode.HALF_UP);

            views.add(new HoldingView(h.getSymbol(), name, h.getQuantity(), h.getLockedQuantity(),
                    totalQty, h.getAverageCost(), currentPrice, marketValue, costBasis, pnl, pnlPct));
            totalValue = totalValue.add(marketValue);
            totalCost = totalCost.add(costBasis);
        }

        BigDecimal totalPnL = totalValue.subtract(totalCost).setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalPnLPct = totalCost.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : totalPnL.multiply(BigDecimal.valueOf(100)).divide(totalCost, 4, RoundingMode.HALF_UP);

        return new PortfolioSummary(
                totalValue.setScale(4, RoundingMode.HALF_UP),
                totalCost.setScale(4, RoundingMode.HALF_UP),
                totalPnL,
                totalPnLPct,
                views
        );
    }

    @Override
    @Transactional
    public void handleOrderCreated(String eventId, UUID orderId, UUID userId, String symbol,
                                   String side, BigDecimal quantity) {
        if (!"SELL".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Holding holding = holdingRepository.findByUserIdAndSymbolForUpdate(userId, symbol)
                .orElseGet(() -> new Holding(userId, symbol, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, Instant.now()));
        try {
            holding.lockShares(quantity);
            holdingRepository.save(holding);
            outbox.enqueue("portfolio.shares-reserved", orderId.toString(), Map.of(
                    "eventId", UUID.randomUUID().toString(),
                    "orderId", orderId.toString(),
                    "userId", userId.toString(),
                    "symbol", symbol,
                    "quantity", quantity.setScale(4, RoundingMode.HALF_UP).toPlainString(),
                    "occurredAt", Instant.now().toString()
            ));
        } catch (IllegalStateException ex) {
            outbox.enqueue("portfolio.shares-reservation-failed", orderId.toString(), Map.of(
                    "eventId", UUID.randomUUID().toString(),
                    "orderId", orderId.toString(),
                    "userId", userId.toString(),
                    "symbol", symbol,
                    "reason", ex.getMessage(),
                    "occurredAt", Instant.now().toString()
            ));
        }
    }

    @Override
    @Transactional
    public void handleOrderMatched(String eventId, UUID orderId, UUID userId, String symbol,
                                   String side, BigDecimal quantity, BigDecimal price) {
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        Holding holding = holdingRepository.findByUserIdAndSymbolForUpdate(userId, symbol)
                .orElseGet(() -> new Holding(userId, symbol, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, Instant.now()));
        if ("BUY".equalsIgnoreCase(side)) {
            holding.addBoughtShares(quantity, price);
        } else {
            holding.settleSoldShares(quantity);
        }
        holdingRepository.save(holding);
    }

    @Override
    @Transactional
    public void handleOrderCancelled(String eventId, UUID orderId, UUID userId, String symbol,
                                     String side, BigDecimal quantity) {
        if (!"SELL".equalsIgnoreCase(side)) {
            return;
        }
        if (!outbox.markEventProcessed(eventId)) {
            return;
        }
        holdingRepository.findByUserIdAndSymbolForUpdate(userId, symbol).ifPresent(holding -> {
            holding.unlockShares(quantity);
            holdingRepository.save(holding);
        });
    }
}
