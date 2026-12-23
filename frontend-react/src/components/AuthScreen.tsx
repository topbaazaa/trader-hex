import React, { useState } from 'react';
import { BarChart3, Moon, ShieldCheck, Sun, TrendingUp, Zap } from 'lucide-react';
import { api } from '../api';
import { useAuthStore, useThemeStore } from '../store';

export const AuthScreen: React.FC = () => {
  const setSession = useAuthStore((s) => s.setSession);
  const { theme, toggleTheme } = useThemeStore();
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('demo@stockapp.io');
  const [password, setPassword] = useState('Demo@1234');
  const [fullName, setFullName] = useState('');
  const [tradingPin, setTradingPin] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const res =
        mode === 'login'
          ? await api.login(email, password)
          : await api.register(email, password, fullName, tradingPin);
      setSession(res.accessToken, res.refreshToken, res.user);
    } catch (err: any) {
      setError(err.message || 'Authentication failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-bg-primary flex items-center justify-center p-4 md:p-8 relative">
      <button
        type="button"
        onClick={toggleTheme}
        title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
        className="fixed top-4 right-4 z-10 p-2.5 rounded-full bg-bg-card border border-line text-ink-secondary hover:text-ink-primary transition shadow-sm"
      >
        {theme === 'dark' ? <Sun className="w-4 h-4 text-amber-400" /> : <Moon className="w-4 h-4" />}
      </button>
      <div className="w-full max-w-md lg:max-w-4xl grid lg:grid-cols-2 bg-bg-card border border-line rounded-3xl overflow-hidden shadow-2xl">
        {/* Desktop Brand Panel */}
        <div className="hidden lg:flex flex-col justify-between p-10 bg-gradient-to-br from-bg-elevated via-bg-primary to-gain/10 border-r border-line">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-2xl bg-gain/15 border border-gain/30 flex items-center justify-center">
              <TrendingUp className="w-6 h-6 text-gain" />
            </div>
            <div>
              <h1 className="text-xl font-bold tracking-tight">HexaTrade</h1>
              <p className="text-xs text-ink-secondary">Stock Exchange Platform</p>
            </div>
          </div>

          <div className="space-y-4">
            <h2 className="text-3xl font-bold leading-tight tracking-tight">
              Trade SET &amp; US markets in one unified platform.
            </h2>
            <p className="text-sm text-ink-secondary leading-relaxed">
              Live OHLCV charts from Yahoo Finance, real-time sign posting checks, idempotent order execution, and append-only ledger accounting.
            </p>
          </div>

          <div className="grid grid-cols-2 gap-3 text-xs">
            <div className="p-3.5 rounded-2xl bg-bg-card/70 border border-line">
              <Zap className="w-4 h-4 text-gain mb-1.5" />
              <div className="font-semibold text-ink-primary">Redis Pre-Trade</div>
              <div className="text-ink-secondary mt-0.5">Instant sign &amp; halt checks</div>
            </div>
            <div className="p-3.5 rounded-2xl bg-bg-card/70 border border-line">
              <BarChart3 className="w-4 h-4 text-accent mb-1.5" />
              <div className="font-semibold text-ink-primary">SET &amp; US Live</div>
              <div className="text-ink-secondary mt-0.5">Candlestick &amp; line charts</div>
            </div>
          </div>
        </div>

        {/* Auth Form */}
        <div className="p-6 md:p-8 lg:p-10">
          <div className="flex lg:hidden items-center gap-3 mb-6">
            <div className="w-11 h-11 rounded-2xl bg-gain/15 border border-gain/30 flex items-center justify-center">
              <TrendingUp className="w-6 h-6 text-gain" />
            </div>
            <div>
              <h1 className="text-xl font-bold tracking-tight">HexaTrade</h1>
              <p className="text-xs text-ink-secondary">Microservices Stock Exchange</p>
            </div>
          </div>

          <div className="hidden lg:block mb-6">
            <h2 className="text-xl font-bold">{mode === 'login' ? 'Welcome back' : 'Create account'}</h2>
            <p className="text-xs text-ink-secondary mt-1">
              {mode === 'login' ? 'Sign in to access your portfolio and live charts.' : 'Set up your investor account and Trading PIN.'}
            </p>
          </div>

          <div className="grid grid-cols-2 bg-bg-primary p-1 rounded-xl border border-line mb-5">
            {(['login', 'register'] as const).map((m) => (
              <button
                key={m}
                type="button"
                onClick={() => {
                  setMode(m);
                  setError('');
                }}
                className={`py-2 rounded-lg text-sm font-semibold transition ${
                  mode === m ? 'bg-bg-elevated text-ink-primary' : 'text-ink-secondary'
                }`}
              >
                {m === 'login' ? 'Sign In' : 'Create Account'}
              </button>
            ))}
          </div>

          <form onSubmit={submit} className="space-y-3.5">
            {mode === 'register' && (
              <div>
                <label className="block text-xs text-ink-secondary mb-1">Full Name</label>
                <input
                  required
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  placeholder="Somchai Investor"
                  className="w-full bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-sm outline-none focus:border-gain"
                />
              </div>
            )}

            <div>
              <label className="block text-xs text-ink-secondary mb-1">Email</label>
              <input
                required
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@example.com"
                className="w-full bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-sm outline-none focus:border-gain"
              />
            </div>

            <div>
              <label className="block text-xs text-ink-secondary mb-1">Password</label>
              <input
                required
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Minimum 8 characters"
                className="w-full bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-sm outline-none focus:border-gain"
              />
            </div>

            {mode === 'register' && (
              <div>
                <label className="block text-xs text-ink-secondary mb-1">6-Digit Trading PIN</label>
                <input
                  required
                  maxLength={6}
                  pattern="\d{6}"
                  value={tradingPin}
                  onChange={(e) => setTradingPin(e.target.value.replace(/\D/g, ''))}
                  placeholder="123456"
                  className="w-full bg-bg-primary border border-line rounded-xl px-3.5 py-2.5 text-sm tracking-widest outline-none focus:border-gain"
                />
              </div>
            )}

            {error && (
              <div className="p-3 rounded-xl bg-loss/10 border border-loss/30 text-loss text-xs">{error}</div>
            )}

            <button
              type="submit"
              disabled={loading}
              className="w-full py-3 rounded-xl bg-gain text-bg-primary font-bold text-sm hover:brightness-110 transition disabled:opacity-50"
            >
              {loading ? 'Please wait...' : mode === 'login' ? 'Sign In' : 'Create Account'}
            </button>
          </form>

          {mode === 'login' && (
            <div className="mt-5 p-3.5 rounded-2xl bg-bg-primary border border-line text-xs text-ink-secondary">
              <div className="flex items-center gap-1.5 text-ink-primary font-semibold mb-1">
                <ShieldCheck className="w-4 h-4 text-gain" />
                Demo Investor Ready
              </div>
              <p className="tabular">Email: demo@stockapp.io • Pass: Demo@1234</p>
              <p className="tabular">Trading PIN: 123456 • Seeded Balance: $25,000</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
