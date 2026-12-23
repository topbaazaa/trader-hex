import React, { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  ArrowDownToLine,
  ArrowLeftRight,
  Eye,
  EyeOff,
  RefreshCw,
  TrendingDown,
  TrendingUp,
} from 'lucide-react';
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts';
import { api } from '../api';
import { formatMoney, formatPct, statusBadgeStyle } from '../format';
import { useThemeStore } from '../store';
import type { HoldingItem, Order, Stock } from '../types';
import { CancelOrderModal } from './CancelOrderModal';

interface PortfolioPageProps {
  orders: Order[];
  watchlist: Stock[];
  currentPriceMap: Record<string, number>;
  usdThbFallback: number;
  onSelectSymbol: (symbol: string) => void;
  onTradeSymbol: (symbol: string, side: 'BUY' | 'SELL') => void;
  onOpenCash: (mode: 'deposit' | 'withdraw', currency: 'THB' | 'USD') => void;
  onOpenWallet: () => void;
  onOpenMarkets: () => void;
  onCancelOrder: (id: string) => Promise<void>;
  renderWatchlistRow: (stock: Stock) => React.ReactNode;
}

const HIDE_KEY = 'hexatrade_hide_balances';
const MASK = '••••••••';

const ALLOC_COLORS = {
  SET: '#00C805',
  US: '#38BDF8',
  THB: '#F59E0B',
  USD: '#A78BFA',
};

function formatShares(qty: number, market: 'SET' | 'US'): string {
  const num = Number(qty ?? 0);
  if (market === 'SET') {
    return Math.floor(num).toLocaleString('en-US');
  }
  const fixed = num.toFixed(8).replace(/0+$/, '');
  const parts = fixed.split('.');
  if (!parts[1]) return `${parts[0]}.0000`;
  if (parts[1].length < 4) return num.toFixed(4);
  return fixed;
}

function signBadgeClass(sign: string): string {
  if (sign === 'H' || sign === 'SP' || sign === 'P' || sign === 'NC') {
    return statusBadgeStyle('HALT');
  }
  if (sign === 'XD' || sign === 'XR' || sign === 'XW' || sign === 'XM' || sign === 'XA') {
    return statusBadgeStyle('XD');
  }
  return statusBadgeStyle('CASH_BALANCE');
}

export const PortfolioPage: React.FC<PortfolioPageProps> = ({
  orders,
  watchlist,
  currentPriceMap,
  usdThbFallback,
  onSelectSymbol,
  onTradeSymbol,
  onOpenCash,
  onOpenWallet,
  onOpenMarkets,
  onCancelOrder,
  renderWatchlistRow,
}) => {
  const [hidden, setHidden] = useState<boolean>(() => {
    try {
      return localStorage.getItem(HIDE_KEY) === '1';
    } catch {
      return false;
    }
  });
  const [marketFilter, setMarketFilter] = useState<'ALL' | 'SET' | 'US'>('ALL');
  const [activityTab, setActivityTab] = useState<'open' | 'history'>('open');
  const [cancelTarget, setCancelTarget] = useState<Order | null>(null);
  const theme = useThemeStore((s) => s.theme);
  const isDark = theme === 'dark';

  const toggleHidden = () => {
    setHidden((prev) => {
      const next = !prev;
      try {
        localStorage.setItem(HIDE_KEY, next ? '1' : '0');
      } catch {
        // ignore storage errors
      }
      return next;
    });
  };

  const summaryQ = useQuery({
    queryKey: ['portfolio-summary'],
    queryFn: api.getPortfolioSummary,
    refetchInterval: 10_000,
    staleTime: 5_000,
  });

  const holdingsQ = useQuery({
    queryKey: ['portfolio-holdings', marketFilter],
    queryFn: () => api.getPortfolioHoldings(marketFilter),
    refetchInterval: 10_000,
    staleTime: 5_000,
  });

  const historyQ = useQuery({
    queryKey: ['portfolio-history'],
    queryFn: api.getPortfolioHistory,
    refetchInterval: 15_000,
    staleTime: 5_000,
  });

  const summary = summaryQ.data;
  const holdings: HoldingItem[] = holdingsQ.data ?? [];
  const historyItems = historyQ.data ?? [];
  const openOrders = useMemo(
    () => orders.filter((o) => o.status === 'OPEN' || o.status === 'PENDING'),
    [orders]
  );

  const usdThbRate = Number(summary?.usdThbRate ?? usdThbFallback ?? 34);
  const netWorth = Number(summary?.totalNetWorthThb ?? 0);
  const invested = Number(summary?.totalInvestedThb ?? 0);
  const unrealizedPnl = Number(summary?.totalUnrealizedPnlThb ?? 0);
  const unrealizedPct = Number(summary?.totalUnrealizedPnlPercent ?? 0);
  const realizedPnl = Number(summary?.totalRealizedPnlThb ?? 0);
  const isUnrealizedPos = unrealizedPnl >= 0;
  const isRealizedPos = realizedPnl >= 0;

  const alloc = summary?.assetAllocation;
  const stockAlloc = useMemo(() => {
    const setThb = Number(alloc?.setStocksThb ?? 0);
    const usThb = Number(alloc?.usStocksThb ?? 0);
    const totalStocksThb = setThb + usThb;
    const setPct = totalStocksThb > 0 ? (setThb / totalStocksThb) * 100 : 0;
    const usPct = totalStocksThb > 0 ? (usThb / totalStocksThb) * 100 : 0;
    return [
      { name: 'Thai Stocks (SET)', value: setThb, pct: setPct, color: ALLOC_COLORS.SET },
      { name: 'US Stocks (US)', value: usThb, pct: usPct, color: ALLOC_COLORS.US },
    ];
  }, [alloc]);
  const chartData = useMemo(
    () => stockAlloc.filter((d) => d.value > 0),
    [stockAlloc]
  );

  const handleManualRefresh = () => {
    summaryQ.refetch();
    holdingsQ.refetch();
    historyQ.refetch();
  };

  const moneyOrMask = (val: number, currency: 'THB' | 'USD') =>
    hidden ? MASK : formatMoney(val, currency);

  return (
    <div className="space-y-6">
      {/* ZONE 1: HERO SUMMARY CARD */}
      <section className="rounded-3xl bg-gradient-to-br from-bg-card via-bg-card to-gain/10 border border-line p-5 md:p-6 shadow-sm">
        <div className="flex items-center justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-2 text-xs text-ink-secondary">
            <span>Total Net Worth (มูลค่ารวมสุทธิ THB)</span>
            <button
              type="button"
              onClick={toggleHidden}
              aria-label={hidden ? 'Show balances' : 'Hide balances'}
              title={hidden ? 'แสดงยอดเงิน' : 'ซ่อนยอดเงิน'}
              className="p-1.5 rounded-full bg-bg-primary/70 border border-line hover:text-ink-primary transition"
            >
              {hidden ? <EyeOff className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
            </button>
          </div>

          <div className="flex items-center gap-2">
            <span className="px-2.5 py-1 rounded-full bg-bg-primary/80 border border-line text-[11px] font-semibold tabular text-ink-secondary">
              1 USD = {usdThbRate.toFixed(4)} THB
            </span>
            <button
              type="button"
              onClick={handleManualRefresh}
              title="Refresh live prices"
              className="p-1.5 rounded-full bg-bg-primary/80 border border-line text-ink-secondary hover:text-gain transition"
            >
              <RefreshCw
                className={`w-3.5 h-3.5 ${
                  summaryQ.isFetching || holdingsQ.isFetching ? 'animate-spin text-gain' : ''
                }`}
              />
            </button>
          </div>
        </div>

        <div className="text-3xl md:text-4xl lg:text-5xl font-bold tracking-tight tabular mt-2">
          {summaryQ.isLoading ? '—' : moneyOrMask(netWorth, 'THB')}
        </div>

        <div className="flex flex-wrap items-center gap-2.5 mt-4">
          <span
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-bold tabular ${
              isUnrealizedPos ? 'bg-gain/15 text-gain border border-gain/25' : 'bg-loss/15 text-loss border border-loss/25'
            }`}
          >
            {isUnrealizedPos ? <TrendingUp className="w-3.5 h-3.5" /> : <TrendingDown className="w-3.5 h-3.5" />}
            Unrealized P&amp;L:{' '}
            {hidden ? MASK : `${unrealizedPnl >= 0 ? '+' : ''}${formatMoney(unrealizedPnl, 'THB')}`} (
            {hidden ? '••%' : formatPct(unrealizedPct)})
          </span>

          <span
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-bold tabular border ${
              isRealizedPos
                ? 'bg-bg-primary/70 border-gain/25 text-gain'
                : 'bg-bg-primary/70 border-loss/25 text-loss'
            }`}
          >
            Realized P&amp;L:{' '}
            {hidden ? MASK : `${realizedPnl >= 0 ? '+' : ''}${formatMoney(realizedPnl, 'THB')}`}
          </span>

          <span className="inline-flex items-center px-3 py-1.5 rounded-full text-xs bg-bg-primary/70 border border-line text-ink-secondary tabular">
            Invested: <strong className="ml-1 text-ink-primary">{moneyOrMask(invested, 'THB')}</strong>
          </span>
        </div>

        <div className="grid grid-cols-2 md:grid-cols-4 gap-3 mt-5 pt-4 border-t border-line/60 text-xs">
          <div>
            <div className="text-ink-secondary">🇹🇭 SET Stocks</div>
            <div className="font-bold text-sm tabular mt-0.5">
              {moneyOrMask(Number(summary?.thbSummary?.marketValue ?? 0), 'THB')}
            </div>
          </div>
          <div>
            <div className="text-ink-secondary">🇺🇸 US Stocks</div>
            <div className="font-bold text-sm tabular mt-0.5">
              {moneyOrMask(Number(summary?.usdSummary?.marketValue ?? 0), 'USD')}
            </div>
          </div>
          <div>
            <div className="text-ink-secondary">SET Unrealized</div>
            <div
              className={`font-bold text-sm tabular mt-0.5 ${
                Number(summary?.thbSummary?.unrealizedPnL ?? 0) >= 0 ? 'text-gain' : 'text-loss'
              }`}
            >
              {hidden
                ? MASK
                : formatMoney(Number(summary?.thbSummary?.unrealizedPnL ?? 0), 'THB')}
            </div>
          </div>
          <div>
            <div className="text-ink-secondary">US Unrealized</div>
            <div
              className={`font-bold text-sm tabular mt-0.5 ${
                Number(summary?.usdSummary?.unrealizedPnL ?? 0) >= 0 ? 'text-gain' : 'text-loss'
              }`}
            >
              {hidden
                ? MASK
                : formatMoney(Number(summary?.usdSummary?.unrealizedPnL ?? 0), 'USD')}
            </div>
          </div>
        </div>
      </section>

      {/* ZONE 2: ASSET ALLOCATION DONUT & WALLET QUICK BAR */}
      <section className="grid grid-cols-1 lg:grid-cols-5 gap-4">
        {/* Donut Chart */}
        <div className="lg:col-span-3 rounded-3xl bg-bg-card border border-line p-5">
          <div className="flex items-center justify-between mb-3">
            <div>
              <h2 className="text-sm font-bold">Asset Allocation</h2>
              <p className="text-[11px] text-ink-secondary">
                สัดส่วนหุ้นไทยและหุ้นสหรัฐฯ แปลงเป็นเงินบาท (THB)
              </p>
            </div>
            <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-bg-elevated border border-line text-ink-secondary">
              Auto 10s
            </span>
          </div>

          {chartData.length === 0 ? (
            <div className="h-48 flex items-center justify-center text-xs text-ink-secondary">
              No assets in portfolio yet.
            </div>
          ) : (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-center">
              <div className="h-48 w-full min-w-0">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={chartData}
                      dataKey="value"
                      nameKey="name"
                      cx="50%"
                      cy="50%"
                      innerRadius={52}
                      outerRadius={78}
                      paddingAngle={2}
                      stroke="none"
                    >
                      {chartData.map((entry) => (
                        <Cell key={entry.name} fill={entry.color} />
                      ))}
                    </Pie>
                    <Tooltip
                      formatter={(value: any) => [
                        hidden ? MASK : formatMoney(Number(value), 'THB'),
                        'Value',
                      ]}
                      contentStyle={{
                        backgroundColor: isDark ? '#161B22' : '#FFFFFF',
                        borderColor: isDark ? '#2A3441' : '#DDE3EC',
                        borderRadius: '12px',
                        fontSize: '12px',
                        color: isDark ? '#E6EDF3' : '#0F172A',
                      }}
                    />
                  </PieChart>
                </ResponsiveContainer>
              </div>

              <div className="space-y-3 text-xs">
                {stockAlloc.map((row) => (
                  <div key={row.name} className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 min-w-0">
                      <span
                        className="w-2.5 h-2.5 rounded-full shrink-0"
                        style={{ backgroundColor: row.color }}
                      />
                      <span className="text-ink-secondary truncate">{row.name}</span>
                    </div>
                    <div className="text-right tabular shrink-0">
                      <div className="font-bold">{Number(row.pct).toFixed(1)}%</div>
                      <div className="text-[10px] text-ink-muted">
                        {hidden ? MASK : formatMoney(Number(row.value), 'THB')}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        {/* Wallet Quick Bar */}
        <div className="lg:col-span-2 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-1 gap-3">
          {/* THB Wallet Card */}
          <div className="rounded-3xl bg-bg-card border border-line p-4 flex flex-col justify-between gap-3">
            <div className="flex items-start justify-between gap-2">
              <div>
                <div className="text-xs text-ink-secondary">🇹🇭 THB Wallet</div>
                <div className="text-xl font-bold tabular mt-0.5">
                  {moneyOrMask(Number(summary?.thbCashAvailable ?? 0), 'THB')}
                </div>
                <div className="text-[11px] text-ink-muted tabular">
                  Locked: {moneyOrMask(Number(summary?.thbCashLocked ?? 0), 'THB')}
                </div>
              </div>
              <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-gain/15 text-gain border border-gain/25">
                SET
              </span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => onOpenCash('deposit', 'THB')}
                className="flex items-center justify-center gap-1.5 py-2 rounded-xl bg-gain/15 border border-gain/25 text-gain text-xs font-bold hover:bg-gain/20 transition"
              >
                <ArrowDownToLine className="w-3.5 h-3.5" /> Deposit
              </button>
              <button
                type="button"
                onClick={onOpenWallet}
                className="flex items-center justify-center gap-1.5 py-2 rounded-xl bg-accent/15 border border-accent/25 text-accent text-xs font-bold hover:bg-accent/20 transition"
              >
                <ArrowLeftRight className="w-3.5 h-3.5" /> Exchange
              </button>
            </div>
          </div>

          {/* USD Wallet Card */}
          <div className="rounded-3xl bg-bg-card border border-line p-4 flex flex-col justify-between gap-3">
            <div className="flex items-start justify-between gap-2">
              <div>
                <div className="text-xs text-ink-secondary">🇺🇸 USD Wallet</div>
                <div className="text-xl font-bold tabular mt-0.5">
                  {moneyOrMask(Number(summary?.usdCashAvailable ?? 0), 'USD')}
                </div>
                <div className="text-[11px] text-ink-muted tabular">
                  Locked: {moneyOrMask(Number(summary?.usdCashLocked ?? 0), 'USD')}
                </div>
              </div>
              <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-accent/15 text-accent border border-accent/25">
                US
              </span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => onOpenCash('deposit', 'USD')}
                className="flex items-center justify-center gap-1.5 py-2 rounded-xl bg-gain/15 border border-gain/25 text-gain text-xs font-bold hover:bg-gain/20 transition"
              >
                <ArrowDownToLine className="w-3.5 h-3.5" /> Deposit
              </button>
              <button
                type="button"
                onClick={onOpenWallet}
                className="flex items-center justify-center gap-1.5 py-2 rounded-xl bg-accent/15 border border-accent/25 text-accent text-xs font-bold hover:bg-accent/20 transition"
              >
                <ArrowLeftRight className="w-3.5 h-3.5" /> Exchange
              </button>
            </div>
          </div>
        </div>
      </section>

      {/* ZONE 3: HOLDINGS TABLE / CARD LIST */}
      <section className="space-y-3">
        <div className="flex items-center justify-between flex-wrap gap-3">
          <h2 className="text-sm font-bold">My Holdings</h2>
          <div className="inline-flex bg-bg-card p-1 rounded-2xl border border-line">
            {([
              ['ALL', 'All'],
              ['SET', '🇹🇭 Thai Stocks (SET)'],
              ['US', '🇺🇸 US Stocks (US)'],
            ] as const).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setMarketFilter(key)}
                className={`px-3.5 py-1.5 rounded-xl text-xs font-bold transition ${
                  marketFilter === key
                    ? key === 'US'
                      ? 'bg-bg-elevated text-accent'
                      : 'bg-bg-elevated text-gain'
                    : 'text-ink-secondary hover:text-ink-primary'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <div className="bg-bg-card border border-line rounded-3xl overflow-hidden">
          {holdings.length === 0 ? (
            <div className="p-8 text-center text-xs text-ink-secondary space-y-2">
              <p>No holdings in this market filter yet.</p>
              <button
                type="button"
                onClick={onOpenMarkets}
                className="text-gain font-bold hover:underline"
              >
                Explore Markets to trade →
              </button>
            </div>
          ) : (
            <>
              {/* Desktop / Tablet Table */}
              <div className="hidden md:block overflow-x-auto">
                <table className="w-full text-xs">
                  <thead>
                    <tr className="text-[11px] text-ink-secondary border-b border-line bg-bg-primary/40">
                      <th className="text-left py-3 px-4 font-semibold">Symbol</th>
                      <th className="text-right py-3 px-3 font-semibold">Qty (Locked)</th>
                      <th className="text-right py-3 px-3 font-semibold">Avg Cost</th>
                      <th className="text-right py-3 px-3 font-semibold">Price</th>
                      <th className="text-right py-3 px-3 font-semibold">Market Value</th>
                      <th className="text-right py-3 px-3 font-semibold">Unrealized P&amp;L</th>
                      <th className="text-right py-3 px-4 font-semibold">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line/60">
                    {holdings.map((h) => {
                      const pos = Number(h.unrealizedPnl) >= 0;
                      return (
                        <tr key={h.symbol} className="hover:bg-bg-elevated/40 transition">
                          <td className="py-3.5 px-4">
                            <button
                              type="button"
                              onClick={() => onSelectSymbol(h.symbol)}
                              className="text-left group"
                            >
                              <div className="flex items-center gap-1.5 flex-wrap">
                                <span className="font-bold text-sm group-hover:text-gain transition">
                                  {h.symbol}
                                </span>
                                <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                                  {h.market}
                                </span>
                                {(h.activeSigns ?? []).map((sign) => (
                                  <span
                                    key={sign}
                                    className={`text-[9px] font-bold px-1.5 py-0.5 rounded border ${signBadgeClass(sign)}`}
                                  >
                                    {sign}
                                  </span>
                                ))}
                              </div>
                              <div className="text-[11px] text-ink-secondary truncate max-w-[200px]">
                                {h.name}
                              </div>
                            </button>
                          </td>
                          <td className="py-3.5 px-3 text-right tabular">
                            <div className="font-semibold">{formatShares(h.totalQuantity, h.market)}</div>
                            {Number(h.lockedQuantity) > 0 && (
                              <div className="text-[10px] text-amber-400">
                                ({formatShares(h.lockedQuantity, h.market)} locked)
                              </div>
                            )}
                          </td>
                          <td className="py-3.5 px-3 text-right tabular text-ink-secondary">
                            {formatMoney(h.avgCost, h.currency)}
                          </td>
                          <td className="py-3.5 px-3 text-right tabular font-semibold">
                            {formatMoney(h.currentPrice, h.currency)}
                          </td>
                          <td className="py-3.5 px-3 text-right tabular font-bold">
                            {moneyOrMask(h.marketValue, h.currency)}
                          </td>
                          <td className={`py-3.5 px-3 text-right tabular font-semibold ${pos ? 'text-gain' : 'text-loss'}`}>
                            <div>
                              {hidden ? MASK : `${pos ? '+' : ''}${formatMoney(h.unrealizedPnl, h.currency)}`}
                            </div>
                            <div className="text-[10px]">{hidden ? '••%' : formatPct(h.unrealizedPnlPercent)}</div>
                          </td>
                          <td className="py-3.5 px-4 text-right">
                            <div className="inline-flex gap-1.5">
                              <button
                                type="button"
                                onClick={() => onTradeSymbol(h.symbol, 'BUY')}
                                className="px-2.5 py-1.5 rounded-lg bg-gain/15 border border-gain/30 text-gain font-bold text-[11px] hover:bg-gain/25 transition"
                              >
                                Buy
                              </button>
                              <button
                                type="button"
                                onClick={() => onTradeSymbol(h.symbol, 'SELL')}
                                className="px-2.5 py-1.5 rounded-lg bg-loss/15 border border-loss/30 text-loss font-bold text-[11px] hover:bg-loss/25 transition"
                              >
                                Sell
                              </button>
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {/* Mobile Card List */}
              <div className="md:hidden divide-y divide-line/60">
                {holdings.map((h) => {
                  const pos = Number(h.unrealizedPnl) >= 0;
                  return (
                    <div key={h.symbol} className="p-4 space-y-3">
                      <div className="flex items-start justify-between gap-2">
                        <button
                          type="button"
                          onClick={() => onSelectSymbol(h.symbol)}
                          className="text-left min-w-0"
                        >
                          <div className="flex items-center gap-1.5 flex-wrap">
                            <span className="font-bold text-sm">{h.symbol}</span>
                            <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                              {h.market}
                            </span>
                            {(h.activeSigns ?? []).map((sign) => (
                              <span
                                key={sign}
                                className={`text-[9px] font-bold px-1.5 py-0.5 rounded border ${signBadgeClass(sign)}`}
                              >
                                {sign}
                              </span>
                            ))}
                          </div>
                          <div className="text-xs text-ink-secondary tabular mt-0.5">
                            {formatShares(h.totalQuantity, h.market)} sh • Avg{' '}
                            {formatMoney(h.avgCost, h.currency)}
                          </div>
                        </button>
                        <div className="text-right shrink-0">
                          <div className="font-bold text-sm tabular">
                            {moneyOrMask(h.marketValue, h.currency)}
                          </div>
                          <div className={`text-xs font-semibold tabular ${pos ? 'text-gain' : 'text-loss'}`}>
                            {hidden ? MASK : `${pos ? '+' : ''}${formatMoney(h.unrealizedPnl, h.currency)}`} (
                            {hidden ? '••%' : formatPct(h.unrealizedPnlPercent)})
                          </div>
                        </div>
                      </div>
                      <div className="grid grid-cols-2 gap-2">
                        <button
                          type="button"
                          onClick={() => onTradeSymbol(h.symbol, 'BUY')}
                          className="py-2 rounded-xl bg-gain/15 border border-gain/30 text-gain font-bold text-xs"
                        >
                          Buy
                        </button>
                        <button
                          type="button"
                          onClick={() => onTradeSymbol(h.symbol, 'SELL')}
                          className="py-2 rounded-xl bg-loss/15 border border-loss/30 text-loss font-bold text-xs"
                        >
                          Sell
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            </>
          )}
        </div>
      </section>

      {/* ZONE 4: ACTIVITY TABS (OPEN ORDERS & TRADE HISTORY) */}
      <section className="space-y-3">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <h2 className="text-sm font-bold">Portfolio Activity</h2>
          <div className="inline-grid grid-cols-2 bg-bg-card p-1 rounded-2xl border border-line">
            <button
              type="button"
              onClick={() => setActivityTab('open')}
              className={`px-4 py-1.5 rounded-xl text-xs font-bold transition ${
                activityTab === 'open' ? 'bg-bg-elevated text-ink-primary' : 'text-ink-secondary'
              }`}
            >
              Open Orders ({openOrders.length})
            </button>
            <button
              type="button"
              onClick={() => setActivityTab('history')}
              className={`px-4 py-1.5 rounded-xl text-xs font-bold transition ${
                activityTab === 'history' ? 'bg-bg-elevated text-ink-primary' : 'text-ink-secondary'
              }`}
            >
              Trade History ({historyItems.length})
            </button>
          </div>
        </div>

        {activityTab === 'open' ? (
          openOrders.length === 0 ? (
            <div className="p-6 bg-bg-card border border-line rounded-3xl text-center text-xs text-ink-secondary">
              No open orders right now.
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {openOrders.map((o) => {
                const livePrice = currentPriceMap[o.symbol];
                const limitOrEst = o.limitPrice ?? o.estimatedPrice;
                const isBuy = o.side === 'BUY';
                return (
                  <div key={o.id} className="p-4 rounded-2xl bg-bg-card border border-line space-y-2.5">
                    <div className="flex items-center justify-between gap-2">
                      <button
                        type="button"
                        onClick={() => onSelectSymbol(o.symbol)}
                        className="flex items-center gap-2 hover:opacity-85 transition"
                      >
                        <span
                          className={`text-[10px] font-bold px-2 py-0.5 rounded ${
                            isBuy ? 'bg-gain/15 text-gain' : 'bg-loss/15 text-loss'
                          }`}
                        >
                          {o.side}
                        </span>
                        <span className="font-bold text-sm">{o.symbol}</span>
                        <span className="text-[9px] px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                          {o.orderType}
                        </span>
                        <span className="text-[9px] px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                          {o.market}
                        </span>
                      </button>
                      <span className={`text-[10px] font-bold px-2 py-0.5 rounded border ${statusBadgeStyle(o.status)}`}>
                        {o.status}
                      </span>
                    </div>

                    <div className="grid grid-cols-2 gap-2 text-xs tabular bg-bg-primary/60 border border-line/60 rounded-xl p-2.5">
                      <div>
                        <div className="text-[10px] text-ink-muted">Limit Price</div>
                        <div className="font-bold text-accent">{formatMoney(limitOrEst, o.currency)}</div>
                      </div>
                      <div className="text-right">
                        <div className="text-[10px] text-ink-muted">Current Price</div>
                        <div className="font-semibold">
                          {livePrice ? formatMoney(livePrice, o.currency) : '—'}
                        </div>
                      </div>
                      <div>
                        <div className="text-[10px] text-ink-muted">Quantity</div>
                        <div className="font-semibold">{formatShares(o.quantity, o.market)} sh</div>
                      </div>
                      <div className="text-right">
                        <div className="text-[10px] text-ink-muted">
                          {isBuy ? 'Locked Funds' : 'Locked Shares'}
                        </div>
                        <div className="font-bold text-amber-400">
                          {isBuy
                            ? moneyOrMask(o.totalAmount, o.currency)
                            : `${formatShares(o.quantity, o.market)} sh`}
                        </div>
                      </div>
                    </div>

                    <div className="flex justify-between items-center pt-0.5">
                      <span className="text-[10px] text-ink-muted">
                        {new Date(o.createdAt).toLocaleString()}
                      </span>
                      <button
                        type="button"
                        onClick={() => setCancelTarget(o)}
                        className="px-3 py-1 rounded-lg bg-loss/15 border border-loss/30 text-xs font-bold text-loss hover:bg-loss/25 transition"
                      >
                        Cancel
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )
        ) : (
          <div className="bg-bg-card border border-line rounded-3xl divide-y divide-line/60">
            {historyItems.length === 0 ? (
              <div className="p-6 text-center text-xs text-ink-secondary">
                No trade or corporate action history yet.
              </div>
            ) : (
              historyItems.map((item) => {
                const pnl = item.realizedPnl;
                const badgeStyle =
                  item.eventType === 'BUY'
                    ? 'bg-gain/15 text-gain border-gain/30'
                    : item.eventType === 'SELL'
                    ? 'bg-loss/15 text-loss border-loss/30'
                    : 'bg-amber-500/15 text-amber-400 border-amber-500/30';
                return (
                  <div key={item.id} className="p-4 flex items-center justify-between gap-4">
                    <div className="min-w-0 space-y-0.5">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span className={`text-[10px] font-bold px-2 py-0.5 rounded border ${badgeStyle}`}>
                          {item.eventType}
                        </span>
                        <span className="font-bold text-sm">{item.symbol}</span>
                        <span className="text-[9px] px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                          {item.market}
                        </span>
                      </div>
                      <div className="text-xs text-ink-secondary truncate">{item.description}</div>
                      <div className="text-[10px] text-ink-muted tabular">
                        {new Date(item.occurredAt).toLocaleString()}
                        {Number(item.feeAmount) > 0 && ` • Fee ${formatMoney(item.feeAmount, item.currency)}`}
                      </div>
                    </div>

                    <div className="text-right shrink-0 tabular">
                      {pnl !== null && pnl !== undefined ? (
                        <>
                          <div className="text-[10px] text-ink-muted">Realized P&amp;L</div>
                          <div
                            className={`text-sm font-bold ${
                              Number(pnl) >= 0 ? 'text-gain' : 'text-loss'
                            }`}
                          >
                            {hidden
                              ? MASK
                              : `${Number(pnl) >= 0 ? '+' : ''}${formatMoney(pnl, item.currency)}`}
                          </div>
                        </>
                      ) : (
                        <>
                          <div className="text-[10px] text-ink-muted">Exec Price</div>
                          <div className="text-sm font-semibold">
                            {formatMoney(item.price, item.currency)}
                          </div>
                        </>
                      )}
                    </div>
                  </div>
                );
              })
            )}
          </div>
        )}
      </section>

      {/* Watchlist */}
      <section>
        <div className="flex items-center justify-between mb-2">
          <h2 className="text-sm font-bold">Watchlist</h2>
          <button
            type="button"
            onClick={onOpenMarkets}
            className="text-xs font-semibold text-gain hover:underline"
          >
            Explore All Markets
          </button>
        </div>
        <div className="bg-bg-card border border-line rounded-3xl p-2">
          {watchlist.length === 0 ? (
            <div className="p-6 text-center text-xs text-ink-secondary">
              Star stocks in Markets to pin them here.
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-1">
              {watchlist.map(renderWatchlistRow)}
            </div>
          )}
        </div>
      </section>
      {cancelTarget && (
        <CancelOrderModal
          order={cancelTarget}
          currentPrice={currentPriceMap[cancelTarget.symbol]}
          onClose={() => setCancelTarget(null)}
          onConfirm={onCancelOrder}
        />
      )}
    </div>
  );
};
