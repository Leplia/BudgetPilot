import { getCategory } from '../utils/constants';
import { formatMoney, monthLabel } from '../utils/format';

/** Короткая запись суммы для подписи над столбцом: 84 тыс, 1,2 млн */
function compact(n: number): string {
  if (n >= 1_000_000) return `${(n / 1_000_000).toLocaleString('ru-RU', { maximumFractionDigits: 1 })} млн`;
  if (n >= 1000) return `${Math.round(n / 1000)} тыс`;
  return String(Math.round(n));
}

/** Доходы и расходы по месяцам; expensesOnly — для групп без доходов (только траты) */
export function IncomeExpenseChart({
  data,
  currency,
  expensesOnly = false,
  highlight,
}: {
  data: { date: Date; income: number; expense: number }[];
  currency: string;
  expensesOnly?: boolean;
  /** Индекс месяца, который выделяется (например, выбранный в аналитике) */
  highlight?: number;
}) {
  const max = Math.max(1, ...data.flatMap((d) => (expensesOnly ? [d.expense] : [d.income, d.expense])));
  const active = highlight ?? data.length - 1;
  return (
    <div>
      <div className="legend">
        {!expensesOnly && (
          <span>
            <i className="legend-dot legend-income" />
            Доходы
          </span>
        )}
        <span>
          <i className="legend-dot" style={{ background: 'var(--primary)' }} />
          {expensesOnly ? 'Траты' : 'Расходы'}
        </span>
      </div>
      <div className="bar-chart">
        {data.map((d, i) => (
          <div className={`bar-group ${i === active ? 'active' : ''}`} key={d.date.toISOString()}>
            <div className="bar-pair">
              {!expensesOnly && (
                <div
                  className="bar bar-income"
                  style={{ height: `${Math.max(d.income ? 2 : 0, (d.income / max) * 100)}%` }}
                  title={`Доходы: ${formatMoney(d.income, currency)}`}
                />
              )}
              <div
                className="bar bar-expense"
                style={{ height: `${Math.max(d.expense ? 2 : 0, (d.expense / max) * 100)}%` }}
                title={`Расходы: ${formatMoney(d.expense, currency)}`}
              />
            </div>
          </div>
        ))}
      </div>
      <div className="bar-labels">
        {data.map((d, i) => (
          <div key={d.date.toISOString()} className={i === active ? 'bold' : 'muted'}>
            {monthLabel(d.date)}
            {data.length <= 6 && <div className="small">{compact(d.expense)}</div>}
          </div>
        ))}
      </div>
    </div>
  );
}

/** Кольцевая диаграмма расходов по категориям: conic-gradient + отверстие цвета карточки */
export function DonutChart({
  values,
  currency,
  size = 180,
  legendLimit = 7,
}: {
  values: Record<string, number>;
  currency: string;
  size?: number;
  legendLimit?: number;
}) {
  const entries = Object.entries(values)
    .filter(([, v]) => v > 0)
    .sort((a, b) => b[1] - a[1]);
  const total = entries.reduce((s, [, v]) => s + v, 0);
  let acc = 0;
  const stops = entries.map(([id, v]) => {
    const from = (acc / total) * 100;
    acc += v;
    const to = (acc / total) * 100;
    return `${getCategory(id).color} ${from}% ${to}%`;
  });
  const hole = Math.round(size * 0.62);

  return (
    <div className="row wrap" style={{ gap: 24, alignItems: 'center' }}>
      <div
        className="donut"
        role="img"
        aria-label={`Структура расходов: ${entries.map(([id, v]) => `${getCategory(id).name} ${Math.round((v / total) * 100)}%`).join(', ')}`}
        style={{
          width: size,
          height: size,
          background: total ? `conic-gradient(${stops.join(', ')})` : 'var(--ring-track)',
        }}
      >
        <div className="donut-hole" style={{ width: hole, height: hole }}>
          <span className="small muted">Всего</span>
          <b style={{ fontSize: 17 }}>{formatMoney(total, currency)}</b>
        </div>
      </div>
      <div className="stack" style={{ gap: 8, flex: 1, minWidth: 170 }}>
        {entries.slice(0, legendLimit).map(([id, v]) => (
          <div className="row-between" key={id}>
            <span className="row" style={{ gap: 8 }}>
              <i className="legend-dot" style={{ background: getCategory(id).color, marginRight: 0 }} />
              {getCategory(id).name}
            </span>
            <span className="bold nowrap">
              {formatMoney(v, currency)} <span className="muted small">· {total ? Math.round((v / total) * 100) : 0}%</span>
            </span>
          </div>
        ))}
      </div>
    </div>
  );
}
