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
  market?: string;
  currency: string;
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

export interface PricePoint {
  time: string;
  open: number;
  high: number;
  low: number;
  close: number;
  volume: number;
}

export interface Wallet {
  userId: string;
  availableBalance: number;
  lockedBalance: number;
  totalBalance: number;
  currency: string;
  updatedAt: string;
}

export interface LedgerEntry {
  id: string;
  entryType: string;
  direction: 'CREDIT' | 'DEBIT';
  amount: number;
  balanceBefore: number;
  balanceAfter: number;
  referenceId: string;
  description: string;
  createdAt: string;
}

export interface Holding {
  symbol: string;
  name: string;
  quantity: number;
  lockedQuantity: number;
  totalQuantity: number;
  averageCost: number;
  currentPrice: number;
  marketValue: number;
  costBasis: number;
  unrealizedPnL: number;
  unrealizedPnLPercent: number;
}

export interface PortfolioSummary {
  totalMarketValue: number;
  totalCostBasis: number;
  totalUnrealizedPnL: number;
  totalUnrealizedPnLPercent: number;
  holdings: Holding[];
}

export interface Order {
  id: string;
  symbol: string;
  side: 'BUY' | 'SELL';
  orderType: 'MARKET' | 'LIMIT';
  quantity: number;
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
