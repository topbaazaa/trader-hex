import React, { useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { createChart, ColorType, UTCTimestamp } from 'lightweight-charts';
import { CandlestickChart, LineChart } from 'lucide-react';
import { api } from '../api';
import { useThemeStore } from '../store';

export type ChartTimeframe = '1D' | '1W' | '1M' | '3M' | '1Y';
type ChartMode = 'candle' | 'area';

const TIMEFRAME_MAP: Record<ChartTimeframe, { interval: string; range: string; intraday: boolean }> = {
  '1D': { interval: '5m', range: '1d', intraday: true },
  '1W': { interval: '15m', range: '5d', intraday: true },
  '1M': { interval: '1d', range: '1mo', intraday: false },
  '3M': { interval: '1d', range: '3mo', intraday: false },
  '1Y': { interval: '1d', range: '1y', intraday: false },
};

interface StockChartProps {
  symbol: string;
  positive: boolean;
}

export const StockChart: React.FC<StockChartProps> = ({ symbol, positive }) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const [timeframe, setTimeframe] = useState<ChartTimeframe>('1M');
  const [mode, setMode] = useState<ChartMode>('candle');
  const theme = useThemeStore((s) => s.theme);
  const isDark = theme === 'dark';

  const tfConfig = TIMEFRAME_MAP[timeframe];

  const { data: candles, isLoading, isError, error } = useQuery({
    queryKey: ['candles', symbol, tfConfig.interval, tfConfig.range],
    queryFn: () => api.getCandles(symbol, tfConfig.interval, tfConfig.range),
    staleTime: 60_000,
    retry: 1,
  });

  useEffect(() => {
    const el = containerRef.current;
    if (!el || !candles || candles.length === 0) return;

    const getChartHeight = () => {
      if (window.innerWidth >= 1024) return 400;
      if (window.innerWidth >= 768) return 340;
      return 290;
    };

    const chartBg = isDark ? '#0D1117' : '#FFFFFF';
    const textColor = isDark ? '#8F9BB0' : '#475569';
    const vertGrid = isDark ? 'rgba(35, 43, 54, 0.45)' : 'rgba(203, 213, 225, 0.65)';
    const horzGrid = isDark ? 'rgba(35, 43, 54, 0.65)' : 'rgba(203, 213, 225, 0.85)';
    const crossColor = isDark ? '#475569' : '#94A3B8';
    const upHex = isDark ? '#00C805' : '#00A804';
    const downHex = isDark ? '#FF3B30' : '#E53935';

    const chart = createChart(el, {
      layout: {
        background: { type: ColorType.Solid, color: chartBg },
        textColor,
      },
      grid: {
        vertLines: { color: vertGrid },
        horzLines: { color: horzGrid },
      },
      rightPriceScale: {
        borderVisible: false,
      },
      timeScale: {
        borderVisible: false,
        timeVisible: tfConfig.intraday,
        secondsVisible: false,
      },
      crosshair: {
        vertLine: { color: crossColor, width: 1 },
        horzLine: { color: crossColor, width: 1 },
      },
      width: el.clientWidth,
      height: getChartHeight(),
    });

    if (mode === 'candle') {
      const series = chart.addCandlestickSeries({
        upColor: upHex,
        downColor: downHex,
        borderVisible: false,
        wickUpColor: upHex,
        wickDownColor: downHex,
      });
      series.setData(
        candles.map((c) => ({
          time: c.time as UTCTimestamp,
          open: Number(c.open),
          high: Number(c.high),
          low: Number(c.low),
          close: Number(c.close),
        }))
      );
    } else {
      const lineColor = positive ? upHex : downHex;
      const series = chart.addAreaSeries({
        lineColor,
        lineWidth: 2,
        topColor: positive ? 'rgba(0, 200, 5, 0.25)' : 'rgba(255, 59, 48, 0.22)',
        bottomColor: isDark ? 'rgba(13, 17, 23, 0.0)' : 'rgba(255, 255, 255, 0.0)',
      });
      series.setData(
        candles.map((c) => ({
          time: c.time as UTCTimestamp,
          value: Number(c.close),
        }))
      );
    }

    chart.timeScale().fitContent();

    const observer = new ResizeObserver(() => {
      if (containerRef.current) {
        chart.applyOptions({
          width: containerRef.current.clientWidth,
          height: getChartHeight(),
        });
      }
    });
    observer.observe(el);

    return () => {
      observer.disconnect();
      chart.remove();
    };
  }, [candles, mode, positive, tfConfig.intraday, isDark]);

  return (
    <div className="rounded-3xl bg-bg-card border border-line/80 overflow-hidden">
      {/* Mode Toggle Header */}
      <div className="flex items-center justify-between px-3.5 pt-3 pb-1">
        <span className="text-[11px] font-semibold text-ink-secondary uppercase tracking-wider">
          Yahoo Finance • {tfConfig.interval.toUpperCase()} / {tfConfig.range.toUpperCase()}
        </span>
        <div className="inline-flex bg-bg-card border border-line rounded-xl p-0.5">
          <button
            type="button"
            onClick={() => setMode('candle')}
            title="Candlestick Chart"
            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-[11px] font-semibold transition ${
              mode === 'candle' ? 'bg-bg-elevated text-ink-primary' : 'text-ink-secondary'
            }`}
          >
            <CandlestickChart className="w-3.5 h-3.5" /> Candle
          </button>
          <button
            type="button"
            onClick={() => setMode('area')}
            title="Area Line Chart"
            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-[11px] font-semibold transition ${
              mode === 'area' ? 'bg-bg-elevated text-ink-primary' : 'text-ink-secondary'
            }`}
          >
            <LineChart className="w-3.5 h-3.5" /> Line
          </button>
        </div>
      </div>

      {/* Chart Canvas / Skeleton / Error */}
      <div className="relative min-h-[290px] md:min-h-[340px] lg:min-h-[400px]">
        {isLoading && (
          <div className="h-[290px] md:h-[340px] lg:h-[400px] p-4 flex flex-col justify-end gap-2 animate-pulse">
            <div className="flex items-end gap-2 h-48 md:h-64">
              {[42, 65, 50, 78, 60, 88, 72, 95, 68, 84, 58, 90].map((h, idx) => (
                <div
                  key={idx}
                  style={{ height: `${h}%` }}
                  className="flex-1 rounded-sm bg-bg-elevated/80"
                />
              ))}
            </div>
            <div className="h-3 w-32 rounded bg-bg-elevated/60" />
          </div>
        )}

        {!isLoading && isError && (
          <div className="h-[290px] md:h-[340px] lg:h-[400px] px-6 flex items-center justify-center text-center text-xs text-loss">
            {(error as Error)?.message || `Unable to load chart data for ${symbol}`}
          </div>
        )}

        {!isLoading && !isError && (!candles || candles.length === 0) && (
          <div className="h-[290px] md:h-[340px] lg:h-[400px] px-6 flex items-center justify-center text-center text-xs text-ink-secondary">
            No candlestick data available for {symbol} ({timeframe}).
          </div>
        )}

        {!isLoading && !isError && candles && candles.length > 0 && (
          <div ref={containerRef} className="w-full" />
        )}
      </div>

      {/* Timeframe Selector */}
      <div className="flex justify-around border-t border-line/60 px-2 py-2 bg-bg-card">
        {(['1D', '1W', '1M', '3M', '1Y'] as ChartTimeframe[]).map((tf) => (
          <button
            key={tf}
            type="button"
            onClick={() => setTimeframe(tf)}
            className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition ${
              timeframe === tf
                ? 'bg-gain/15 text-gain border border-gain/30'
                : 'text-ink-secondary hover:text-ink-primary border border-transparent'
            }`}
          >
            {tf}
          </button>
        ))}
      </div>
    </div>
  );
};
