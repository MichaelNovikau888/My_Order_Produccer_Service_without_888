package com.example.AsinchronOrder.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@Getter
public class MetricsService {

    private final Counter totalOrdersCounter;
    private final Counter validatedOrdersCounter;
    private final Counter enrichedOrdersCounter;
    private final Counter processedOrdersCounter;
    private final Counter completedOrdersCounter;
    private final Counter failedOrdersCounter;
    private final Counter rateLimitedOrdersCounter;
    private final Timer processingTimer;

    private final AtomicLong totalOrders = new AtomicLong(0);
    private final AtomicLong validatedOrders = new AtomicLong(0);
    private final AtomicLong enrichedOrders = new AtomicLong(0);
    private final AtomicLong processedOrders = new AtomicLong(0);
    private final AtomicLong completedOrders = new AtomicLong(0);
    private final AtomicLong failedOrders = new AtomicLong(0);
    private final AtomicLong rateLimitedOrders = new AtomicLong(0);
    private final AtomicLong totalProcessingTimeMs = new AtomicLong(0);

    public MetricsService(MeterRegistry meterRegistry) {
        // Создание счётчиков для Prometheus
        this.totalOrdersCounter = Counter.builder("orders.total")
                .description("Total number of orders received")
                .register(meterRegistry);

        this.validatedOrdersCounter = Counter.builder("orders.validated")
                .description("Number of validated orders")
                .register(meterRegistry);

        this.enrichedOrdersCounter = Counter.builder("orders.enriched")
                .description("Number of enriched orders")
                .register(meterRegistry);

        this.processedOrdersCounter = Counter.builder("orders.processed")
                .description("Number of processed orders")
                .register(meterRegistry);

        this.completedOrdersCounter = Counter.builder("orders.completed")
                .description("Number of completed orders")
                .register(meterRegistry);

        this.failedOrdersCounter = Counter.builder("orders.failed")
                .description("Number of failed orders")
                .register(meterRegistry);

        this.rateLimitedOrdersCounter = Counter.builder("orders.rate_limited")
                .description("Number of rate limited orders")
                .register(meterRegistry);

        this.processingTimer = Timer.builder("orders.processing.time")
                .description("Order processing time")
                .register(meterRegistry);
    }

    public void incrementTotalOrders() {
        totalOrdersCounter.increment();
        totalOrders.incrementAndGet();
    }

    public void incrementValidatedOrders() {
        validatedOrdersCounter.increment();
        validatedOrders.incrementAndGet();
    }

    public void incrementEnrichedOrders() {
        enrichedOrdersCounter.increment();
        enrichedOrders.incrementAndGet();
    }

    public void incrementProcessedOrders() {
        processedOrdersCounter.increment();
        processedOrders.incrementAndGet();
    }

    public void incrementCompletedOrders() {
        completedOrdersCounter.increment();
        completedOrders.incrementAndGet();
    }

    public void incrementFailedOrders() {
        failedOrdersCounter.increment();
        failedOrders.incrementAndGet();
    }

    public void incrementRateLimitedOrders() {
        rateLimitedOrdersCounter.increment();
        rateLimitedOrders.incrementAndGet();
    }

    public void recordProcessingTime(long timeMs) {
        processingTimer.record(timeMs, TimeUnit.MILLISECONDS);
        totalProcessingTimeMs.addAndGet(timeMs);
    }

    public OrderMetricsSnapshot getMetricsSnapshot() {
        long total = totalOrders.get();
        long completed = completedOrders.get();
        long avgProcessingTime = completed > 0 
            ? totalProcessingTimeMs.get() / completed 
            : 0;

        return OrderMetricsSnapshot.builder()
                .totalOrders(total)
                .validatedOrders(validatedOrders.get())
                .enrichedOrders(enrichedOrders.get())
                .processedOrders(processedOrders.get())
                .completedOrders(completed)
                .failedOrders(failedOrders.get())
                .rateLimitedOrders(rateLimitedOrders.get())
                .successRate(total > 0 ? (completed * 100.0 / total) : 0)
                .averageProcessingTimeMs(avgProcessingTime)
                .build();
    }

    public void reset() {
        totalOrders.set(0);
        validatedOrders.set(0);
        enrichedOrders.set(0);
        processedOrders.set(0);
        completedOrders.set(0);
        failedOrders.set(0);
        rateLimitedOrders.set(0);
        totalProcessingTimeMs.set(0);
        log.info("🔄 Метрики сброшены");
    }

    @lombok.Data
    @lombok.Builder
    public static class OrderMetricsSnapshot {
        private long totalOrders;
        private long validatedOrders;
        private long enrichedOrders;
        private long processedOrders;
        private long completedOrders;
        private long failedOrders;
        private long rateLimitedOrders;
        private double successRate;
        private long averageProcessingTimeMs;
    }
}