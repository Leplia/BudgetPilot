import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { FALLBACK_RATES, fetchRates, type RatesResponse } from '../api/currency';

interface RatesContextValue {
  rates: Record<string, number>;
  updatedAt: string | null;
  source: RatesResponse['source'] | null;
  loading: boolean;
  /** Перевести сумму из одной валюты в другую */
  convert: (amount: number, from: string, to: string) => number;
  /** Курс: сколько `to` за 1 `from` */
  rate: (from: string, to: string) => number;
  refresh: () => void;
}

const RatesContext = createContext<RatesContextValue | null>(null);

export function RatesProvider({ children }: { children: ReactNode }) {
  const [data, setData] = useState<RatesResponse | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback((force: boolean) => {
    setLoading(true);
    fetchRates(force)
      .then(setData)
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => load(false), [load]);

  const rates = data?.rates ?? FALLBACK_RATES;

  const rate = useCallback(
    (from: string, to: string) => {
      if (from === to) return 1;
      const f = rates[from];
      const t = rates[to];
      if (!f || !t) return 1;
      return t / f;
    },
    [rates],
  );

  const convert = useCallback((amount: number, from: string, to: string) => amount * rate(from, to), [rate]);

  return (
    <RatesContext.Provider
      value={{
        rates,
        updatedAt: data?.updatedAt ?? null,
        source: data?.source ?? null,
        loading,
        convert,
        rate,
        refresh: () => load(true),
      }}
    >
      {children}
    </RatesContext.Provider>
  );
}

export function useRates(): RatesContextValue {
  const ctx = useContext(RatesContext);
  if (!ctx) throw new Error('useRates must be used inside RatesProvider');
  return ctx;
}
