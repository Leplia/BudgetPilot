import { Link } from 'react-router-dom';
import { useRates } from '../context/RatesContext';
import { CURRENCY_SYMBOLS } from '../utils/constants';
import { formatRelative } from '../utils/format';
import { Icon } from './Icon';

const DEFAULT_LIST = ['USD', 'EUR', 'CNY', 'KZT', 'TRY', 'GBP'];

export function CurrencyWidget({ base, list = DEFAULT_LIST }: { base: string; list?: string[] }) {
  const { rate, loading, updatedAt, source } = useRates();
  const codes = list.filter((c) => c !== base).slice(0, 6);

  return (
    <div className="card">
      <div className="card-header">
        <h3 className="row"><Icon name="exchange" /> Курсы валют</h3>
        <Link to="/currency" className="small">
          Конвертер →
        </Link>
      </div>
      {loading ? (
        <p className="muted small">Загружаем курсы…</p>
      ) : (
        <>
          {codes.map((c) => (
            <div className="rate-row" key={c}>
              <span>
                <b>1 {c}</b> <span className="muted small">{CURRENCY_SYMBOLS[c] ?? ''}</span>
              </span>
              <span className="bold">
                {rate(c, base).toLocaleString('ru-RU', { maximumFractionDigits: rate(c, base) < 1 ? 4 : 2 })} {base}
              </span>
            </div>
          ))}
          <p className="small muted mt-8">
            {source === 'fallback' ? 'Нет сети — показаны примерные курсы' : `Обновлено ${updatedAt ? formatRelative(updatedAt) : ''}`}
          </p>
        </>
      )}
    </div>
  );
}
