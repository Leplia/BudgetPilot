/**
 * Курсы валют.
 * Источник: открытый API https://open.er-api.com (без ключа, обновляется раз в сутки).
 * При недоступности сети используются запасные курсы, чтобы интерфейс оставался рабочим.
 * Когда появится бэкенд — достаточно заменить fetchRates на запрос к своему эндпоинту.
 */

export interface RatesResponse {
  base: string;
  rates: Record<string, number>; // сколько единиц валюты за 1 base
  updatedAt: string;
  source: 'live' | 'fallback';
}

/** Примерные курсы за 1 USD — используются, если API недоступен */
export const FALLBACK_RATES: Record<string, number> = {
  USD: 1, EUR: 0.92, RUB: 92, GBP: 0.79, CNY: 7.2, JPY: 148, CHF: 0.88, KZT: 480, BYN: 3.27,
  UZS: 12600, AMD: 390, GEL: 2.7, TRY: 34, AED: 3.67, THB: 35.5, CZK: 23, PLN: 4, RSD: 108,
  EGP: 48.5, VND: 25000, INR: 83.5,
};

const CACHE_KEY = 'kopilka.rates';
const CACHE_TTL = 6 * 60 * 60 * 1000; // 6 часов

export async function fetchRates(force = false): Promise<RatesResponse> {
  if (!force) {
    try {
      const cached = localStorage.getItem(CACHE_KEY);
      if (cached) {
        const parsed = JSON.parse(cached) as RatesResponse & { fetchedAt: number };
        if (Date.now() - parsed.fetchedAt < CACHE_TTL) return parsed;
      }
    } catch {
      /* кэш повреждён — просто загрузим заново */
    }
  }

  try {
    const res = await fetch('https://open.er-api.com/v6/latest/USD');
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const json = (await res.json()) as { result: string; rates: Record<string, number>; time_last_update_utc: string };
    if (json.result !== 'success') throw new Error('API error');
    const data: RatesResponse = {
      base: 'USD',
      rates: json.rates,
      updatedAt: new Date(json.time_last_update_utc).toISOString(),
      source: 'live',
    };
    try {
      localStorage.setItem(CACHE_KEY, JSON.stringify({ ...data, fetchedAt: Date.now() }));
    } catch {
      /* localStorage недоступен */
    }
    return data;
  } catch {
    return { base: 'USD', rates: FALLBACK_RATES, updatedAt: new Date().toISOString(), source: 'fallback' };
  }
}
