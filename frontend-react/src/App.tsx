import React, { useMemo, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  ArrowLeftRight,
  BarChart3,
  Clock,
  Home,
  LogOut,
  Moon,
  Search,
  Star,
  Sun,
  TrendingDown,
  TrendingUp,
  Wallet as WalletIcon,
} from 'lucide-react';
import { api } from './api';
import { AuthScreen } from './components/AuthScreen';
import { CancelOrderModal } from './components/CancelOrderModal';
import { CashModal } from './components/CashModal';
import { OrderSheet } from './components/OrderSheet';
import { PortfolioPage } from './components/PortfolioPage';
import { Sparkline } from './components/Sparkline';
import { StockChart } from './components/StockChart';
import { WalletView } from './components/WalletView';
import { formatCompact, formatMoney, formatPct, statusBadgeStyle } from './format';
import { useAuthStore, useThemeStore } from './store';
import type { Order, Stock } from './types';

const SAMPLE_TICKERS = ['SET', 'DELTA', 'PTT', 'ADVANC', 'KBANK', 'AAPL', 'NVDA'];

const NAV_ITEMS = [
  { id: 'home', label: 'Portfolio', Icon: Home },
  { id: 'market', label: 'Markets', Icon: BarChart3 },
  { id: 'wallet', label: 'Wallet', Icon: WalletIcon },
  { id: 'activity', label: 'Activity', Icon: Clock },
] as const;

type Tab = 'home' | 'market' | 'wallet' | 'activity';

export default function App() {
  const { user, accessToken, clearSession } = useAuthStore();
  const { theme, toggleTheme } = useThemeStore();
  const queryClient = useQueryClient();

  const [tab, setTab] = useState<Tab>('home');
  const [selectedSymbol, setSelectedSymbol] = useState<string | null>(null);
  const [rankingTab, setRankingTab] = useState<'gainers' | 'losers' | 'volume'>('gainers');
  const [searchQuery, setSearchQuery] = useState('');
  const [activityTab, setActivityTab] = useState<'orders' | 'ledger'>('orders');
  const [orderSheet, setOrderSheet] = useState<{ stock: Stock; side: 'BUY' | 'SELL' } | null>(null);
  const [cashModal, setCashModal] = useState<{ mode: 'deposit' | 'withdraw'; currency: 'THB' | 'USD' } | null>(null);
  const [cancelOrderTarget, setCancelOrderTarget] = useState<Order | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(null), 3500);
  };

  const enabled = Boolean(accessToken && user);

  const walletsQ = useQuery({
    queryKey: ['wallets'],
    queryFn: api.getWallets,
    enabled,
    refetchInterval: 5000,
  });

  const fxRateQ = useQuery({
    queryKey: ['fx', 'USDTHB'],
    queryFn: () => api.getFxRate('USDTHB'),
    enabled,
    refetchInterval: 60_000,
    staleTime: 30_000,
  });

  const portfolioQ = useQuery({
    queryKey: ['portfolio'],
    queryFn: api.getPortfolio,
    enabled,
    refetchInterval: 5000,
  });

  const watchlistQ = useQuery({
    queryKey: ['watchlist'],
    queryFn: api.getWatchlist,
    enabled,
    refetchInterval: 5000,
  });

  const stocksQ = useQuery({
    queryKey: ['stocks', searchQuery],
    queryFn: () => api.listStocks(searchQuery),
    enabled,
    refetchInterval: 5000,
  });

  const rankingsQ = useQuery({
    queryKey: ['rankings', rankingTab],
    queryFn: () => api.getRankings(rankingTab),
    enabled,
    refetchInterval: 5000,
  });

  const detailStockQ = useQuery({
    queryKey: ['stock', selectedSymbol],
    queryFn: () => api.getStock(selectedSymbol!),
    enabled: enabled && Boolean(selectedSymbol),
    refetchInterval: 5000,
    retry: false,
  });

  const externalQuoteQ = useQuery({
    queryKey: ['external-quote', selectedSymbol],
    queryFn: () => api.getExternalQuote(selectedSymbol!),
    enabled: enabled && Boolean(selectedSymbol),
    staleTime: 30_000,
    retry: 1,
  });

  const ordersQ = useQuery({
    queryKey: ['orders'],
    queryFn: api.listOrders,
    enabled,
    refetchInterval: 3000,
  });

  const ledgerQ = useQuery({
    queryKey: ['ledger'],
    queryFn: api.getLedger,
    enabled: enabled && tab === 'activity' && activityTab === 'ledger',
  });

  const watchlistSet = useMemo(
    () => new Set((watchlistQ.data ?? []).map((s) => s.symbol)),
    [watchlistQ.data]
  );

  const currentPriceMap = useMemo(() => {
    const map: Record<string, number> = {};
    for (const s of stocksQ.data ?? []) {
      map[s.symbol] = Number(s.price);
    }
    for (const s of watchlistQ.data ?? []) {
      if (map[s.symbol] === undefined) map[s.symbol] = Number(s.price);
    }
    return map;
  }, [stocksQ.data, watchlistQ.data]);

  if (!accessToken || !user) {
    return <AuthScreen />;
  }

  const thbWallet = walletsQ.data?.find((w) => w.currency === 'THB');
  const usdWallet = walletsQ.data?.find((w) => w.currency === 'USD');
  const usdThbRate = Number(fxRateQ.data?.rate ?? portfolioQ.data?.usdThbRate ?? 34);

  const refreshAll = () => {
    queryClient.invalidateQueries({ queryKey: ['wallets'] });
    queryClient.invalidateQueries({ queryKey: ['portfolio'] });
    queryClient.invalidateQueries({ queryKey: ['portfolio-summary'] });
    queryClient.invalidateQueries({ queryKey: ['portfolio-holdings'] });
    queryClient.invalidateQueries({ queryKey: ['portfolio-history'] });
    queryClient.invalidateQueries({ queryKey: ['orders'] });
    queryClient.invalidateQueries({ queryKey: ['ledger'] });
    queryClient.invalidateQueries({ queryKey: ['fx', 'USDTHB'] });
  };

  const handleTradeSymbol = async (symbol: string, side: 'BUY' | 'SELL') => {
    const existing =
      (stocksQ.data ?? []).find((s) => s.symbol === symbol) ||
      (watchlistQ.data ?? []).find((s) => s.symbol === symbol);
    if (existing) {
      setOrderSheet({ stock: existing, side });
      return;
    }
    try {
      const fetched = await api.getStock(symbol);
      setOrderSheet({ stock: fetched, side });
    } catch (err: any) {
      showToast(err.message || `Cannot load ${symbol} for trading`);
    }
  };

  const toggleWatchlist = async (symbol: string) => {
    if (watchlistSet.has(symbol)) {
      await api.removeWatchlist(symbol);
      showToast(`Removed ${symbol} from watchlist`);
    } else {
      await api.addWatchlist(symbol);
      showToast(`Added ${symbol} to watchlist`);
    }
    queryClient.invalidateQueries({ queryKey: ['watchlist'] });
  };

  const handleCancelOrder = async (id: string) => {
    try {
      await api.cancelOrder(id);
      showToast('Order cancelled');
      refreshAll();
    } catch (err: any) {
      showToast(err.message || 'Cannot cancel order');
    }
  };

  const handleLogout = async () => {
    try {
      await api.logout();
    } catch {
      // ignore
    }
    clearSession();
    queryClient.clear();
  };

  const switchTab = (next: Tab) => {
    setSelectedSymbol(null);
    setTab(next);
  };

  const detailStock = detailStockQ.data;
  const liveQuote = externalQuoteQ.data;
  const displayPrice = liveQuote?.lastPrice ?? detailStock?.price ?? 0;
  const displayPrevClose = liveQuote?.prevClose ?? detailStock?.previousClose ?? 0;
  const displayChange = liveQuote?.change ?? detailStock?.changeAmount ?? 0;
  const displayChangePct = liveQuote?.changePercent ?? detailStock?.changePercent ?? 0;
  const displayCurrency = liveQuote?.currency ?? detailStock?.currency ?? 'USD';
  const detailPositive = Number(displayChangePct) >= 0;
  const detailSigns = detailStock?.activeSigns ?? [];
  const detailHolding = portfolioQ.data?.holdings.find((h) => h.symbol === selectedSymbol);
  const detailOpenOrders = (ordersQ.data ?? []).filter(
    (o) => o.symbol === selectedSymbol && (o.status === 'OPEN' || o.status === 'PENDING')
  );
  const detailIsSet = detailStock?.market === 'SET' || displayCurrency === 'THB';
  const detailWallet = detailIsSet ? thbWallet : usdWallet;

  const renderStockRow = (s: Stock) => {
    const pos = Number(s.changePercent) >= 0;
    return (
      <button
        key={s.symbol}
        onClick={() => setSelectedSymbol(s.symbol)}
        className="w-full flex items-center justify-between py-3 px-3.5 rounded-2xl hover:bg-bg-elevated/70 transition text-left"
      >
        <div className="min-w-0 flex-1 pr-3">
          <div className="flex items-center gap-1.5 flex-wrap">
            <span className="font-bold text-sm">{s.symbol}</span>
            <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
              {s.market === 'SET' ? 'SET' : 'US'}
            </span>
            {s.status !== 'ACTIVE' && (
              <span
                className={`text-[10px] font-bold px-1.5 py-0.5 rounded border ${statusBadgeStyle(
                  s.status
                )}`}
              >
                {s.status === 'CASH_BALANCE' ? 'C' : s.status}
              </span>
            )}
          </div>
          <p className="text-xs text-ink-secondary truncate">{s.name}</p>
        </div>

        <Sparkline seed={s.symbol} positive={pos} />

        <div className="text-right pl-3 w-24 shrink-0">
          <div className="text-sm font-bold tabular">{formatMoney(s.price, s.currency)}</div>
          <div className={`text-xs font-semibold tabular ${pos ? 'text-gain' : 'text-loss'}`}>
            {formatPct(s.changePercent)}
          </div>
        </div>
      </button>
    );
  };

  return (
    <div className="min-h-screen bg-bg-primary text-ink-primary flex">
      {/* Toast Notification */}
      {toast && (
        <div className="fixed top-4 left-1/2 -translate-x-1/2 z-50 px-4 py-2 rounded-full bg-bg-elevated border border-line text-xs font-semibold shadow-xl max-w-[90vw] text-center">
          {toast}
        </div>
      )}

      {/* DESKTOP SIDEBAR (lg+) */}
      <aside className="hidden lg:flex flex-col justify-between w-60 shrink-0 bg-bg-card border-r border-line sticky top-0 h-screen overflow-y-auto p-5">
        <div className="space-y-6">
          <button
            type="button"
            onClick={() => switchTab('home')}
            className="flex items-center gap-3 text-left"
          >
            <div className="w-10 h-10 rounded-2xl bg-gain/15 border border-gain/30 flex items-center justify-center">
              <TrendingUp className="w-5 h-5 text-gain" />
            </div>
            <div>
              <div className="font-bold text-base tracking-tight">HexaTrade</div>
              <div className="text-[11px] text-ink-secondary">SET &amp; US Paper Trading</div>
            </div>
          </button>

          <nav className="space-y-1.5">
            {NAV_ITEMS.map(({ id, label, Icon }) => {
              const active = !selectedSymbol && tab === id;
              return (
                <button
                  key={id}
                  onClick={() => switchTab(id)}
                  className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-semibold transition ${
                    active
                      ? 'bg-gain/15 text-gain border border-gain/25'
                      : 'text-ink-secondary hover:text-ink-primary hover:bg-bg-elevated/60 border border-transparent'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  {label}
                </button>
              );
            })}
          </nav>

          {/* Compact Dual Wallet Summary (click to open Wallet & FX) */}
          <button
            type="button"
            onClick={() => switchTab('wallet')}
            className="w-full text-left p-3.5 rounded-2xl bg-bg-primary border border-line hover:border-gain/40 transition space-y-2 text-xs"
          >
            <div className="flex justify-between">
              <span className="text-ink-secondary">🇹🇭 THB</span>
              <span className="font-bold tabular">{formatMoney(thbWallet?.availableBalance ?? 0, 'THB')}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-ink-secondary">🇺🇸 USD</span>
              <span className="font-bold tabular">{formatMoney(usdWallet?.availableBalance ?? 0, 'USD')}</span>
            </div>
            <div className="pt-1.5 border-t border-line/70 flex justify-between text-[11px] text-accent font-semibold tabular">
              <span>FX Exchange</span>
              <span>1 USD = {usdThbRate.toFixed(2)}</span>
            </div>
          </button>

          <div className="pt-1 border-t border-line/70">
            <div className="text-[10px] font-bold text-ink-muted uppercase tracking-wider px-2 mb-2">
              Quick Live Charts
            </div>
            <div className="flex flex-wrap gap-1.5 px-1">
              {SAMPLE_TICKERS.map((sym) => (
                <button
                  key={sym}
                  type="button"
                  onClick={() => setSelectedSymbol(sym)}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-bold border transition ${
                    selectedSymbol === sym
                      ? 'bg-accent/15 border-accent/40 text-accent'
                      : 'bg-bg-primary border-line text-ink-secondary hover:text-ink-primary'
                  }`}
                >
                  {sym}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* User Footer */}
        <div className="pt-4 border-t border-line/70 space-y-2.5">
          <div className="px-1">
            <div className="text-sm font-semibold truncate">{user.fullName}</div>
            <div className="text-[11px] text-ink-secondary truncate">{user.email}</div>
          </div>
          <button
            type="button"
            onClick={toggleTheme}
            className="w-full flex items-center justify-center gap-2 py-2 rounded-xl bg-bg-primary border border-line text-xs font-semibold text-ink-secondary hover:text-ink-primary hover:border-accent/40 transition"
          >
            {theme === 'dark' ? (
              <>
                <Sun className="w-3.5 h-3.5 text-amber-400" /> Light Mode
              </>
            ) : (
              <>
                <Moon className="w-3.5 h-3.5 text-accent" /> Dark Mode
              </>
            )}
          </button>
          <button
            onClick={handleLogout}
            className="w-full flex items-center justify-center gap-2 py-2 rounded-xl bg-bg-primary border border-line text-xs font-semibold text-ink-secondary hover:text-loss hover:border-loss/40 transition"
          >
            <LogOut className="w-3.5 h-3.5" /> Sign Out
          </button>
        </div>
      </aside>

      {/* MAIN CONTENT SHELL */}
      <div className="flex-1 min-w-0 flex flex-col min-h-screen pb-20 md:pb-8">
        {/* TABLET TOP BAR (md to lg) */}
        <header className="hidden md:flex lg:hidden items-center justify-between px-6 py-3.5 bg-bg-card/90 backdrop-blur-md border-b border-line sticky top-0 z-20">
          <button
            type="button"
            onClick={() => switchTab('home')}
            className="flex items-center gap-2.5"
          >
            <div className="w-9 h-9 rounded-xl bg-gain/15 border border-gain/30 flex items-center justify-center">
              <TrendingUp className="w-5 h-5 text-gain" />
            </div>
            <span className="font-bold text-base tracking-tight">HexaTrade</span>
          </button>

          <nav className="flex items-center gap-1 bg-bg-primary p-1 rounded-xl border border-line">
            {NAV_ITEMS.map(({ id, label, Icon }) => {
              const active = !selectedSymbol && tab === id;
              return (
                <button
                  key={id}
                  onClick={() => switchTab(id)}
                  className={`flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-bold transition ${
                    active ? 'bg-bg-elevated text-gain' : 'text-ink-secondary hover:text-ink-primary'
                  }`}
                >
                  <Icon className="w-3.5 h-3.5" />
                  {label}
                </button>
              );
            })}
          </nav>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={toggleTheme}
              title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
              className="p-2 rounded-xl bg-bg-primary border border-line text-ink-secondary hover:text-ink-primary transition"
            >
              {theme === 'dark' ? <Sun className="w-4 h-4 text-amber-400" /> : <Moon className="w-4 h-4 text-accent" />}
            </button>
            <button
              onClick={handleLogout}
              title="Logout"
              className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-bg-primary border border-line text-xs font-semibold text-ink-secondary hover:text-loss transition"
            >
              <LogOut className="w-3.5 h-3.5" />
              <span className="max-w-[90px] truncate">{user.fullName}</span>
            </button>
          </div>
        </header>

        {/* STOCK DETAIL VIEW */}
        {selectedSymbol ? (
          <div className="flex-1 w-full max-w-6xl mx-auto px-4 md:px-6 lg:px-8 pt-4 md:pt-6 pb-24 lg:pb-10">
            <header className="flex items-center justify-between mb-4 md:mb-6">
              <div className="flex items-center gap-3">
                <button
                  onClick={() => setSelectedSymbol(null)}
                  className="p-2 rounded-full bg-bg-card border border-line hover:bg-bg-elevated transition"
                >
                  <ArrowLeft className="w-5 h-5" />
                </button>
                <div>
                  <div className="font-bold text-lg md:text-xl flex items-center gap-2 flex-wrap">
                    <span>{selectedSymbol}</span>
                    {detailStock && (
                      <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                        {detailStock.market === 'SET' ? 'SET • THB' : 'US • USD'}
                      </span>
                    )}
                    {detailSigns.map((sign) => (
                      <span
                        key={sign}
                        className={`text-[10px] font-bold px-1.5 py-0.5 rounded border ${statusBadgeStyle(
                          sign === 'H' || sign === 'SP' || sign === 'P'
                            ? 'HALT'
                            : sign === 'XD'
                            ? 'XD'
                            : 'CASH_BALANCE'
                        )}`}
                      >
                        {sign}
                      </span>
                    ))}
                  </div>
                  <div className="text-xs text-ink-secondary">
                    {detailStock?.name ?? (liveQuote ? `Live Quote (${displayCurrency})` : 'Loading...')}
                  </div>
                </div>
              </div>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={toggleTheme}
                  title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
                  className="lg:hidden p-2 rounded-full bg-bg-card border border-line text-ink-secondary hover:text-ink-primary transition"
                >
                  {theme === 'dark' ? <Sun className="w-4 h-4 text-amber-400" /> : <Moon className="w-4 h-4 text-accent" />}
                </button>
                {detailStock && (
                  <button
                    onClick={() => toggleWatchlist(detailStock.symbol)}
                    className="flex items-center gap-1.5 px-3 py-2 rounded-full bg-bg-card border border-line hover:bg-bg-elevated transition text-xs font-semibold"
                  >
                    <Star
                      className={`w-4 h-4 ${
                        watchlistSet.has(detailStock.symbol)
                          ? 'fill-amber-400 text-amber-400'
                          : 'text-ink-secondary'
                      }`}
                    />
                    <span className="hidden sm:inline">
                      {watchlistSet.has(detailStock.symbol) ? 'Watching' : 'Watch'}
                    </span>
                  </button>
                )}
              </div>
            </header>

            <div className="flex lg:hidden gap-1.5 overflow-x-auto pb-3">
              {SAMPLE_TICKERS.map((sym) => (
                <button
                  key={sym}
                  type="button"
                  onClick={() => setSelectedSymbol(sym)}
                  className={`px-3 py-1 rounded-full text-[11px] font-bold shrink-0 border transition ${
                    selectedSymbol === sym
                      ? 'bg-accent/15 border-accent/40 text-accent'
                      : 'bg-bg-card border-line text-ink-secondary hover:text-ink-primary'
                  }`}
                >
                  {sym}
                </button>
              ))}
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-3 gap-5 md:gap-6 items-start">
              <div className="lg:col-span-2 space-y-4 md:space-y-5">
                <div>
                  <div className="flex items-baseline gap-3 flex-wrap">
                    <div className="text-3xl md:text-4xl font-bold tabular">
                      {externalQuoteQ.isLoading && !detailStock
                        ? '—'
                        : formatMoney(displayPrice, displayCurrency)}
                    </div>
                    {liveQuote && (
                      <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-bg-elevated text-ink-secondary border border-line">
                        Live • {liveQuote.currency}
                      </span>
                    )}
                  </div>
                  <div
                    className={`inline-flex items-center gap-1 text-sm md:text-base font-semibold mt-1 tabular ${
                      detailPositive ? 'text-gain' : 'text-loss'
                    }`}
                  >
                    {detailPositive ? (
                      <TrendingUp className="w-4 h-4" />
                    ) : (
                      <TrendingDown className="w-4 h-4" />
                    )}
                    {displayChange >= 0 ? '+' : ''}
                    {Number(displayChange).toFixed(2)} ({formatPct(displayChangePct)})
                  </div>
                </div>

                <StockChart symbol={selectedSymbol} positive={detailPositive} />

                <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                  <div className="p-3.5 rounded-2xl bg-bg-card border border-line">
                    <div className="text-[11px] text-ink-secondary">Previous Close</div>
                    <div className="font-bold text-sm mt-0.5 tabular">
                      {formatMoney(displayPrevClose, displayCurrency)}
                    </div>
                  </div>
                  <div className="p-3.5 rounded-2xl bg-bg-card border border-line">
                    <div className="text-[11px] text-ink-secondary">Volume</div>
                    <div className="font-bold text-sm mt-0.5 tabular">
                      {detailStock ? formatCompact(detailStock.volume) : '—'}
                    </div>
                  </div>
                  <div className="p-3.5 rounded-2xl bg-bg-card border border-line">
                    <div className="text-[11px] text-ink-secondary">Trading Rule</div>
                    <div className="font-bold text-sm mt-0.5">
                      {detailIsSet ? 'Board Lot ×100' : 'Fractional USD'}
                    </div>
                  </div>
                  <div className="p-3.5 rounded-2xl bg-bg-card border border-line">
                    <div className="text-[11px] text-ink-secondary">Status</div>
                    <div className="font-bold text-sm mt-0.5 truncate">
                      {detailStock ? detailStock.tradingStatus ?? detailStock.status : 'LIVE'}
                    </div>
                  </div>
                </div>

                {/* Open Orders for this stock */}
                {detailOpenOrders.length > 0 && (
                  <div className="p-4 md:p-5 rounded-3xl bg-bg-card border border-line space-y-3">
                    <div className="flex items-center justify-between">
                      <h3 className="text-sm font-bold">
                        Open Orders ({selectedSymbol})
                      </h3>
                      <span className="text-[11px] text-ink-secondary tabular">
                        {detailOpenOrders.length} active
                      </span>
                    </div>
                    <div className="divide-y divide-line/60">
                      {detailOpenOrders.map((o) => {
                        const isBuy = o.side === 'BUY';
                        return (
                          <div
                            key={o.id}
                            className="py-3 first:pt-1 last:pb-1 flex items-center justify-between gap-3 flex-wrap"
                          >
                            <div className="space-y-0.5 text-xs tabular">
                              <div className="flex items-center gap-2">
                                <span
                                  className={`text-[10px] font-bold px-1.5 py-0.5 rounded ${
                                    isBuy ? 'bg-gain/15 text-gain' : 'bg-loss/15 text-loss'
                                  }`}
                                >
                                  {o.side}
                                </span>
                                <span className="font-bold text-accent">
                                  Limit {formatMoney(o.limitPrice ?? o.estimatedPrice, o.currency)}
                                </span>
                                <span className="text-ink-muted">vs</span>
                                <span>{formatMoney(displayPrice, displayCurrency)}</span>
                                <span
                                  className={`text-[9px] font-bold px-1.5 py-0.5 rounded border ${statusBadgeStyle(
                                    o.status
                                  )}`}
                                >
                                  {o.status}
                                </span>
                              </div>
                              <div className="text-[11px] text-ink-secondary">
                                Qty{' '}
                                {o.market === 'SET'
                                  ? Math.floor(Number(o.quantity))
                                  : Number(o.quantity).toFixed(6)}{' '}
                                • Locked:{' '}
                                <span className="text-amber-400 font-semibold">
                                  {isBuy
                                    ? formatMoney(o.totalAmount, o.currency)
                                    : `${o.market === 'SET' ? Math.floor(Number(o.quantity)) : Number(o.quantity).toFixed(6)} sh`}
                                </span>
                              </div>
                            </div>
                            <button
                              type="button"
                              onClick={() => setCancelOrderTarget(o)}
                              className="px-3 py-1.5 rounded-lg bg-loss/15 border border-loss/30 text-xs font-bold text-loss hover:bg-loss/25 transition"
                            >
                              Cancel
                            </button>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}
              </div>

              {/* Right Trade Panel (Desktop/Laptop) */}
              <div className="hidden lg:flex flex-col gap-4 sticky top-6">
                <div className="p-5 rounded-3xl bg-bg-card border border-line space-y-4">
                  <div className="flex items-center justify-between">
                    <h3 className="text-sm font-bold">Trade {selectedSymbol}</h3>
                    <span className="text-[11px] text-ink-secondary tabular">
                      {detailIsSet ? 'THB' : 'USD'}:{' '}
                      {formatMoney(detailWallet?.availableBalance ?? 0, detailIsSet ? 'THB' : 'USD')}
                    </span>
                  </div>

                  {detailStock ? (
                    <>
                      <div className="text-xs text-ink-secondary space-y-1.5 bg-bg-primary p-3.5 rounded-2xl border border-line">
                        <div className="flex justify-between">
                          <span>Settlement Wallet</span>
                          <span className="font-semibold text-ink-primary">
                            {detailIsSet ? 'THB Wallet' : 'USD Wallet'}
                          </span>
                        </div>
                        <div className="flex justify-between">
                          <span>Order Unit</span>
                          <span className="font-semibold text-ink-primary">
                            {detailIsSet ? 'Shares (×100)' : 'Amount (USD)'}
                          </span>
                        </div>
                        <div className="flex justify-between">
                          <span>Account Rule</span>
                          <span className="font-semibold text-ink-primary">
                            {detailStock.cashBalanceOnly ? 'Cash Balance Only' : 'All Accounts'}
                          </span>
                        </div>
                      </div>

                      <div className="grid grid-cols-2 gap-2.5">
                        <button
                          onClick={() => setOrderSheet({ stock: detailStock, side: 'BUY' })}
                          className="py-3 rounded-2xl bg-gain text-bg-primary font-bold text-sm hover:brightness-110 transition"
                        >
                          Buy
                        </button>
                        <button
                          onClick={() => setOrderSheet({ stock: detailStock, side: 'SELL' })}
                          className="py-3 rounded-2xl bg-loss text-white font-bold text-sm hover:brightness-110 transition"
                        >
                          Sell
                        </button>
                      </div>
                    </>
                  ) : (
                    <div className="p-4 rounded-2xl bg-bg-primary border border-line text-xs text-ink-secondary text-center">
                      Live Yahoo Finance chart ({selectedSymbol}) — view-only ticker.
                    </div>
                  )}
                </div>

                {detailHolding && (
                  <div className="p-5 rounded-3xl bg-bg-card border border-line space-y-3">
                    <div className="text-xs font-bold text-ink-secondary uppercase tracking-wider">
                      Your Position
                    </div>
                    <div className="grid grid-cols-2 gap-3 text-xs">
                      <div>
                        <div className="text-ink-secondary">Shares</div>
                        <div className="font-bold text-base tabular">
                          {detailHolding.market === 'SET'
                            ? Number(detailHolding.totalQuantity).toFixed(0)
                            : Number(detailHolding.totalQuantity).toFixed(6)}
                        </div>
                      </div>
                      <div className="text-right">
                        <div className="text-ink-secondary">Avg Cost</div>
                        <div className="font-bold text-base tabular">
                          {formatMoney(detailHolding.averageCost, detailHolding.currency)}
                        </div>
                      </div>
                      <div>
                        <div className="text-ink-secondary">Market Value</div>
                        <div className="font-bold text-sm tabular">
                          {formatMoney(detailHolding.marketValue, detailHolding.currency)}
                        </div>
                      </div>
                      <div className="text-right">
                        <div className="text-ink-secondary">Unrealized P&amp;L</div>
                        <div
                          className={`font-bold text-sm tabular ${
                            detailHolding.unrealizedPnL >= 0 ? 'text-gain' : 'text-loss'
                          }`}
                        >
                          {formatPct(detailHolding.unrealizedPnLPercent)}
                        </div>
                      </div>
                    </div>
                  </div>
                )}
              </div>
            </div>

            {detailStock ? (
              <div className="lg:hidden fixed bottom-0 inset-x-0 p-4 bg-bg-primary/95 backdrop-blur-md border-t border-line safe-bottom z-30">
                <div className="max-w-xl mx-auto grid grid-cols-2 gap-3">
                  <button
                    onClick={() => setOrderSheet({ stock: detailStock, side: 'BUY' })}
                    className="py-3.5 rounded-2xl bg-gain text-bg-primary font-bold text-sm hover:brightness-110 transition"
                  >
                    Buy {detailStock.symbol}
                  </button>
                  <button
                    onClick={() => setOrderSheet({ stock: detailStock, side: 'SELL' })}
                    className="py-3.5 rounded-2xl bg-loss text-white font-bold text-sm hover:brightness-110 transition"
                  >
                    Sell {detailStock.symbol}
                  </button>
                </div>
              </div>
            ) : (
              <div className="lg:hidden fixed bottom-0 inset-x-0 p-3.5 bg-bg-primary/95 backdrop-blur-md border-t border-line text-center text-xs text-ink-secondary safe-bottom z-30">
                Viewing live market chart from Yahoo Finance ({selectedSymbol}) — view-only ticker
              </div>
            )}
          </div>
        ) : (
          <>
            {/* MOBILE HEADER (< md) */}
            <header className="flex md:hidden items-center justify-between px-4 pt-5 pb-3">
              <div>
                <p className="text-xs text-ink-secondary">Welcome back,</p>
                <h1 className="text-lg font-bold tracking-tight">{user.fullName}</h1>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={toggleTheme}
                  title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
                  className="p-2.5 rounded-full bg-bg-card border border-line text-ink-secondary hover:text-ink-primary transition"
                >
                  {theme === 'dark' ? <Sun className="w-4 h-4 text-amber-400" /> : <Moon className="w-4 h-4 text-accent" />}
                </button>
                <button
                  onClick={handleLogout}
                  title="Logout"
                  className="p-2.5 rounded-full bg-bg-card border border-line text-ink-secondary hover:text-loss transition"
                >
                  <LogOut className="w-4 h-4" />
                </button>
              </div>
            </header>

            <main className="w-full max-w-6xl mx-auto px-4 md:px-6 lg:px-8 pt-2 md:pt-6 space-y-6 flex-1">
              {/* Desktop Page Title */}
              <div className="hidden lg:flex items-center justify-between">
                <div>
                  <h1 className="text-2xl font-bold tracking-tight">
                    {tab === 'home'
                      ? 'Portfolio Overview'
                      : tab === 'market'
                      ? 'Markets Discovery'
                      : tab === 'wallet'
                      ? 'Multi-Currency Wallets & FX'
                      : 'Orders & Wallet Ledger'}
                  </h1>
                  <p className="text-xs text-ink-secondary mt-0.5">
                    {tab === 'home'
                      ? 'Total Net Worth converted to THB using live USD/THB rate'
                      : tab === 'market'
                      ? 'Live SET & US stocks synced with Yahoo Finance and Redis ZSET rankings'
                      : tab === 'wallet'
                      ? 'Manage separate THB & USD paper trading wallets with instant FX exchange'
                      : 'Track SET/US order executions and immutable multi-currency ledger'}
                  </p>
                </div>
                {tab === 'home' && (
                  <button
                    onClick={() => switchTab('wallet')}
                    className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-accent/15 border border-accent/30 text-accent font-bold text-xs hover:bg-accent/20 transition"
                  >
                    <ArrowLeftRight className="w-4 h-4" /> FX Exchange (1 USD = {usdThbRate.toFixed(2)} THB)
                  </button>
                )}
              </div>

              {/* HOME / PORTFOLIO TAB */}
              {tab === 'home' && (
                <PortfolioPage
                  orders={ordersQ.data ?? []}
                  watchlist={watchlistQ.data ?? []}
                  currentPriceMap={currentPriceMap}
                  usdThbFallback={usdThbRate}
                  onSelectSymbol={(sym) => setSelectedSymbol(sym)}
                  onTradeSymbol={handleTradeSymbol}
                  onOpenCash={(mode, currency) => setCashModal({ mode, currency })}
                  onOpenWallet={() => switchTab('wallet')}
                  onOpenMarkets={() => switchTab('market')}
                  onCancelOrder={handleCancelOrder}
                  renderWatchlistRow={renderStockRow}
                />
              )}

              {/* WALLET & FX TAB */}
              {tab === 'wallet' && (
                <WalletView
                  thbWallet={thbWallet}
                  usdWallet={usdWallet}
                  fxRate={fxRateQ.data}
                  onOpenCash={(mode, currency) => setCashModal({ mode, currency })}
                  onExchangeSuccess={(msg) => {
                    showToast(msg);
                    refreshAll();
                  }}
                />
              )}

              {/* MARKET TAB */}
              {tab === 'market' && (
                <div className="space-y-5">
                  <div className="space-y-2.5">
                    <form
                      onSubmit={(e) => {
                        e.preventDefault();
                        const trimmed = searchQuery.trim().toUpperCase();
                        if (trimmed) setSelectedSymbol(trimmed);
                      }}
                      className="relative max-w-2xl"
                    >
                      <Search className="w-4 h-4 text-ink-secondary absolute left-3.5 top-1/2 -translate-y-1/2" />
                      <input
                        value={searchQuery}
                        onChange={(e) => setSearchQuery(e.target.value)}
                        placeholder="Search symbol (e.g. SET, DELTA, PTT, AAPL)"
                        className="w-full bg-bg-card border border-line rounded-2xl pl-10 pr-4 py-3 text-sm outline-none focus:border-gain"
                      />
                    </form>
                    <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5">
                      <span className="text-[10px] font-semibold text-ink-muted shrink-0 uppercase">
                        Live:
                      </span>
                      {SAMPLE_TICKERS.map((sym) => (
                        <button
                          key={sym}
                          type="button"
                          onClick={() => setSelectedSymbol(sym)}
                          className="px-3 py-1 rounded-full bg-bg-card border border-line text-[11px] font-bold text-ink-secondary hover:text-gain hover:border-gain/40 shrink-0 transition"
                        >
                          {sym}
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="grid grid-cols-1 xl:grid-cols-3 gap-6 items-start">
                    {!searchQuery && (
                      <section className="xl:col-span-1">
                        <div className="flex gap-2 mb-3 flex-wrap">
                          {([
                            ['gainers', 'Top Gainers'],
                            ['losers', 'Top Losers'],
                            ['volume', 'Most Active'],
                          ] as const).map(([key, label]) => (
                            <button
                              key={key}
                              onClick={() => setRankingTab(key)}
                              className={`px-3.5 py-1.5 rounded-full text-xs font-bold border transition ${
                                rankingTab === key
                                  ? 'bg-gain/15 border-gain/40 text-gain'
                                  : 'bg-bg-card border-line text-ink-secondary'
                              }`}
                            >
                              {label}
                            </button>
                          ))}
                        </div>
                        <div className="bg-bg-card border border-line rounded-3xl p-1.5">
                          {(rankingsQ.data ?? []).slice(0, 6).map(renderStockRow)}
                        </div>
                      </section>
                    )}

                    <section className={searchQuery ? 'xl:col-span-3' : 'xl:col-span-2'}>
                      <h2 className="text-sm font-bold mb-3">
                        {searchQuery ? 'Search Results' : 'All Markets (SET & US)'}
                      </h2>
                      <div className="bg-bg-card border border-line rounded-3xl p-2">
                        {(stocksQ.data ?? []).length === 0 ? (
                          <div className="p-6 text-center text-xs text-ink-secondary">
                            No matching stocks found.
                          </div>
                        ) : (
                          <div className="grid grid-cols-1 md:grid-cols-2 gap-1">
                            {stocksQ.data!.map(renderStockRow)}
                          </div>
                        )}
                      </div>
                    </section>
                  </div>
                </div>
              )}

              {/* ACTIVITY TAB */}
              {tab === 'activity' && (
                <div className="space-y-4">
                  <div className="grid grid-cols-2 max-w-md bg-bg-card p-1 rounded-2xl border border-line">
                    {(['orders', 'ledger'] as const).map((t) => (
                      <button
                        key={t}
                        onClick={() => setActivityTab(t)}
                        className={`py-2 rounded-xl text-xs font-bold capitalize transition ${
                          activityTab === t
                            ? 'bg-bg-elevated text-ink-primary'
                            : 'text-ink-secondary'
                        }`}
                      >
                        {t === 'orders' ? 'Orders' : 'Wallet Ledger'}
                      </button>
                    ))}
                  </div>

                  {activityTab === 'orders' ? (
                    (ordersQ.data ?? []).length === 0 ? (
                      <div className="p-8 bg-bg-card border border-line rounded-3xl text-center text-xs text-ink-secondary">
                        No orders placed yet.
                      </div>
                    ) : (
                      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                        {ordersQ.data!.map((o) => (
                          <div
                            key={o.id}
                            className="p-4 rounded-2xl bg-bg-card border border-line space-y-2"
                          >
                            <div className="flex items-center justify-between">
                              <div className="flex items-center gap-2">
                                <span
                                  className={`text-[10px] font-bold px-2 py-0.5 rounded ${
                                    o.side === 'BUY'
                                      ? 'bg-gain/15 text-gain'
                                      : 'bg-loss/15 text-loss'
                                  }`}
                                >
                                  {o.side}
                                </span>
                                <span className="font-bold text-sm">{o.symbol}</span>
                                <span className="text-[10px] px-1.5 py-0.5 rounded bg-bg-elevated text-ink-secondary border border-line">
                                  {o.market}
                                </span>
                              </div>
                              <span
                                className={`text-[10px] font-bold px-2 py-0.5 rounded border ${statusBadgeStyle(
                                  o.status
                                )}`}
                              >
                                {o.status}
                              </span>
                            </div>

                            <div className="flex justify-between text-xs text-ink-secondary tabular">
                              <span>
                                Qty{' '}
                                {o.market === 'SET'
                                  ? Number(o.quantity).toFixed(0)
                                  : Number(o.quantity).toFixed(6)}{' '}
                                @{' '}
                                {formatMoney(
                                  o.executedPrice ?? o.limitPrice ?? o.estimatedPrice,
                                  o.currency
                                )}
                              </span>
                              <span className="text-ink-primary font-semibold">
                                {formatMoney(o.totalAmount, o.currency)}
                              </span>
                            </div>

                            {o.rejectReason && (
                              <p className="text-[11px] text-loss">{o.rejectReason}</p>
                            )}

                            {(o.status === 'OPEN' || o.status === 'PENDING') && (
                              <button
                                onClick={() => setCancelOrderTarget(o)}
                                className="text-xs font-semibold text-loss hover:underline"
                              >
                                Cancel Order
                              </button>
                            )}
                          </div>
                        ))}
                      </div>
                    )
                  ) : (
                    <div className="bg-bg-card border border-line rounded-3xl divide-y divide-line/60">
                      {(ledgerQ.data ?? []).length === 0 ? (
                        <div className="p-8 text-center text-xs text-ink-secondary">
                          No ledger entries yet.
                        </div>
                      ) : (
                        ledgerQ.data!.map((entry) => (
                          <div key={entry.id} className="p-4 flex items-center justify-between gap-4">
                            <div className="min-w-0">
                              <div className="flex items-center gap-2">
                                <span className="text-xs font-bold">{entry.entryType}</span>
                                <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-bg-elevated border border-line text-ink-secondary">
                                  {entry.currency}
                                </span>
                                {entry.fxRate && (
                                  <span className="text-[10px] text-accent tabular">
                                    @{Number(entry.fxRate).toFixed(4)}
                                  </span>
                                )}
                              </div>
                              <div className="text-[11px] text-ink-secondary truncate">
                                {entry.description}
                              </div>
                              <div className="text-[10px] text-ink-muted mt-0.5">
                                {new Date(entry.createdAt).toLocaleString()}
                              </div>
                            </div>
                            <div
                              className={`text-sm font-bold tabular shrink-0 ${
                                entry.direction === 'CREDIT' ? 'text-gain' : 'text-loss'
                              }`}
                            >
                              {entry.direction === 'CREDIT' ? '+' : '-'}
                              {formatMoney(entry.amount, entry.currency)}
                            </div>
                          </div>
                        ))
                      )}
                    </div>
                  )}
                </div>
              )}
            </main>

            {/* MOBILE BOTTOM NAVIGATION (< md) */}
            <nav className="md:hidden fixed bottom-0 inset-x-0 bg-bg-card/95 backdrop-blur-md border-t border-line px-4 py-2.5 flex justify-around safe-bottom z-30">
              {NAV_ITEMS.map(({ id, label, Icon }) => {
                const active = tab === id;
                return (
                  <button
                    key={id}
                    onClick={() => setTab(id)}
                    className={`flex flex-col items-center gap-1 px-3 py-1 rounded-xl transition ${
                      active ? 'text-gain' : 'text-ink-secondary'
                    }`}
                  >
                    <Icon className="w-5 h-5" />
                    <span className="text-[11px] font-semibold">{label}</span>
                  </button>
                );
              })}
            </nav>
          </>
        )}

        {/* Order Sheet / Centered Modal */}
        {orderSheet && (
          <OrderSheet
            stock={orderSheet.stock}
            initialSide={orderSheet.side}
            wallet={
              orderSheet.stock.market === 'SET' || orderSheet.stock.currency === 'THB'
                ? thbWallet
                : usdWallet
            }
            holding={portfolioQ.data?.holdings.find((h) => h.symbol === orderSheet.stock.symbol)}
            onClose={() => setOrderSheet(null)}
            onSuccess={() => {
              setOrderSheet(null);
              showToast('Order submitted via Kafka Saga!');
              refreshAll();
              setSelectedSymbol(null);
              setTab('activity');
              setActivityTab('orders');
            }}
          />
        )}

        {/* Deposit / Withdraw Modal */}
        {cashModal && (
          <CashModal
            mode={cashModal.mode}
            currency={cashModal.currency}
            availableBalance={
              (cashModal.currency === 'THB' ? thbWallet : usdWallet)?.availableBalance ?? 0
            }
            onClose={() => setCashModal(null)}
            onSuccess={() => {
              setCashModal(null);
              showToast(
                cashModal.mode === 'deposit'
                  ? `Deposited ${cashModal.currency}!`
                  : `Withdrew ${cashModal.currency}!`
              );
              refreshAll();
            }}
          />
        )}
        {/* Cancel Order Confirmation Modal */}
        {cancelOrderTarget && (
          <CancelOrderModal
            order={cancelOrderTarget}
            currentPrice={
              cancelOrderTarget.symbol === selectedSymbol
                ? Number(displayPrice)
                : currentPriceMap[cancelOrderTarget.symbol]
            }
            onClose={() => setCancelOrderTarget(null)}
            onConfirm={handleCancelOrder}
          />
        )}
      </div>
    </div>
  );
}
