import React, { useEffect, useState } from 'react';
import { Lock, Minus, Plus, X } from 'lucide-react';
import { api } from '../api';
import { formatMoney } from '../format';
import type { Holding, Stock, Wallet } from '../types';

interface OrderSheetProps {
  stock: Stock;
  initialSide: 'BUY' | 'SELL';
  wallet?: Wallet;
  holding?: Holding;
  onClose: () => void;
  onSuccess: () => void;
}

const FEE_RATE = 0.0015;

function getTickSize(price: number, isSet: boolean): number {
  if (!isSet) return price >= 100 ? 0.5 : 0.1;
  if (price >= 400) return 2;
  if (price >= 200) return 1;
  if (price >= 100) return 0.5;
  if (price >= 25) return 0.25;
  if (price >= 10) return 0.1;
  if (price >= 5) return 0.05;
  return 0.02;
}

export const OrderSheet: React.FC<OrderSheetProps> = ({
  stock,
  initialSide,
  wallet,
  holding,
  onClose,
  onSuccess,
}) => {
  const isSet = stock.market === 'SET' || stock.currency === 'THB';
  const currency = isSet ? 'THB' : 'USD';
  const tickSize = getTickSize(stock.price, isSet);

  const [side, setSide] = useState<'BUY' | 'SELL'>(initialSide);
  const [orderType, setOrderType] = useState<'MARKET' | 'LIMIT'>('MARKET');
  // SET uses integer board lots (multiple of 100); US uses USD amount (fractional shares)
  const [setQty, setSetQty] = useState(100);
  const [amountUsdStr, setAmountUsdStr] = useState('100');
  const [limitPriceStr, setLimitPriceStr] = useState(stock.price.toFixed(2));
  const [pin, setPin] = useState('');
  const [step, setStep] = useState<'order' | 'pin'>('order');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    setLimitPriceStr(stock.price.toFixed(2));
  }, [stock.symbol]);

  const parsedLimitPrice = Number(limitPriceStr);
  const validLimitPrice = orderType === 'MARKET' || (Number.isFinite(parsedLimitPrice) && parsedLimitPrice > 0);
  const effectivePrice = orderType === 'LIMIT' ? parsedLimitPrice || 0 : stock.price;
  const amountUsd = Math.max(0, Number(amountUsdStr) || 0);
  const computedQuantity = isSet
    ? setQty
    : effectivePrice > 0
    ? Math.floor((amountUsd / effectivePrice) * 1e8) / 1e8
    : 0;

  const gross = isSet ? setQty * effectivePrice : amountUsd;
  const fee = gross * FEE_RATE;
  const total = side === 'BUY' ? gross + fee : Math.max(0, gross - fee);

  const adjustLimitPrice = (delta: number) => {
    const base = Number.isFinite(parsedLimitPrice) && parsedLimitPrice > 0 ? parsedLimitPrice : stock.price;
    const next = Math.max(tickSize, base + delta);
    setLimitPriceStr(next.toFixed(2));
  };

  const adjustSetLot = (delta: number) => {
    setSetQty((prev) => Math.max(100, prev + delta));
  };

  const applyUsPct = (pct: number) => {
    if (side === 'BUY') {
      const avail = wallet?.availableBalance ?? 0;
      const budget = (avail * pct) / (1 + FEE_RATE);
      setAmountUsdStr(budget > 0 ? budget.toFixed(2) : '0');
    } else {
      const availShares = holding?.quantity ?? 0;
      const estVal = availShares * effectivePrice * pct;
      setAmountUsdStr(estVal > 0 ? estVal.toFixed(2) : '0');
    }
  };

  const applySetPct = (pct: number) => {
    if (side === 'BUY') {
      const avail = wallet?.availableBalance ?? 0;
      const rawShares = Math.floor((avail * pct) / (effectivePrice * (1 + FEE_RATE)));
      const lots = Math.max(100, Math.floor(rawShares / 100) * 100);
      setSetQty(lots);
    } else {
      const availShares = Math.floor(holding?.quantity ?? 0);
      const lots = Math.max(100, Math.floor((availShares * pct) / 100) * 100);
      setSetQty(lots);
    }
  };

  const handleConfirm = async () => {
    if (pin.length !== 6) {
      setError('Enter your 6-digit Trading PIN');
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      await api.placeOrder({
        symbol: stock.symbol,
        side,
        orderType,
        quantity: isSet ? setQty : undefined,
        amountUsd: !isSet ? amountUsd : undefined,
        limitPrice: orderType === 'LIMIT' ? Number(limitPriceStr) : undefined,
        tradingPin: pin,
      });
      onSuccess();
    } catch (err: any) {
      setError(err.message || 'Failed to place order');
    } finally {
      setSubmitting(false);
    }
  };

  const isHalted = stock.tradingStatus ? stock.tradingStatus !== 'ACTIVE' : stock.status === 'HALT';
  const accentBtn = side === 'BUY' ? 'bg-gain text-bg-primary' : 'bg-loss text-white';

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-end md:items-center justify-center md:p-4">
      <div className="w-full max-w-lg md:max-w-md bg-bg-card border-t md:border border-line rounded-t-3xl md:rounded-3xl p-5 md:p-6 safe-bottom animate-slide-up md:shadow-2xl">
        <div className="flex items-center justify-between mb-4">
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-lg font-bold">
                {side} {stock.symbol}
              </h2>
              <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-bg-elevated border border-line text-ink-secondary">
                {isSet ? 'SET • THB' : 'US • USD'}
              </span>
            </div>
            <p className="text-xs text-ink-secondary tabular mt-0.5">
              Market Price: {formatMoney(stock.price, currency)}
            </p>
          </div>
          <button onClick={onClose} className="p-2 rounded-full bg-bg-elevated text-ink-secondary">
            <X className="w-5 h-5" />
          </button>
        </div>

        {step === 'order' ? (
          <div className="space-y-4">
            <div className="grid grid-cols-2 bg-bg-primary p-1 rounded-xl border border-line">
              {(['BUY', 'SELL'] as const).map((s) => (
                <button
                  key={s}
                  onClick={() => setSide(s)}
                  className={`py-2 rounded-lg text-sm font-bold transition ${
                    side === s
                      ? s === 'BUY'
                        ? 'bg-gain/20 text-gain'
                        : 'bg-loss/20 text-loss'
                      : 'text-ink-secondary'
                  }`}
                >
                  {s}
                </button>
              ))}
            </div>

            <div className="grid grid-cols-2 bg-bg-primary p-1 rounded-xl border border-line">
              {(['MARKET', 'LIMIT'] as const).map((t) => (
                <button
                  key={t}
                  type="button"
                  onClick={() => {
                    setOrderType(t);
                    if (t === 'LIMIT' && (!parsedLimitPrice || parsedLimitPrice <= 0)) {
                      setLimitPriceStr(stock.price.toFixed(2));
                    }
                  }}
                  className={`py-2 rounded-lg text-xs font-bold transition ${
                    orderType === t
                      ? 'bg-accent/20 text-accent'
                      : 'text-ink-secondary hover:text-ink-primary'
                  }`}
                >
                  {t === 'MARKET' ? 'Market' : 'Limit'}
                </button>
              ))}
            </div>

            {orderType === 'LIMIT' && (
              <div>
                <div className="flex justify-between text-xs text-ink-secondary mb-1">
                  <span>Limit Price ({currency})</span>
                  <button
                    type="button"
                    onClick={() => setLimitPriceStr(stock.price.toFixed(2))}
                    className="text-accent font-semibold hover:underline tabular"
                  >
                    Use Market: {formatMoney(stock.price, currency)}
                  </button>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => adjustLimitPrice(-tickSize)}
                    className="p-3 rounded-xl bg-bg-elevated border border-line text-ink-primary hover:border-accent transition"
                    title={`-${tickSize}`}
                  >
                    <Minus className="w-4 h-4" />
                  </button>
                  <input
                    type="number"
                    min="0.01"
                    step={tickSize}
                    value={limitPriceStr}
                    onChange={(e) => setLimitPriceStr(e.target.value)}
                    className="flex-1 text-center bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-base font-bold tabular outline-none focus:border-accent"
                  />
                  <button
                    type="button"
                    onClick={() => adjustLimitPrice(tickSize)}
                    className="p-3 rounded-xl bg-bg-elevated border border-line text-ink-primary hover:border-accent transition"
                    title={`+${tickSize}`}
                  >
                    <Plus className="w-4 h-4" />
                  </button>
                </div>
                <p className="text-[11px] text-ink-muted mt-1 px-1">
                  {side === 'BUY'
                    ? 'จับคู่อัตโนมัติเมื่อราคาตลาด ≤ Limit Price (คืนส่วนต่างหากซื้อได้ถูกกว่า)'
                    : 'จับคู่อัตโนมัติเมื่อราคาตลาด ≥ Limit Price'}
                </p>
              </div>
            )}

            {isSet ? (
              <div>
                <div className="flex justify-between text-xs text-ink-secondary mb-1">
                  <span>Quantity (Board Lot ×100)</span>
                  <span className="tabular">
                    {side === 'BUY'
                      ? `THB Wallet: ${formatMoney(wallet?.availableBalance ?? 0, 'THB')}`
                      : `Owned: ${Math.floor(holding?.quantity ?? 0)}`}
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => adjustSetLot(-100)}
                    className="p-3 rounded-xl bg-bg-elevated border border-line text-ink-primary hover:border-gain transition"
                  >
                    <Minus className="w-4 h-4" />
                  </button>
                  <input
                    type="number"
                    step="100"
                    min="100"
                    value={setQty}
                    onChange={(e) => setSetQty(Math.max(0, Math.floor(Number(e.target.value) || 0)))}
                    className="flex-1 text-center bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-base font-bold tabular outline-none focus:border-accent"
                  />
                  <button
                    type="button"
                    onClick={() => adjustSetLot(100)}
                    className="p-3 rounded-xl bg-bg-elevated border border-line text-ink-primary hover:border-gain transition"
                  >
                    <Plus className="w-4 h-4" />
                  </button>
                </div>
                <div className="grid grid-cols-3 gap-2 mt-2">
                  {[0.25, 0.5, 1].map((pct) => (
                    <button
                      key={pct}
                      type="button"
                      onClick={() => applySetPct(pct)}
                      className="py-1.5 rounded-lg bg-bg-elevated text-xs font-semibold text-ink-secondary hover:text-ink-primary transition"
                    >
                      {pct * 100}%
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              <div>
                <div className="flex justify-between text-xs text-ink-secondary mb-1">
                  <span>Order Amount (USD)</span>
                  <span className="tabular">
                    {side === 'BUY'
                      ? `USD Wallet: ${formatMoney(wallet?.availableBalance ?? 0, 'USD')}`
                      : `Owned: ${Number(holding?.quantity ?? 0).toFixed(4)} sh`}
                  </span>
                </div>
                <input
                  type="number"
                  step="0.01"
                  min="1"
                  value={amountUsdStr}
                  onChange={(e) => setAmountUsdStr(e.target.value)}
                  className="w-full bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-base font-bold tabular outline-none focus:border-accent"
                />
                <div className="flex justify-between text-[11px] text-ink-secondary mt-1.5 px-1 tabular">
                  <span>Est. Fractional Shares</span>
                  <span className="font-bold text-accent">{computedQuantity.toFixed(8)} shares</span>
                </div>
                <div className="grid grid-cols-3 gap-2 mt-2">
                  {[50, 100, 500].map((v) => (
                    <button
                      key={v}
                      type="button"
                      onClick={() => setAmountUsdStr(String(v))}
                      className="py-1.5 rounded-lg bg-bg-elevated text-xs font-semibold text-ink-secondary hover:text-ink-primary transition"
                    >
                      ${v}
                    </button>
                  ))}
                </div>
                <div className="grid grid-cols-3 gap-2 mt-1.5">
                  {[0.25, 0.5, 1].map((pct) => (
                    <button
                      key={pct}
                      type="button"
                      onClick={() => applyUsPct(pct)}
                      className="py-1 rounded-lg bg-bg-primary border border-line text-[11px] font-semibold text-ink-secondary hover:text-ink-primary transition"
                    >
                      {pct * 100}%
                    </button>
                  ))}
                </div>
              </div>
            )}

            <div className="rounded-2xl bg-bg-primary border border-line p-3.5 space-y-1.5 text-xs">
              <div className="flex justify-between">
                <span className="text-ink-secondary">
                  {isSet ? `${setQty} shares × ${formatMoney(effectivePrice, 'THB')}` : 'Order Amount'}
                </span>
                <span className="tabular">{formatMoney(gross, currency)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-secondary">Commission Fee (0.15%)</span>
                <span className="tabular">{formatMoney(fee, currency)}</span>
              </div>
              <div className="border-t border-line pt-1.5 flex justify-between font-bold text-sm">
                <span>
                  {orderType === 'LIMIT' && side === 'BUY'
                    ? `Estimated Total Locked (${currency})`
                    : orderType === 'LIMIT' && side === 'SELL'
                    ? `Est. Net Proceeds (${currency})`
                    : side === 'BUY'
                    ? `Total Debit (${currency})`
                    : `Net Proceeds (${currency})`}
                </span>
                <span className="tabular">{formatMoney(total, currency)}</span>
              </div>
              {orderType === 'LIMIT' && side === 'SELL' && (
                <div className="flex justify-between text-[11px] text-amber-400">
                  <span>Shares to Lock</span>
                  <span className="tabular font-semibold">
                    {isSet ? `${setQty} sh` : `${computedQuantity.toFixed(6)} sh`}
                  </span>
                </div>
              )}
            </div>

            {orderType === 'LIMIT' && !validLimitPrice && (
              <div className="p-2.5 rounded-xl bg-loss/10 border border-loss/30 text-loss text-xs">
                Limit price must be greater than zero.
              </div>
            )}

            {isSet && (setQty <= 0 || setQty % 100 !== 0) && (
              <div className="p-2.5 rounded-xl bg-loss/10 border border-loss/30 text-loss text-xs">
                SET stock orders must be in multiples of 100 shares (Board Lot).
              </div>
            )}

            {isHalted && (
              <div className="p-3 rounded-xl bg-loss/10 border border-loss/30 text-loss text-xs">
                Trading for {stock.symbol} is currently HALTED.
              </div>
            )}

            <button
              disabled={
                isHalted ||
                !validLimitPrice ||
                computedQuantity <= 0 ||
                (isSet && setQty % 100 !== 0)
              }
              onClick={() => {
                setError('');
                setStep('pin');
              }}
              className={`w-full py-3.5 rounded-2xl font-bold text-sm transition disabled:opacity-40 ${accentBtn}`}
            >
              Review {side} Order
            </button>
          </div>
        ) : (
          <div className="space-y-4">
            <div className="text-center py-2">
              <div className="w-12 h-12 mx-auto mb-3 rounded-2xl bg-accent/15 border border-accent/30 flex items-center justify-center">
                <Lock className="w-6 h-6 text-accent" />
              </div>
              <h3 className="font-bold text-base">Confirm with Trading PIN</h3>
              <p className="text-xs text-ink-secondary mt-1 tabular">
                {side} {isSet ? `${setQty} sh` : `${computedQuantity.toFixed(6)} sh`} {stock.symbol} •{' '}
                Total {formatMoney(total, currency)}
              </p>
            </div>

            <input
              autoFocus
              type="password"
              inputMode="numeric"
              maxLength={6}
              value={pin}
              onChange={(e) => setPin(e.target.value.replace(/\D/g, ''))}
              placeholder="••••••"
              className="w-full text-center tracking-[0.6em] text-2xl font-bold bg-bg-primary border border-line rounded-2xl py-3.5 outline-none focus:border-gain"
            />
            <p className="text-[11px] text-center text-ink-muted">Demo PIN: 123456</p>

            {error && (
              <div className="p-3 rounded-xl bg-loss/10 border border-loss/30 text-loss text-xs">{error}</div>
            )}

            <div className="grid grid-cols-3 gap-2">
              <button
                onClick={() => setStep('order')}
                className="py-3.5 rounded-2xl bg-bg-elevated text-sm font-semibold text-ink-secondary"
              >
                Back
              </button>
              <button
                disabled={submitting || pin.length !== 6}
                onClick={handleConfirm}
                className={`col-span-2 py-3.5 rounded-2xl font-bold text-sm disabled:opacity-50 ${accentBtn}`}
              >
                {submitting ? 'Submitting...' : `Confirm ${side}`}
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
