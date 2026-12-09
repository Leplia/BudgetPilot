import { useState } from 'react';
import { useApp } from '../context/AppContext';
import { useRates } from '../context/RatesContext';
import { COUNTRIES, CURRENCIES, CURRENCY_SYMBOLS } from '../utils/constants';
import { formatDate } from '../utils/format';
import { Icon } from '../components/Icon';

const FAV_KEY = 'kopilka.favCurrencies';

function loadFavs(): string[] {
  try {
    const raw = localStorage.getItem(FAV_KEY);
    if (raw) return JSON.parse(raw) as string[];
  } catch {
    /* ignore */
  }
  return ['USD', 'EUR', 'CNY'];
}

const flagOf = (code: string) => COUNTRIES.find((c) => c.currency === code)?.flag ?? (code === 'EUR' ? '🇪🇺' : code === 'CHF' ? '🇨🇭' : '💱');

export function CurrencyPage() {
  const { currentUser } = useApp();
  const { rate, convert, updatedAt, source, loading, refresh } = useRates();
  const [base, setBase] = useState(currentUser?.baseCurrency ?? 'RUB');
  const [amount, setAmount] = useState('1000');
  const [from, setFrom] = useState(currentUser?.baseCurrency ?? 'RUB');
  const [to, setTo] = useState('USD');
  const [favs, setFavs] = useState<string[]>(loadFavs);
  const [query, setQuery] = useState('');

  const toggleFav = (c: string) => {
    const next = favs.includes(c) ? favs.filter((x) => x !== c) : [...favs, c];
    setFavs(next);
    try {
      localStorage.setItem(FAV_KEY, JSON.stringify(next));
    } catch {
      /* ignore */
    }
  };

  const value = Number(amount.replace(',', '.')) || 0;
  const list = CURRENCIES.filter((c) => c !== base)
    .filter((c) => !query || c.toLowerCase().includes(query.toLowerCase()))
    .sort((a, b) => Number(favs.includes(b)) - Number(favs.includes(a)));

  const fmt = (n: number) => n.toLocaleString('ru-RU', { maximumFractionDigits: n < 1 ? 4 : 2 });

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Курсы валют</h1>
          <p>
            {source === 'fallback'
              ? 'Сервис курсов недоступен — показаны примерные значения'
              : `Актуальные курсы · обновлено ${updatedAt ? formatDate(updatedAt, true) : '…'}`}
          </p>
        </div>
        <button className="btn btn-secondary" onClick={refresh} disabled={loading}>
          <Icon name="refresh" size={16} /> Обновить
        </button>
      </div>

      <div className="grid grid-main">
        <div className="card">
          <div className="card-header wrap">
            <h3>Курсы к {base}</h3>
            <div className="row">
              <input className="input" style={{ width: 140 }} placeholder="Код валюты" value={query} onChange={(e) => setQuery(e.target.value)} />
              <select className="select" style={{ width: 110 }} value={base} onChange={(e) => setBase(e.target.value)}>
                {CURRENCIES.map((c) => (
                  <option key={c}>{c}</option>
                ))}
              </select>
            </div>
          </div>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th />
                  <th>Валюта</th>
                  <th className="text-right">1 ед. в {base}</th>
                  <th className="text-right">1 {base} =</th>
                </tr>
              </thead>
              <tbody>
                {list.map((c) => (
                  <tr key={c}>
                    <td style={{ width: 36 }}>
                      <button className="btn btn-ghost btn-icon" onClick={() => toggleFav(c)} title="В избранное">
                        <Icon name="star" size={18} style={favs.includes(c) ? { fill: 'currentColor', color: 'var(--goal)' } : undefined} />
                      </button>
                    </td>
                    <td>
                      <span style={{ fontSize: 18, marginRight: 8 }}>{flagOf(c)}</span>
                      <b>{c}</b> <span className="muted small">{CURRENCY_SYMBOLS[c] ?? ''}</span>
                    </td>
                    <td className="text-right bold">{fmt(rate(c, base))}</td>
                    <td className="text-right muted">
                      {fmt(rate(base, c))} {c}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        <div className="stack">
          <div className="card">
            <h3 style={{ marginBottom: 16 }}>Конвертер</h3>
            <div className="field">
              <label>Сумма</label>
              <input className="input" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
            </div>
            <div className="row">
              <select className="select" value={from} onChange={(e) => setFrom(e.target.value)}>
                {CURRENCIES.map((c) => (
                  <option key={c}>{c}</option>
                ))}
              </select>
              <button
                className="btn btn-secondary btn-icon"
                onClick={() => {
                  setFrom(to);
                  setTo(from);
                }}
                aria-label="Поменять валюты местами"
              >
                <Icon name="exchange" size={18} />
              </button>
              <select className="select" value={to} onChange={(e) => setTo(e.target.value)}>
                {CURRENCIES.map((c) => (
                  <option key={c}>{c}</option>
                ))}
              </select>
            </div>
            <div className="stat-value mt-16">
              {fmt(convert(value, from, to))} {to}
            </div>
            <div className="small muted">
              1 {from} = {fmt(rate(from, to))} {to}
            </div>
          </div>

          <div className="card">
            <h3 className="row" style={{ marginBottom: 8 }}><Icon name="star" /> Избранное</h3>
            {favs.length === 0 ? (
              <p className="small muted">Отметьте валюты звёздочкой в таблице.</p>
            ) : (
              favs
                .filter((c) => c !== base)
                .map((c) => (
                  <div className="rate-row" key={c}>
                    <span>
                      {flagOf(c)} {c}
                    </span>
                    <b>
                      {fmt(rate(c, base))} {base}
                    </b>
                  </div>
                ))
            )}
          </div>

          <div className="alert alert-info">
            Курсы используются для сводок в основной валюте профиля и для расчёта бюджета поездок. Данные: open.er-api.com, обновление раз в сутки.
          </div>
        </div>
      </div>
    </>
  );
}
