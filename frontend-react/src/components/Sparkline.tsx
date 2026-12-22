import React from 'react';

interface SparklineProps {
  seed: string;
  positive: boolean;
}

export const Sparkline: React.FC<SparklineProps> = ({ seed, positive }) => {
  const hash = Array.from(seed).reduce((acc, ch) => acc + ch.charCodeAt(0) * 17, 0);
  const points: number[] = [];
  let y = 50;
  for (let i = 0; i < 16; i++) {
    const wave = Math.sin((hash + i * 31) * 0.45) * 18 + Math.cos((hash + i * 13) * 0.27) * 10;
    const trend = positive ? (i / 15) * -28 : (i / 15) * 28;
    y = Math.max(8, Math.min(92, 55 + wave * 0.55 + trend));
    points.push(y);
  }

  const d = points
    .map((pt, i) => `${i === 0 ? 'M' : 'L'} ${((i / 15) * 64).toFixed(1)} ${((pt / 100) * 26).toFixed(1)}`)
    .join(' ');
  const stroke = positive ? '#00C805' : '#FF3B30';

  return (
    <svg width="64" height="26" viewBox="0 0 64 26" className="shrink-0 overflow-visible">
      <path d={d} fill="none" stroke={stroke} strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
};
