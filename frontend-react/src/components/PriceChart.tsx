import React, { useEffect, useRef } from 'react';
import { createChart, ColorType, UTCTimestamp } from 'lightweight-charts';
import type { PricePoint } from '../types';

interface PriceChartProps {
  data: PricePoint[];
  positive: boolean;
}

export const PriceChart: React.FC<PriceChartProps> = ({ data, positive }) => {
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!containerRef.current || data.length === 0) return;

    const lineColor = positive ? '#00C805' : '#FF3B30';
    const chart = createChart(containerRef.current, {
      layout: {
        background: { type: ColorType.Solid, color: '#0B0E11' },
        textColor: '#8F9BB0',
      },
      grid: {
        vertLines: { visible: false },
        horzLines: { color: '#1B222C' },
      },
      rightPriceScale: {
        borderVisible: false,
      },
      timeScale: {
        borderVisible: false,
        timeVisible: true,
      },
      crosshair: {
        vertLine: { color: '#334155', width: 1 },
        horzLine: { color: '#334155', width: 1 },
      },
      width: containerRef.current.clientWidth,
      height: 250,
    });

    const series = chart.addAreaSeries({
      lineColor,
      lineWidth: 2,
      topColor: positive ? 'rgba(0, 200, 5, 0.24)' : 'rgba(255, 59, 48, 0.24)',
      bottomColor: 'rgba(11, 14, 17, 0.0)',
    });

    const formatted = data
      .map((p) => ({
        time: Math.floor(new Date(p.time).getTime() / 1000) as UTCTimestamp,
        value: Number(p.close),
      }))
      .sort((a, b) => a.time - b.time);

    // Ensure strictly increasing timestamps for lightweight-charts
    const unique: typeof formatted = [];
    for (const pt of formatted) {
      if (unique.length === 0 || pt.time > unique[unique.length - 1].time) {
        unique.push(pt);
      }
    }
    series.setData(unique);
    chart.timeScale().fitContent();

    const handleResize = () => {
      if (containerRef.current) {
        chart.applyOptions({ width: containerRef.current.clientWidth });
      }
    };
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      chart.remove();
    };
  }, [data, positive]);

  return <div ref={containerRef} className="w-full" />;
};
