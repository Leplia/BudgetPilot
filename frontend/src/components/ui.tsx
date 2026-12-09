import { useEffect, type ReactNode } from 'react';
import type { RequestStatus, Role, User } from '../types';
import { AVATAR_COLORS, LEGACY_AVATAR_COLORS, ROLE_LABELS } from '../utils/constants';
import { Emo, Icon } from './Icon';
import { initials } from '../utils/format';

/** Цвета аватаров из прежней палитры переводятся в цвета текущей темы */
function avatarColor(c: string): string {
  const i = LEGACY_AVATAR_COLORS.indexOf(c.toLowerCase());
  return i >= 0 ? AVATAR_COLORS[i % AVATAR_COLORS.length] : c;
}

export function Avatar({ user, size = 36 }: { user?: User; size?: number }) {
  if (!user) return null;
  return (
    <span
      className="avatar"
      title={`${user.firstName} ${user.lastName}`}
      style={{ width: size, height: size, background: avatarColor(user.avatarColor), fontSize: size * 0.38 }}
    >
      {initials(user.firstName, user.lastName)}
    </span>
  );
}

export function AvatarStack({ users, size = 28, max = 4 }: { users: (User | undefined)[]; size?: number; max?: number }) {
  const list = users.filter((u): u is User => Boolean(u));
  return (
    <div className="avatar-stack">
      {list.slice(0, max).map((u) => (
        <Avatar key={u.id} user={u} size={size} />
      ))}
      {list.length > max && (
        <span className="avatar" style={{ width: size, height: size, background: 'var(--text-3)', fontSize: size * 0.36 }}>
          +{list.length - max}
        </span>
      )}
    </div>
  );
}

const ROLE_ICONS: Record<Role, string> = { leader: 'crown', parent: 'user', child: 'child' };

export function RoleBadge({ role }: { role: Role }) {
  return (
    <span className={`badge badge-${role}`}>
      <Icon name={ROLE_ICONS[role]} size={14} /> {ROLE_LABELS[role]}
    </span>
  );
}

const STATUS_LABELS: Record<RequestStatus, string> = {
  pending: 'На рассмотрении',
  approved: 'Одобрен',
  rejected: 'Отклонён',
};

export function StatusBadge({ status }: { status: RequestStatus }) {
  return <span className={`badge badge-${status}`}>{STATUS_LABELS[status]}</span>;
}

export function ProgressBar({ value, max, color }: { value: number; max: number; color?: string }) {
  const pct = max > 0 ? Math.min(100, (value / max) * 100) : 0;
  const auto = pct >= 100 ? 'var(--danger)' : pct >= 80 ? 'var(--accent)' : 'var(--primary)';
  return (
    <div className="progress">
      <div className="progress-bar" style={{ width: `${pct}%`, background: color ?? auto }} />
    </div>
  );
}

export function EmptyState({ icon, title, text, action }: { icon: string; title: string; text?: string; action?: ReactNode }) {
  return (
    <div className="empty">
      <div className="empty-icon">
        <Emo e={icon} size={30} />
      </div>
      <h3>{title}</h3>
      {text && <p>{text}</p>}
      {action && <div className="mt-16">{action}</div>}
    </div>
  );
}

interface ModalProps {
  title: string;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
  wide?: boolean;
}

export function Modal({ title, onClose, children, footer, wide }: ModalProps) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose();
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`modal ${wide ? 'modal-wide' : ''}`} role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal-header">
          <h2>{title}</h2>
          <button className="btn btn-ghost btn-icon" onClick={onClose} aria-label="Закрыть">
            <Icon name="x" size={20} />
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-footer">{footer}</div>}
      </div>
    </div>
  );
}

export function Field({ label, hint, error, children }: { label: string; hint?: string; error?: string | null; children: ReactNode }) {
  return (
    <div className="field">
      <label>{label}</label>
      {children}
      {error ? <span className="field-error">{error}</span> : hint ? <span className="field-hint">{hint}</span> : null}
    </div>
  );
}

export function Segmented<T extends string>({
  value,
  options,
  onChange,
}: {
  value: T;
  options: { value: T; label: string }[];
  onChange: (v: T) => void;
}) {
  return (
    <div className="segmented">
      {options.map((o) => (
        <button key={o.value} type="button" className={o.value === value ? 'active' : ''} onClick={() => onChange(o.value)}>
          {o.label}
        </button>
      ))}
    </div>
  );
}

export function StatCard({
  label,
  value,
  hint,
  icon,
  hero,
}: {
  label: string;
  value: ReactNode;
  hint?: ReactNode;
  icon?: string;
  /** Выделенная карточка в цвете темы (как «Прогноз» в календаре) */
  hero?: boolean;
}) {
  return (
    <div className={`card ${hero ? 'card-hero' : ''}`}>
      <div className="stat-label">
        {icon && <Emo e={icon} size={18} />}
        {label}
      </div>
      <div className="stat-value">{value}</div>
      {hint && <div className="stat-hint">{hint}</div>}
    </div>
  );
}
