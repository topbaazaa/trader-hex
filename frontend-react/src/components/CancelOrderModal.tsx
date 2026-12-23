import React, { useState } from 'react';
import { AlertTriangle, X } from 'lucide-react';
import { formatMoney } from '../format';
import type { Order } from '../types';

interface CancelOrderModalProps {
  order: Order;
  currentPrice?: number;
  onClose: () => void;
  onConfirm: (orderId: string) => Promise<void>;
}

function formatQty(order: Order): string {
  const n = Number(order.quantity ?? 0);
  return order.market === 'SET' ? `${Math.floor(n).toLocaleString('en-US')} sh` : `${n.toFixed(6).replace(/0+$/, '').replace(/\.$/, '')} sh`;
}

export const CancelOrderModal: React.FC<CancelOrderModalProps> = ({
  order,
  currentPrice,
  onClose,
  onConfirm,
}) => {
  const [loading, setLoading] = useState(false);

  const handleConfirm = async () => {
    setLoading(true);
    try {
      await onConfirm(order.id);
      onClose();
    } finally {
      setLoading(false);
    }
  };

  const isBuy = order.side === 'BUY';
  const refPrice = order.limitPrice ?? order.estimatedPrice;

  return (
    <div className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-sm bg-bg-card border border-line rounded-3xl p-5 space-y-4 shadow-2xl">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <div className="w-10 h-10 rounded-2xl bg-loss/15 border border-loss/30 flex items-center justify-center shrink-0">
              <AlertTriangle className="w-5 h-5 text-loss" />
            </div>
            <div>
              <h3 className="text-base font-bold">Cancel Order?</h3>
              <p className="text-xs text-ink-secondary">
                {isBuy ? 'ปลดล็อกเงินสดคืนเข้ากระเป๋า' : 'ปลดล็อกหุ้นคืนเข้าพอร์ต'}ทันที
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-full bg-bg-elevated text-ink-secondary hover:text-ink-primary"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="rounded-2xl bg-bg-primary border border-line p-3.5 space-y-2 text-xs tabular">
          <div className="flex justify-between items-center">
            <span className="text-ink-secondary">Order</span>
            <span className="font-bold flex items-center gap-1.5">
              <span
                className={`text-[10px] px-1.5 py-0.5 rounded ${
                  isBuy ? 'bg-gain/15 text-gain' : 'bg-loss/15 text-loss'
                }`}
              >
                {order.side}
              </span>
              {order.symbol} ({order.orderType})
            </span>
          </div>
          <div className="flex justify-between">
            <span className="text-ink-secondary">Limit / Order Price</span>
            <span className="font-semibold text-accent">{formatMoney(refPrice, order.currency)}</span>
          </div>
          {currentPrice !== undefined && currentPrice > 0 && (
            <div className="flex justify-between">
              <span className="text-ink-secondary">Current Market Price</span>
              <span className="font-semibold">{formatMoney(currentPrice, order.currency)}</span>
            </div>
          )}
          <div className="flex justify-between">
            <span className="text-ink-secondary">Quantity</span>
            <span className="font-semibold">{formatQty(order)}</span>
          </div>
          <div className="border-t border-line pt-2 flex justify-between font-bold">
            <span>{isBuy ? 'Funds to Unlock' : 'Shares to Unlock'}</span>
            <span className="text-gain">
              {isBuy ? formatMoney(order.totalAmount, order.currency) : formatQty(order)}
            </span>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-2.5">
          <button
            type="button"
            disabled={loading}
            onClick={onClose}
            className="py-3 rounded-2xl bg-bg-elevated border border-line text-sm font-semibold text-ink-secondary hover:text-ink-primary transition"
          >
            Keep Order
          </button>
          <button
            type="button"
            disabled={loading}
            onClick={handleConfirm}
            className="py-3 rounded-2xl bg-loss text-white text-sm font-bold hover:brightness-110 disabled:opacity-50 transition"
          >
            {loading ? 'Cancelling...' : 'Confirm Cancel'}
          </button>
        </div>
      </div>
    </div>
  );
};
