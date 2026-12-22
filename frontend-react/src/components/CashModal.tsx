import React, { useState } from 'react';
import { X } from 'lucide-react';
import { api } from '../api';
import { formatMoney } from '../format';

interface CashModalProps {
  mode: 'deposit' | 'withdraw';
  availableBalance: number;
  onClose: () => void;
  onSuccess: () => void;
}

export const CashModal: React.FC<CashModalProps> = ({ mode, availableBalance, onClose, onSuccess }) => {
  const [amount, setAmount] = useState('1000');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const val = Number(amount);
      if (mode === 'deposit') {
        await api.deposit(val, 'Quick app deposit');
      } else {
        await api.withdraw(val, 'Quick app withdrawal');
      }
      onSuccess();
    } catch (err: any) {
      setError(err.message || 'Transaction failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-sm bg-bg-card border border-line rounded-3xl p-5">
        <div className="flex items-center justify-between mb-4">
          <h3 className="text-lg font-bold capitalize">{mode} Cash</h3>
          <button onClick={onClose} className="p-1.5 rounded-full bg-bg-elevated text-ink-secondary">
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs text-ink-secondary mb-3 tabular">
          Available Balance: <span className="text-ink-primary font-semibold">{formatMoney(availableBalance)}</span>
        </p>

        <form onSubmit={handleSubmit} className="space-y-3">
          <input
            type="number"
            min="1"
            step="0.01"
            required
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            className="w-full bg-bg-primary border border-line rounded-xl px-4 py-3 text-lg font-bold tabular outline-none focus:border-gain"
          />
          <div className="grid grid-cols-3 gap-2">
            {[500, 1000, 5000].map((v) => (
              <button
                key={v}
                type="button"
                onClick={() => setAmount(String(v))}
                className="py-1.5 rounded-lg bg-bg-elevated text-xs font-semibold text-ink-secondary"
              >
                ${v.toLocaleString()}
              </button>
            ))}
          </div>

          {error && <div className="p-2.5 rounded-xl bg-loss/10 text-loss text-xs">{error}</div>}

          <button
            disabled={loading}
            className={`w-full py-3 rounded-xl font-bold text-sm ${
              mode === 'deposit' ? 'bg-gain text-bg-primary' : 'bg-accent text-white'
            } disabled:opacity-50`}
          >
            {loading ? 'Processing...' : mode === 'deposit' ? 'Deposit Funds' : 'Withdraw Funds'}
          </button>
        </form>
      </div>
    </div>
  );
};
