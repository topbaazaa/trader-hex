import React, { useState } from 'react';
import { ArrowDownLeft, ArrowLeftRight, ArrowUpRight, RefreshCw } from 'lucide-react';
import { api } from '../api';
import { formatMoney } from '../format';
import type { FxRate, Wallet } from '../types';

interface WalletViewProps {
  thbWallet?: Wallet;
  usdWallet?: Wallet;
  fxRate?: FxRate;
  onOpenCash: (mode: 'deposit' | 'withdraw', currency: 'THB' | 'USD') => void;
  onExchangeSuccess: (msg: string) => void;
}

export const WalletView: React.FC<WalletViewProps> = ({
  thbWallet,
  usdWallet,
  fxRate,
  onOpenCash,
  onExchangeSuccess,
}) => {
  const [fromCurrency, setFromCurrency] = useState<'THB' | 'USD'>('THB');
  const [amountStr, setAmountStr] = useState('3400');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const toCurrency: 'THB' | 'USD' = fromCurrency === 'THB' ? 'USD' : 'THB';
  const rate = Number(fxRate?.rate ?? 0);
  const amount = Math.max(0, Number(amountStr) || 0);
  const estimatedReceive =
    rate <= 0
      ? 0
      : fromCurrency === 'THB'
      ? amount / rate
      : amount * rate;

  const sourceWallet = fromCurrency === 'THB' ? thbWallet : usdWallet;
  const maxSource = sourceWallet?.availableBalance ?? 0;

  const handleSwap = () => {
    setFromCurrency(toCurrency);
    setAmountStr(toCurrency === 'THB' ? '3400' : '100');
    setError('');
  };

  const handleConvert = async (e: React.FormEvent) => {
    e.preventDefault();
    if (amount <= 0) return;
    setError('');
    setSubmitting(true);
    try {
      const res = await api.exchange(fromCurrency, toCurrency, amount);
      onExchangeSuccess(
        `Converted ${formatMoney(res.debitedAmount, res.fromCurrency)} → ${formatMoney(
          res.creditedAmount,
          res.toCurrency
        )} @ ${Number(res.fxRate).toFixed(4)}`
      );
    } catch (err: any) {
      setError(err.message || 'FX exchange failed');
    } finally {
      setSubmitting(false);
    }
  };

  const renderWalletCard = (wallet: Wallet | undefined, currency: 'THB' | 'USD', label: string, flag: string) => (
    <div className="rounded-3xl bg-bg-card border border-line p-5 flex flex-col justify-between">
      <div>
        <div className="flex items-center justify-between mb-3">
          <div className="flex items-center gap-2">
            <span className="text-xl">{flag}</span>
            <div>
              <div className="font-bold text-sm">{label}</div>
              <div className="text-[11px] text-ink-secondary">{currency} Wallet</div>
            </div>
          </div>
          <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-bg-elevated border border-line text-ink-secondary">
            {currency}
          </span>
        </div>

        <div className="text-2xl md:text-3xl font-bold tracking-tight tabular">
          {formatMoney(wallet?.availableBalance ?? 0, currency)}
        </div>
        <div className="text-xs text-ink-secondary mt-1 tabular">
          Available • Locked: {formatMoney(wallet?.lockedBalance ?? 0, currency)}
        </div>
      </div>

      <div className="grid grid-cols-2 gap-2.5 mt-5">
        <button
          type="button"
          onClick={() => onOpenCash('deposit', currency)}
          className="flex items-center justify-center gap-1.5 py-2.5 rounded-xl bg-gain text-bg-primary font-bold text-xs hover:brightness-110 transition"
        >
          <ArrowDownLeft className="w-4 h-4" /> Deposit
        </button>
        <button
          type="button"
          onClick={() => onOpenCash('withdraw', currency)}
          className="flex items-center justify-center gap-1.5 py-2.5 rounded-xl bg-bg-primary border border-line text-ink-primary font-bold text-xs hover:bg-bg-elevated transition"
        >
          <ArrowUpRight className="w-4 h-4" /> Withdraw
        </button>
      </div>
    </div>
  );

  return (
    <div className="space-y-6">
      {/* Dual Currency Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {renderWalletCard(thbWallet, 'THB', 'Thai Baht Wallet', '🇹🇭')}
        {renderWalletCard(usdWallet, 'USD', 'US Dollar Wallet', '🇺🇸')}
      </div>

      {/* FX Exchange Card */}
      <section className="rounded-3xl bg-bg-card border border-line p-5 md:p-6 max-w-2xl">
        <div className="flex items-center justify-between mb-4 flex-wrap gap-2">
          <div className="flex items-center gap-2">
            <div className="w-9 h-9 rounded-xl bg-accent/15 border border-accent/30 flex items-center justify-center">
              <ArrowLeftRight className="w-4 h-4 text-accent" />
            </div>
            <div>
              <h2 className="font-bold text-base">FX Exchange (แลกเปลี่ยนเงิน)</h2>
              <p className="text-[11px] text-ink-secondary">
                Server-side live rate via Yahoo Finance &amp; Redis
              </p>
            </div>
          </div>

          <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-bg-primary border border-line text-xs font-bold tabular">
            <RefreshCw className="w-3.5 h-3.5 text-gain" />
            1 USD = {rate > 0 ? rate.toFixed(4) : '—'} THB
          </div>
        </div>

        <form onSubmit={handleConvert} className="space-y-3">
          <div className="bg-bg-primary border border-line rounded-2xl p-4">
            <div className="flex items-center justify-between text-xs text-ink-secondary mb-1.5">
              <span>From ({fromCurrency})</span>
              <button
                type="button"
                onClick={() => setAmountStr(String(Number(maxSource.toFixed(2))))}
                className="tabular hover:text-gain transition"
              >
                Max: {formatMoney(maxSource, fromCurrency)}
              </button>
            </div>
            <div className="flex items-center gap-3">
              <span className="text-lg font-bold shrink-0">{fromCurrency}</span>
              <input
                type="number"
                min="1"
                step="0.01"
                required
                value={amountStr}
                onChange={(e) => setAmountStr(e.target.value)}
                className="w-full bg-transparent text-right text-2xl font-bold tabular outline-none"
              />
            </div>
          </div>

          <div className="flex justify-center -my-1.5 relative z-10">
            <button
              type="button"
              onClick={handleSwap}
              className="p-2.5 rounded-full bg-bg-elevated border border-line text-accent hover:scale-105 transition shadow-lg"
              title="Swap direction"
            >
              <ArrowLeftRight className="w-4 h-4 rotate-90" />
            </button>
          </div>

          <div className="bg-bg-primary border border-line rounded-2xl p-4">
            <div className="flex items-center justify-between text-xs text-ink-secondary mb-1.5">
              <span>Estimated Receive ({toCurrency})</span>
              <span className="tabular">
                Rate: {rate > 0 ? `${rate.toFixed(4)} THB/USD` : 'Loading...'}
              </span>
            </div>
            <div className="flex items-center justify-between gap-3">
              <span className="text-lg font-bold">{toCurrency}</span>
              <span className="text-2xl font-bold tabular text-gain">
                {formatMoney(estimatedReceive, toCurrency)}
              </span>
            </div>
          </div>

          {error && (
            <div className="p-3 rounded-xl bg-loss/10 border border-loss/30 text-loss text-xs">
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={submitting || rate <= 0 || amount <= 0}
            className="w-full py-3.5 rounded-2xl bg-accent text-white font-bold text-sm hover:brightness-110 transition disabled:opacity-50"
          >
            {submitting
              ? 'Converting...'
              : `Convert ${formatMoney(amount, fromCurrency)} to ${toCurrency}`}
          </button>
        </form>
      </section>
    </div>
  );
};
