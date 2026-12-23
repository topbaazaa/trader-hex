package com.stockapp.market.adapter.out.external;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.market.application.port.out.ExternalMarketDataPort;
import com.stockapp.market.application.port.out.StockRepositoryPort;
import com.stockapp.market.domain.exception.MarketDomainException;
import com.stockapp.market.domain.model.FxRate;
import com.stockapp.market.domain.model.StockCandle;
import com.stockapp.market.domain.model.StockQuote;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Component
public class YahooFinanceMarketAdapter implements ExternalMarketDataPort {

    private static final Logger log = LoggerFactory.getLogger(YahooFinanceMarketAdapter.class);
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private static final Set<String> KNOWN_SET_FALLBACK = Set.of(
            "DELTA", "PTT", "ADVANC", "KBANK", "BBL", "KTB", "AOT", "GULF", "SCB", "TRUE",
            "CPALL", "BDMS", "PTTEP", "SCC", "CPN", "MINT", "BH", "EA", "IVL", "CRC"
    );

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final StockRepositoryPort stockRepository;

    public YahooFinanceMarketAdapter(
            @Value("${clients.yahoo-finance-url:https://query1.finance.yahoo.com}") String baseUrl,
            ObjectMapper objectMapper,
            StockRepositoryPort stockRepository) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        requestFactory.setReadTimeout((int) Duration.ofSeconds(10).toMillis());

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT)
                .defaultHeader(HttpHeaders.ACCEPT, "application/json")
                .defaultHeader(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9")
                .build();
        this.objectMapper = objectMapper;
        this.stockRepository = stockRepository;
    }

    /**
     * Resolves user-friendly ticker symbols to Yahoo Finance symbols:
     * - "SET" / "^SET" -> "^SET.BK"
     * - Symbols already carrying exchange suffix (".") or index prefix ("^") are passed through
     * - Symbols marked market='SET' in DB (or in fallback SET list) get ".BK" appended automatically
     */
    String resolveYahooSymbol(String rawSymbol) {
        String upper = rawSymbol.trim().toUpperCase(Locale.ROOT);
        if ("SET".equals(upper) || "^SET".equals(upper)) {
            return "^SET.BK";
        }
        if (upper.contains(".") || upper.startsWith("^")) {
            return upper;
        }
        boolean isSetInDb = stockRepository.findBySymbol(upper)
                .map(s -> s.isThaiMarket())
                .orElse(false);
        if (isSetInDb || KNOWN_SET_FALLBACK.contains(upper)) {
            return upper + ".BK";
        }
        return upper;
    }

    @Override
    public StockQuote fetchQuote(String symbol) {
        String normalized = symbol.trim().toUpperCase(Locale.ROOT);
        String yahooSymbol = resolveYahooSymbol(normalized);
        JsonNode result = callChartApi(yahooSymbol, "1d", "5d");
        JsonNode meta = result.path("meta");
        if (meta.isMissingNode()) {
            throw new MarketDomainException("EXTERNAL_MARKET_ERROR", "Yahoo Finance response missing quote metadata");
        }

        String currency = meta.path("currency").asText(yahooSymbol.endsWith(".BK") ? "THB" : "USD");
        BigDecimal lastPrice = readDecimal(meta, "regularMarketPrice");
        BigDecimal prevClose = meta.hasNonNull("previousClose")
                ? readDecimal(meta, "previousClose")
                : readDecimal(meta, "chartPreviousClose");

        // Fallback to last non-null close price if market is closed or regularMarketPrice is absent
        JsonNode quoteNode = result.path("indicators").path("quote").path(0);
        if (lastPrice.compareTo(BigDecimal.ZERO) <= 0) {
            JsonNode closes = quoteNode.path("close");
            if (closes.isArray()) {
                for (int i = closes.size() - 1; i >= 0; i--) {
                    BigDecimal val = safeDecimal(closes, i);
                    if (val != null && val.compareTo(BigDecimal.ZERO) > 0) {
                        lastPrice = val;
                        break;
                    }
                }
            }
        }
        if (prevClose.compareTo(BigDecimal.ZERO) <= 0) {
            prevClose = lastPrice;
        }

        return StockQuote.of(normalized, lastPrice, prevClose, currency);
    }

    @Override
    public List<StockCandle> fetchCandles(String symbol, String interval, String range) {
        String yahooSymbol = resolveYahooSymbol(symbol);
        JsonNode result = callChartApi(yahooSymbol, interval, range);
        JsonNode timestamps = result.path("timestamp");
        JsonNode quote = result.path("indicators").path("quote").path(0);

        if (!timestamps.isArray() || quote.isMissingNode()) {
            return List.of();
        }

        JsonNode opens = quote.path("open");
        JsonNode highs = quote.path("high");
        JsonNode lows = quote.path("low");
        JsonNode closes = quote.path("close");
        JsonNode volumes = quote.path("volume");

        // Filter out null/non-positive candles (common on SET holidays, weekends, and off-hours)
        Map<Long, StockCandle> ordered = new LinkedHashMap<>();
        int size = timestamps.size();
        for (int i = 0; i < size; i++) {
            JsonNode tsNode = timestamps.get(i);
            if (tsNode == null || tsNode.isNull()) continue;

            BigDecimal open = safeDecimal(opens, i);
            BigDecimal high = safeDecimal(highs, i);
            BigDecimal low = safeDecimal(lows, i);
            BigDecimal close = safeDecimal(closes, i);
            if (open == null || high == null || low == null || close == null) continue;
            if (open.compareTo(BigDecimal.ZERO) <= 0
                    || high.compareTo(BigDecimal.ZERO) <= 0
                    || low.compareTo(BigDecimal.ZERO) <= 0
                    || close.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            // Guarantee valid OHLC envelope so lightweight-charts never throws
            BigDecimal safeHigh = high.max(open).max(close);
            BigDecimal safeLow = low.min(open).min(close);
            long ts = tsNode.asLong();
            long volume = safeLong(volumes, i);

            ordered.put(ts, new StockCandle(ts, open, safeHigh, safeLow, close, volume));
        }

        List<StockCandle> candles = new ArrayList<>(ordered.values());
        candles.sort(Comparator.comparingLong(StockCandle::time));
        return candles;
    }

    @Override
    public FxRate fetchFxRate(String pair) {
        String normalizedPair = (pair == null || pair.isBlank()) ? "USDTHB" : pair.trim().toUpperCase(Locale.ROOT);
        String yahooSymbol = "USDTHB".equals(normalizedPair) ? "THB=X" : normalizedPair + "=X";
        JsonNode result = callChartApi(yahooSymbol, "1d", "5d");
        JsonNode meta = result.path("meta");
        if (meta.isMissingNode()) {
            throw new MarketDomainException("EXTERNAL_MARKET_ERROR", "Yahoo Finance FX response missing metadata");
        }
        BigDecimal rate = readDecimal(meta, "regularMarketPrice");
        BigDecimal prevClose = meta.hasNonNull("previousClose")
                ? readDecimal(meta, "previousClose")
                : readDecimal(meta, "chartPreviousClose");
        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            JsonNode closes = result.path("indicators").path("quote").path(0).path("close");
            if (closes.isArray()) {
                for (int i = closes.size() - 1; i >= 0; i--) {
                    BigDecimal val = safeDecimal(closes, i);
                    if (val != null && val.compareTo(BigDecimal.ZERO) > 0) {
                        rate = val;
                        break;
                    }
                }
            }
        }
        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new MarketDomainException("EXTERNAL_MARKET_ERROR", "Unable to resolve live FX rate for " + normalizedPair);
        }
        return new FxRate(normalizedPair, rate, prevClose.compareTo(BigDecimal.ZERO) > 0 ? prevClose : rate, Instant.now());
    }

    private JsonNode callChartApi(String yahooSymbol, String interval, String range) {
        try {
            String raw = restClient.get()
                    .uri("/v8/finance/chart/{symbol}?interval={interval}&range={range}", yahooSymbol, interval, range)
                    .retrieve()
                    .body(String.class);

            if (raw == null || raw.isBlank()) {
                throw new MarketDomainException("EXTERNAL_MARKET_ERROR", "Empty response from Yahoo Finance for " + yahooSymbol);
            }

            JsonNode root = objectMapper.readTree(raw);
            JsonNode errorNode = root.path("chart").path("error");
            if (!errorNode.isMissingNode() && !errorNode.isNull()) {
                String code = errorNode.path("code").asText("ERROR");
                String desc = errorNode.path("description").asText("Symbol not found on Yahoo Finance");
                if ("Not Found".equalsIgnoreCase(code)) {
                    throw new MarketDomainException("EXTERNAL_SYMBOL_NOT_FOUND", desc);
                }
                throw new MarketDomainException("EXTERNAL_MARKET_ERROR", desc);
            }

            JsonNode resultNode = root.path("chart").path("result").path(0);
            if (resultNode.isMissingNode() || resultNode.isNull()) {
                throw new MarketDomainException("EXTERNAL_SYMBOL_NOT_FOUND", "No chart data found for symbol: " + yahooSymbol);
            }
            return resultNode;
        } catch (MarketDomainException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            log.warn("Yahoo Finance HTTP error {} for {}: {}", ex.getStatusCode(), yahooSymbol, ex.getMessage());
            if (ex.getStatusCode().value() == 404) {
                throw new MarketDomainException("EXTERNAL_SYMBOL_NOT_FOUND", "Symbol not found: " + yahooSymbol);
            }
            if (ex.getStatusCode().value() == 429) {
                throw new MarketDomainException("EXTERNAL_RATE_LIMITED", "Yahoo Finance rate limit exceeded, please try again shortly");
            }
            throw new MarketDomainException("EXTERNAL_MARKET_ERROR", "External market data provider returned HTTP " + ex.getStatusCode().value());
        } catch (Exception ex) {
            log.error("Failed calling Yahoo Finance Chart API for {} (interval={}, range={})", yahooSymbol, interval, range, ex);
            throw new MarketDomainException("EXTERNAL_MARKET_ERROR", "Unable to fetch market data from Yahoo Finance: " + ex.getMessage());
        }
    }

    private BigDecimal readDecimal(JsonNode parent, String field) {
        JsonNode node = parent.path(field);
        if (node.isMissingNode() || node.isNull()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(node.asText("0"));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private BigDecimal safeDecimal(JsonNode array, int idx) {
        if (!array.isArray() || idx >= array.size() || array.get(idx) == null || array.get(idx).isNull()) {
            return null;
        }
        String text = array.get(idx).asText();
        if (text == null || text.isBlank() || "null".equalsIgnoreCase(text) || "NaN".equalsIgnoreCase(text)) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private long safeLong(JsonNode array, int idx) {
        if (!array.isArray() || idx >= array.size() || array.get(idx) == null || array.get(idx).isNull()) {
            return 0L;
        }
        return Math.max(0L, array.get(idx).asLong(0L));
    }
}
