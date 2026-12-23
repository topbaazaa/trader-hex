export interface User {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
  hasTradingPin: boolean;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
  user: User;
}

export interface Stock {
  symbol: string;
  name: string;
  sector: string;
  assetType: string;
  market?: 'SET' | 'US' | string;
  currency: 'THB' | 'USD' | string;
  price: number;
  previousClose: number;
  changeAmount: number;
  changePercent: number;
  volume: number;
  status: 'ACTIVE' | 'HALT' | 'XD' | 'CASH_BALANCE' | string;
  tradingStatus?: string;
  cashBalanceOnly?: boolean;
  activeSigns?: string[];
  updatedAt: string;
}

export interface StockQuote {
  symbol: string;
  lastPrice: number;
  prevClose: number;
  change: number;
  changePercent: number;
  currency: string;
}

export interface StockCandle {
  time: number;
  open: number;
  high: number;
  low: number;
  close: number;
  volume: number;
}

export interface FxRate {
  pair: string;
  rate: number;
  prevClose: number;
  updatedAt: string;
}

export interface PricePoint {
  time: string;
  open: number;
  high: number;
  low: number;
  close: number;
  volume: number;
}

export interface Wallet {
  id?: string;
  userId: string;
  availableBalance: number;
  lockedBalance: number;
  totalBalance: number;
  currency: 'THB' | 'USD';
  updatedAt: string;
}

export interface ExchangeResponse {
  fromCurrency: 'THB' | 'USD';
  toCurrency: 'THB' | 'USD';
  debitedAmount: number;
  creditedAmount: number;
  fxRate: number;
  sourceWallet: Wallet;
  targetWallet: Wallet;
}

export interface LedgerEntry {
  id: string;
  entryType: string;
  currency: 'THB' | 'USD';
  direction: 'CREDIT' | 'DEBIT';
  amount: number;
  balanceBefore: number;
  balanceAfter: number;
  fxRate: number | null;
  referenceId: string;
  description: string;
  createdAt: string;
}

export interface Holding {
  symbol: string;
  name: string;
  market: 'SET' | 'US';
  currency: 'THB' | 'USD';
  quantity: number;
  lockedQuantity: number;
  totalQuantity: number;
  averageCost: number;
  currentPrice: number;
  marketValue: number;
  costBasis: number;
  unrealizedPnL: number;
  unrealizedPnLPercent: number;
  realizedPnL: number;
  activeSigns?: string[];
}

export interface HoldingItem {
  symbol: string;
  name: string;
  market: 'SET' | 'US';
  currency: 'THB' | 'USD';
  quantity: number;
  lockedQuantity: number;
  totalQuantity: number;
  avgCost: number;
  currentPrice: number;
  marketValue: number;
  costBasis: number;
  unrealizedPnl: number;
  unrealizedPnlPercent: number;
  realizedPnl: number;
  activeSigns: string[];
}

export interface AssetAllocation {
  setStocksThb: number;
  usStocksThb: number;
  thbCashThb: number;
  usdCashThb: number;
  setStocksPercent: number;
  usStocksPercent: number;
  thbCashPercent: number;
  usdCashPercent: number;
}

export interface PortfolioDashboardSummary {
  totalNetWorthThb: number;
  totalInvestedThb: number;
  totalUnrealizedPnlThb: number;
  totalUnrealizedPnlPercent: number;
  totalRealizedPnlThb: number;
  thbCashAvailable: number;
  thbCashLocked: number;
  usdCashAvailable: number;
  usdCashLocked: number;
  usdThbRate: number;
  thbSummary: MarketBucketSummary;
  usdSummary: MarketBucketSummary;
  assetAllocation: AssetAllocation;
}

export interface PortfolioHistoryItem {
  id: string;
  eventType: 'BUY' | 'SELL' | 'DIVIDEND' | 'SPLIT' | string;
  symbol: string;
  market: 'SET' | 'US';
  currency: 'THB' | 'USD';
  quantity: number;
  price: number;
  feeAmount: number;
  realizedPnl: number | null;
  referenceId: string;
  description: string;
  occurredAt: string;
}

export interface MarketBucketSummary {
  market: 'SET' | 'US';
  currency: 'THB' | 'USD';
  marketValue: number;
  costBasis: number;
  unrealizedPnL: number;
  unrealizedPnLPercent: number;
  realizedPnL: number;
}

export interface PortfolioSummary {
  totalMarketValue: number;
  totalCostBasis: number;
  totalUnrealizedPnL: number;
  totalUnrealizedPnLPercent: number;
  usdThbRate: number;
  thbSummary: MarketBucketSummary;
  usdSummary: MarketBucketSummary;
  holdings: Holding[];
}

export interface Order {
  id: string;
  symbol: string;
  market: 'SET' | 'US';
  currency: 'THB' | 'USD';
  requestedAmount: number | null;
  side: 'BUY' | 'SELL';
  orderType: 'MARKET' | 'LIMIT';
  quantity: number;
  filledQuantity: number;
  limitPrice: number | null;
  estimatedPrice: number;
  executedPrice: number | null;
  feeAmount: number;
  totalAmount: number;
  status: 'PENDING' | 'OPEN' | 'MATCHED' | 'REJECTED' | 'CANCELLED';
  rejectReason: string | null;
  createdAt: string;
  updatedAt: string;
}
