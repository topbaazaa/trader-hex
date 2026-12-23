package com.stockapp.order.adapter.in.scheduler;

import com.stockapp.order.application.port.in.OrderUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class LimitOrderMatchingScheduler {

    private static final Logger log = LoggerFactory.getLogger(LimitOrderMatchingScheduler.class);
    private final OrderUseCase orderUseCase;

    public LimitOrderMatchingScheduler(OrderUseCase orderUseCase) {
        this.orderUseCase = orderUseCase;
    }

    @Scheduled(fixedDelayString = "${trading.limit-matcher.interval-ms:5000}", initialDelay = 10000)
    public void matchOpenLimitOrders() {
        List<UUID> openOrderIds = orderUseCase.findOpenLimitOrderIds();
        if (openOrderIds.isEmpty()) {
            return;
        }
        int matchedCount = 0;
        for (UUID orderId : openOrderIds) {
            try {
                if (orderUseCase.tryMatchLimitOrder(orderId)) {
                    matchedCount++;
                }
            } catch (OptimisticLockingFailureException ex) {
                log.debug("Skipped concurrent state update for limit order {}", orderId);
            } catch (Exception ex) {
                log.warn("Failed matching limit order {}: {}", orderId, ex.getMessage());
            }
        }
        if (matchedCount > 0) {
            log.info("LimitOrderMatchingScheduler matched {} order(s) out of {} open", matchedCount, openOrderIds.size());
        }
    }
}
