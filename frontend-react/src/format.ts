export function formatMoney(val: number | undefined | null, currency = 'USD'): string {
  const num = Number(val ?? 0);
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(num);
}

export function formatPct(val: number | undefined | null): string {
  const num = Number(val ?? 0);
  const sign = num > 0 ? '+' : '';
  return `${sign}${num.toFixed(2)}%`;
}

export function formatCompact(val: number | undefined | null): string {
  const num = Number(val ?? 0);
  return new Intl.NumberFormat('en-US', { notation: 'compact', maximumFractionDigits: 1 }).format(num);
}

export function statusBadgeStyle(status: string): string {
  switch (status) {
    case 'HALT':
      return 'bg-loss/15 text-loss border-loss/30';
    case 'XD':
      return 'bg-amber-500/15 text-amber-400 border-amber-500/30';
    case 'CASH_BALANCE':
      return 'bg-accent/15 text-accent border-accent/30';
    case 'MATCHED':
      return 'bg-gain/15 text-gain border-gain/30';
    case 'OPEN':
    case 'PENDING':
      return 'bg-accent/15 text-accent border-accent/30';
    case 'REJECTED':
    case 'CANCELLED':
      return 'bg-loss/15 text-loss border-loss/30';
    default:
      return 'bg-bg-elevated text-ink-secondary border-line';
  }
}
