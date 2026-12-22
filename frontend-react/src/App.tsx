import React, { useMemo, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowDownLeft,
  ArrowLeft,
  ArrowUpRight,
  BarChart3,
  Clock,
  Home,
  LogOut,
  Search,
  Star,
  TrendingDown,
  TrendingUp,
  Wallet as WalletIcon,
} from 'lucide-react';
import { api } from './api';
import { AuthScreen } from './components/AuthScreen';
import { CashModal } from './components/CashModal';
import { OrderSheet } from './components/OrderSheet';
import { StockChart } from './components/StockChart';
import { Sparkline } from './components/Sparkline';
import { formatCompact, formatMoney, formatPct, statusBadgeStyle } from './format';
import { useAuthStore } from './store';
import type { Stock } from './types';

const SAMPLE_TICKERS = ['SET', 'DELTA', 'PTT', 'ADVANC', 'KBANK', 'AAPL', 'NVDA'];

type Tab = 'home' | 'market' | 'activity';

export default function App() {
  const { user, accessToken, clearSession } = useAuthStore();
  const queryClient = useQueryClient();

  const [tab, setTab] = useState<Tab>('home');
  const [selectedSymbol, setSelectedSymbol] = useState<string | null>(null);
  const [rankingTab, setRankingTab] = useState<'gainers' | 'losers' | 'volume'>('gainers');
  const [searchQuery, setSearchQuery] = useState('');
  const [activityTab, setActivityTab] = useState<'orders' | 'ledger'>('orders');
  const [orderSheet, setOrderSheet] = useState<{ stock: Stock; side: 'BUY' | 'SELL' } | null>(null);
  const [cashModal, setCashModal] = useState<'deposit' | 'withdraw' | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(null), 3200);
  };

  const enabled = Boolean(accessToken && user);

  const walletQ = useQuery({
    queryKey: ['wallet'],
    queryFn: api.getWallet,
    enabled,
    refetchInterval: 5000,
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

  if (!accessToken || !user) {
    return <AuthScreen />;
  }

  const totalEquity =
    (portfolioQ.data?.totalMarketValue ?? 0) + (walletQ.data?.totalBalance ?? 0);
  const pnl = portfolioQ.data?.totalUnrealizedPnL ?? 0;
  const pnlPct = portfolioQ.data?.totalUnrealizedPnLPercent ?? 0;
  const isPositive = pnl >= 0;

  const refreshAll = () => {
    queryClient.invalidateQueries({ queryKey: ['wallet'] });
    queryClient.invalidateQueries({ queryKey: ['portfolio'] });
    queryClient.invalidateQueries({ queryKey: ['orders'] });
    queryClient.invalidateQueries({ queryKey: ['ledger'] });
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

  const renderStockRow = (s: Stock) => {
    const pos = Number(s.changePercent) >= 0;
    return (
      <button
        key={s.symbol}
        onClick={() => setSelectedSymbol(s.symbol)}
        className="w-full flex items-center justify-between py-3 px-3 rounded-2xl hover:bg-bg-elevated/70 transition text-left"
      >
        <div className="min-w-0 flex-1 pr-3">
          <div className="flex items-center gap-2">
            <span className="font-bold text-sm">{s.symbol}</span>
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
          <div className="text-sm font-bold tabular">{formatMoney(s.price)}</div>
          <div className={`text-xs font-semibold tabular ${pos ? 'text-gain' : 'text-loss'}`}>
            {formatPct(s.changePercent)}
          </div>
        </div>
      </button>
    );
  };

  return (
    <div className="min-h-screen bg-bg-primary text-ink-primary flex justify-center">
      <div className="w-full max-w-lg min-h-screen flex flex-col relative pb-20">
        {/* Top Toast */}
        {toast && (
          <div className="fixed top-4 left-1/2 -translate-x-1/2 z-50 px-4 py-2 rounded-full bg-bg-elevated border border-line text-xs font-semibold shadow-xl">
            {toast}
          </div>
        )}

        {/* STOCK DETAIL VIEW */}
        {selectedSymbol ? (
          <div className="flex-1 flex flex-col">
            <header className="flex items-center justify-between p-4 sticky top-0 bg-bg-primary/90 backdrop-blur-md z-20">
              <button
                onClick={() => setSelectedSymbol(null)}
                className="p-2 rounded-full bg-bg-card border border-line"
              >
                <ArrowLeft className="w-5 h-5" />
              </button>
              <div className="text-center">
                <div className="font-bold text-base flex items-center justify-center gap-1.5 flex-wrap">
                  <span>{selectedSymbol}</span>
                  {detailSigns.map((sign) => (
                    <span
                      key={sign}
                      className={`text-[10px] font-bold px-1.5 py-0.5 rounded border ${statusBadgeStyle(
                        sign === 'H' || sign === 'SP' || sign === 'P' ? 'HALT' : sign === 'XD' ? 'XD' : 'CASH_BALANCE'
                      )}`}
                    >
                      {sign}
                    </span>
                  ))}
                  {detailStock && detailSigns.length === 0 && detailStock.status !== 'ACTIVE' && (
                    <span
                      className={`text-[10px] px-1.5 py-0.5 rounded border ${statusBadgeStyle(
                        detailStock.status
                      )}`}
                    >
                      {detailStock.status === 'CASH_BALANCE' ? 'CASH' : detailStock.status}
                    </span>
                  )}
                </div>
                <div className="text-[11px] text-ink-secondary">
                  {detailStock?.name ?? (liveQuote ? `Live Quote (${displayCurrency})` : 'Loading...')}
                </div>
              </div>
              {detailStock ? (
                <button
                  onClick={() => toggleWatchlist(detailStock.symbol)}
                  className="p-2 rounded-full bg-bg-card border border-line"
                >
                  <Star
                    className={`w-5 h-5 ${
                      watchlistSet.has(detailStock.symbol)
                        ? 'fill-amber-400 text-amber-400'
                        : 'text-ink-secondary'
                    }`}
                  />
                </button>
              ) : (
                <div className="w-9 h-9" />
              )}
            </header>

            <div className="px-4 space-y-4">
              {/* Quick ticker switcher */}
              <div className="flex gap-1.5 overflow-x-auto pb-1">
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

              <div>
                <div className="text-3xl font-bold tabular">
                  {externalQuoteQ.isLoading && !detailStock
                    ? '—'
                    : formatMoney(displayPrice, displayCurrency)}
                </div>
                <div
                  className={`inline-flex items-center gap-1 text-sm font-semibold mt-1 tabular ${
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
                {liveQuote && (
                  <span className="ml-2 text-[10px] font-semibold px-2 py-0.5 rounded-full bg-bg-elevated text-ink-secondary border border-line">
                    Live • {liveQuote.currency}
                  </span>
                )}
              </div>

              <StockChart symbol={selectedSymbol} positive={detailPositive} />

              <div className="grid grid-cols-2 gap-3">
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
                {detailStock && (
                  <>
                    <div className="p-3.5 rounded-2xl bg-bg-card border border-line">
                      <div className="text-[11px] text-ink-secondary">Trading Status</div>
                      <div className="font-bold text-sm mt-0.5">
                        {detailStock.tradingStatus ?? detailStock.status}
                        {detailStock.cashBalanceOnly ? ' (Cash Balance)' : ''}
                      </div>
                    </div>
                    <div className="p-3.5 rounded-2xl bg-bg-card border border-line">
                      <div className="text-[11px] text-ink-secondary">Sector</div>
                      <div className="font-bold text-sm mt-0.5">{detailStock.sector}</div>
                    </div>
                  </>
                )}
              </div>

              {detailHolding && (
                <div className="p-4 rounded-2xl bg-bg-card border border-line space-y-2">
                  <div className="text-xs font-bold text-ink-secondary uppercase tracking-wider">
                    Your Position
                  </div>
                  <div className="grid grid-cols-3 gap-2 text-xs">
                    <div>
                      <div className="text-ink-secondary">Shares</div>
                      <div className="font-bold text-sm tabular">
                        {Number(detailHolding.totalQuantity).toFixed(2)}
                      </div>
                    </div>
                    <div>
                      <div className="text-ink-secondary">Avg Cost</div>
                      <div className="font-bold text-sm tabular">
                        {formatMoney(detailHolding.averageCost)}
                      </div>
                    </div>
                    <div className="text-right">
                      <div className="text-ink-secondary">P&L</div>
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

            {/* Sticky Buy / Sell Bar */}
            {detailStock ? (
              <div className="fixed bottom-0 left-1/2 -translate-x-1/2 w-full max-w-lg p-4 bg-bg-primary/95 backdrop-blur-md border-t border-line grid grid-cols-2 gap-3 safe-bottom z-30">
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
            ) : (
              <div className="fixed bottom-0 left-1/2 -translate-x-1/2 w-full max-w-lg p-3.5 bg-bg-primary/95 backdrop-blur-md border-t border-line text-center text-xs text-ink-secondary safe-bottom z-30">
                Viewing live market chart from Yahoo Finance ({selectedSymbol}) — view-only ticker
              </div>
            )}
          </div>
        ) : (
          <>
            {/* Top App Header */}
            <header className="flex items-center justify-between px-4 pt-5 pb-3">
              <div>
                <p className="text-xs text-ink-secondary">Welcome back,</p>
                <h1 className="text-lg font-bold tracking-tight">{user.fullName}</h1>
              </div>
              <button
                onClick={handleLogout}
                title="Logout"
                className="p-2.5 rounded-full bg-bg-card border border-line text-ink-secondary hover:text-loss transition"
              >
                <LogOut className="w-4 h-4" />
              </button>
            </header>

            <main className="px-4 space-y-5 flex-1">
              {/* HOME TAB */}
              {tab === 'home' && (
                <>
                  <section className="rounded-3xl bg-gradient-to-br from-bg-card to-bg-elevated border border-line p-5">
                    <div className="flex items-center justify-between text-xs text-ink-secondary mb-1">
                      <span>Total Portfolio Value</span>
                      <span className="inline-flex items-center gap-1">
                        <WalletIcon className="w-3.5 h-3.5" />
                        Cash {formatMoney(walletQ.data?.availableBalance ?? 0)}
                      </span>
                    </div>
                    <div className="text-3xl font-bold tracking-tight tabular">
                      {formatMoney(totalEquity)}
                    </div>
                    <div className="flex items-center gap-2 mt-2">
                      <span
                        className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold tabular ${
                          isPositive ? 'bg-gain/15 text-gain' : 'bg-loss/15 text-loss'
                        }`}
                      >
                        {isPositive ? (
                          <TrendingUp className="w-3.5 h-3.5" />
                        ) : (
                          <TrendingDown className="w-3.5 h-3.5" />
                        )}
                        {formatMoney(pnl)} ({formatPct(pnlPct)})
                      </span>
                      {(walletQ.data?.lockedBalance ?? 0) > 0 && (
                        <span className="text-[11px] text-ink-secondary tabular">
                          Locked: {formatMoney(walletQ.data?.lockedBalance)}
                        </span>
                      )}
                    </div>

                    <div className="grid grid-cols-2 gap-2.5 mt-4">
                      <button
                        onClick={() => setCashModal('deposit')}
                        className="flex items-center justify-center gap-1.5 py-2.5 rounded-xl bg-gain text-bg-primary font-bold text-xs"
                      >
                        <ArrowDownLeft className="w-4 h-4" /> Deposit
                      </button>
                      <button
                        onClick={() => setCashModal('withdraw')}
                        className="flex items-center justify-center gap-1.5 py-2.5 rounded-xl bg-bg-primary border border-line text-ink-primary font-bold text-xs"
                      >
                        <ArrowUpRight className="w-4 h-4" /> Withdraw
                      </button>
                    </div>
                  </section>

                  {/* Holdings */}
                  <section>
                    <div className="flex items-center justify-between mb-2">
                      <h2 className="text-sm font-bold">My Holdings</h2>
                      <span className="text-xs text-ink-secondary">
                        {portfolioQ.data?.holdings.length ?? 0} assets
                      </span>
                    </div>
                    <div className="bg-bg-card border border-line rounded-3xl p-2 divide-y divide-line/60">
                      {(portfolioQ.data?.holdings ?? []).length === 0 ? (
                        <div className="p-5 text-center text-xs text-ink-secondary">
                          No holdings yet. Explore the Market tab to place your first trade!
                        </div>
                      ) : (
                        portfolioQ.data!.holdings.map((h) => (
                          <button
                            key={h.symbol}
                            onClick={() => setSelectedSymbol(h.symbol)}
                            className="w-full flex items-center justify-between p-3 hover:bg-bg-elevated/60 rounded-2xl transition text-left"
                          >
                            <div>
                              <div className="font-bold text-sm">{h.symbol}</div>
                              <div className="text-xs text-ink-secondary tabular">
                                {Number(h.totalQuantity).toFixed(2)} shares • Avg{' '}
                                {formatMoney(h.averageCost)}
                              </div>
                            </div>
                            <div className="text-right">
                              <div className="font-bold text-sm tabular">
                                {formatMoney(h.marketValue)}
                              </div>
                              <div
                                className={`text-xs font-semibold tabular ${
                                  h.unrealizedPnL >= 0 ? 'text-gain' : 'text-loss'
                                }`}
                              >
                                {formatPct(h.unrealizedPnLPercent)}
                              </div>
                            </div>
                          </button>
                        ))
                      )}
                    </div>
                  </section>

                  {/* Watchlist */}
                  <section>
                    <div className="flex items-center justify-between mb-2">
                      <h2 className="text-sm font-bold">Watchlist</h2>
                      <button
                        onClick={() => setTab('market')}
                        className="text-xs font-semibold text-gain"
                      >
                        Explore All
                      </button>
                    </div>
                    <div className="bg-bg-card border border-line rounded-3xl p-1">
                      {(watchlistQ.data ?? []).length === 0 ? (
                        <div className="p-5 text-center text-xs text-ink-secondary">
                          Star stocks in Market to pin them here.
                        </div>
                      ) : (
                        watchlistQ.data!.map(renderStockRow)
                      )}
                    </div>
                  </section>
                </>
              )}

              {/* MARKET TAB */}
              {tab === 'market' && (
                <>
                  <div className="space-y-2.5">
                    <form
                      onSubmit={(e) => {
                        e.preventDefault();
                        const trimmed = searchQuery.trim().toUpperCase();
                        if (trimmed) setSelectedSymbol(trimmed);
                      }}
                      className="relative"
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
                      <span className="text-[10px] font-semibold text-ink-muted shrink-0 uppercase">Live:</span>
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
                    {searchQuery.trim() && (
                      <button
                        type="button"
                        onClick={() => setSelectedSymbol(searchQuery.trim().toUpperCase())}
                        className="w-full py-2.5 rounded-2xl bg-accent/15 border border-accent/30 text-accent text-xs font-bold hover:bg-accent/20 transition"
                      >
                        Open Live Yahoo Chart for &ldquo;{searchQuery.trim().toUpperCase()}&rdquo;
                      </button>
                    )}
                  </div>

                  {!searchQuery && (
                    <section>
                      <div className="flex gap-2 mb-3">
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
                      <div className="bg-bg-card border border-line rounded-3xl p-1">
                        {(rankingsQ.data ?? []).slice(0, 5).map(renderStockRow)}
                      </div>
                    </section>
                  )}

                  <section>
                    <h2 className="text-sm font-bold mb-2">
                      {searchQuery ? 'Search Results' : 'All Markets'}
                    </h2>
                    <div className="bg-bg-card border border-line rounded-3xl p-1">
                      {(stocksQ.data ?? []).length === 0 ? (
                        <div className="p-5 text-center text-xs text-ink-secondary">
                          No matching stocks found.
                        </div>
                      ) : (
                        stocksQ.data!.map(renderStockRow)
                      )}
                    </div>
                  </section>
                </>
              )}

              {/* ACTIVITY TAB */}
              {tab === 'activity' && (
                <>
                  <div className="grid grid-cols-2 bg-bg-card p-1 rounded-2xl border border-line">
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
                    <div className="space-y-2.5">
                      {(ordersQ.data ?? []).length === 0 ? (
                        <div className="p-8 bg-bg-card border border-line rounded-3xl text-center text-xs text-ink-secondary">
                          No orders placed yet.
                        </div>
                      ) : (
                        ordersQ.data!.map((o) => (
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
                                <span className="text-[11px] text-ink-secondary">{o.orderType}</span>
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
                                Qty {Number(o.quantity).toFixed(2)} @{' '}
                                {formatMoney(o.executedPrice ?? o.limitPrice ?? o.estimatedPrice)}
                              </span>
                              <span className="text-ink-primary font-semibold">
                                Total {formatMoney(o.totalAmount)}
                              </span>
                            </div>

                            {o.rejectReason && (
                              <p className="text-[11px] text-loss">{o.rejectReason}</p>
                            )}

                            {(o.status === 'OPEN' || o.status === 'PENDING') && (
                              <button
                                onClick={() => handleCancelOrder(o.id)}
                                className="text-xs font-semibold text-loss hover:underline"
                              >
                                Cancel Order
                              </button>
                            )}
                          </div>
                        ))
                      )}
                    </div>
                  ) : (
                    <div className="bg-bg-card border border-line rounded-3xl divide-y divide-line/60">
                      {(ledgerQ.data ?? []).length === 0 ? (
                        <div className="p-8 text-center text-xs text-ink-secondary">
                          No ledger entries yet.
                        </div>
                      ) : (
                        ledgerQ.data!.map((entry) => (
                          <div key={entry.id} className="p-3.5 flex items-center justify-between">
                            <div>
                              <div className="text-xs font-bold">{entry.entryType}</div>
                              <div className="text-[11px] text-ink-secondary">
                                {entry.description}
                              </div>
                              <div className="text-[10px] text-ink-muted mt-0.5">
                                {new Date(entry.createdAt).toLocaleString()}
                              </div>
                            </div>
                            <div
                              className={`text-sm font-bold tabular ${
                                entry.direction === 'CREDIT' ? 'text-gain' : 'text-loss'
                              }`}
                            >
                              {entry.direction === 'CREDIT' ? '+' : '-'}
                              {formatMoney(entry.amount)}
                            </div>
                          </div>
                        ))
                      )}
                    </div>
                  )}
                </>
              )}
            </main>

            {/* Bottom Navigation */}
            <nav className="fixed bottom-0 left-1/2 -translate-x-1/2 w-full max-w-lg bg-bg-card/95 backdrop-blur-md border-t border-line px-6 py-2.5 flex justify-around safe-bottom z-30">
              {([
                { id: 'home', label: 'Portfolio', Icon: Home },
                { id: 'market', label: 'Markets', Icon: BarChart3 },
                { id: 'activity', label: 'Activity', Icon: Clock },
              ] as const).map(({ id, label, Icon }) => {
                const active = tab === id;
                return (
                  <button
                    key={id}
                    onClick={() => setTab(id)}
                    className={`flex flex-col items-center gap-1 px-4 py-1 rounded-xl transition ${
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

        {/* Fast Order Bottom Sheet */}
        {orderSheet && (
          <OrderSheet
            stock={orderSheet.stock}
            initialSide={orderSheet.side}
            wallet={walletQ.data}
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
            mode={cashModal}
            availableBalance={walletQ.data?.availableBalance ?? 0}
            onClose={() => setCashModal(null)}
            onSuccess={() => {
              setCashModal(null);
              showToast(cashModal === 'deposit' ? 'Funds deposited!' : 'Funds withdrawn!');
              refreshAll();
            }}
          />
        )}
      </div>
    </div>
  );
}
