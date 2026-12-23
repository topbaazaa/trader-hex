import { useAuthStore } from './store';
import type {
  AuthResponse,
  ExchangeResponse,
  FxRate,
  HoldingItem,
  LedgerEntry,
  Order,
  PortfolioDashboardSummary,
  PortfolioHistoryItem,
  PortfolioSummary,
  PricePoint,
  Stock,
  StockCandle,
  StockQuote,
  Wallet,
} from './types';

export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
    message: string
  ) {
    super(message);
  }
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  authRequired = true
): Promise<T> {
  const { accessToken, clearSession } = useAuthStore.getState();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options.headers as Record<string, string>) || {}),
  };

  if (authRequired && accessToken) {
    headers.Authorization = `Bearer ${accessToken}`;
  }

  const res = await fetch(path, { ...options, headers });

  if (res.status === 401 && authRequired && !path.startsWith('/api/orders')) {
    clearSession();
  }

  if (res.status === 204) {
    return undefined as T;
  }

  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new ApiError(res.status, data.code || 'ERROR', data.message || `Request failed (${res.status})`);
  }
  return data as T;
}

export const api = {
  login: (email: string, password: string) =>
    request<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }, false),

  register: (email: string, password: string, fullName: string, tradingPin: string) =>
    request<AuthResponse>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({ email, password, fullName, tradingPin }),
    }, false),

  logout: () => request<void>('/api/auth/logout', { method: 'POST' }),

  listStocks: (query?: string) =>
    request<Stock[]>(`/api/market/stocks${query ? `?q=${encodeURIComponent(query)}` : ''}`, {}, false),

  getStock: (symbol: string) =>
    request<Stock>(`/api/market/stocks/${encodeURIComponent(symbol)}`, {}, false),

  getHistory: (symbol: string, timeframe: string) =>
    request<PricePoint[]>(
      `/api/market/stocks/${encodeURIComponent(symbol)}/history?timeframe=${timeframe}`,
      {},
      false
    ),

  getExternalQuote: (symbol: string) =>
    request<StockQuote>(`/api/market/stocks/${encodeURIComponent(symbol)}/quote`, {}, false),

  getCandles: (symbol: string, interval: string, range: string) =>
    request<StockCandle[]>(
      `/api/market/stocks/${encodeURIComponent(symbol)}/candles?interval=${encodeURIComponent(interval)}&range=${encodeURIComponent(range)}`,
      {},
      false
    ),

  getFxRate: (pair = 'USDTHB') =>
    request<FxRate>(`/api/market/fx/${encodeURIComponent(pair)}`, {}, false),

  getRankings: (type: 'gainers' | 'losers' | 'volume') =>
    request<Stock[]>(`/api/market/rankings?type=${type}&limit=10`, {}, false),

  getWatchlist: () => request<Stock[]>('/api/watchlist'),

  addWatchlist: (symbol: string) =>
    request<void>(`/api/watchlist/${encodeURIComponent(symbol)}`, { method: 'POST' }),

  removeWatchlist: (symbol: string) =>
    request<void>(`/api/watchlist/${encodeURIComponent(symbol)}`, { method: 'DELETE' }),

  getWallets: () => request<Wallet[]>('/api/wallets'),

  deposit: (currency: 'THB' | 'USD', amount: number, description?: string) =>
    request<Wallet>('/api/wallets/deposit', {
      method: 'POST',
      body: JSON.stringify({ currency, amount, description }),
    }),

  withdraw: (currency: 'THB' | 'USD', amount: number, description?: string) =>
    request<Wallet>('/api/wallets/withdraw', {
      method: 'POST',
      body: JSON.stringify({ currency, amount, description }),
    }),

  exchange: (fromCurrency: 'THB' | 'USD', toCurrency: 'THB' | 'USD', amount: number) =>
    request<ExchangeResponse>('/api/wallets/exchange', {
      method: 'POST',
      body: JSON.stringify({ fromCurrency, toCurrency, amount }),
    }),

  getLedger: () => request<LedgerEntry[]>('/api/wallets/ledger'),

  getPortfolio: () => request<PortfolioSummary>('/api/portfolio'),

  getPortfolioSummary: () => request<PortfolioDashboardSummary>('/api/portfolio/summary'),

  getPortfolioHoldings: (market: 'ALL' | 'SET' | 'US' = 'ALL') =>
    request<HoldingItem[]>(`/api/portfolio/holdings?market=${encodeURIComponent(market)}`),

  getPortfolioHistory: () => request<PortfolioHistoryItem[]>('/api/portfolio/history'),

  listOrders: () => request<Order[]>('/api/orders'),

  placeOrder: (payload: {
    symbol: string;
    side: 'BUY' | 'SELL';
    orderType: 'MARKET' | 'LIMIT';
    quantity?: number;
    amountUsd?: number;
    limitPrice?: number;
    tradingPin: string;
  }) =>
    request<Order>('/api/orders', {
      method: 'POST',
      headers: {
        'Idempotency-Key': crypto.randomUUID(),
      },
      body: JSON.stringify(payload),
    }),

  cancelOrder: (id: string) =>
    request<Order>(`/api/orders/${encodeURIComponent(id)}`, { method: 'DELETE' }),
};
