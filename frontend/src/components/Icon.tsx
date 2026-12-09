import type { CSSProperties, ReactNode } from 'react';

/**
 * Линейные иконки интерфейса (обводка 2px, сетка 24×24).
 * Цвет берётся из currentColor, поэтому иконка красится как текст рядом.
 */
const P: Record<string, ReactNode> = {
  home: <><path d="M3 11l9-7 9 7" /><path d="M5 10v10h14V10" /><path d="M10 20v-6h4v6" /></>,
  users: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6" /><circle cx="17" cy="9" r="2.5" /><path d="M16.5 14.2c2.8.3 5 2.4 5 5.3" /></>,
  user: <><circle cx="12" cy="8" r="4" /><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7" /></>,
  child: <><circle cx="12" cy="9" r="5" /><path d="M10 9.5h.01M14 9.5h.01" /><path d="M10.2 11.8c1 .8 2.6.8 3.6 0" /><path d="M7 21c.6-3 2.6-5 5-5s4.4 2 5 5" /></>,
  crown: <><path d="M3 8l4.5 4L12 5l4.5 7L21 8l-2 11H5z" /></>,
  bag: <><path d="M5 8h14l-1 13H6z" /><path d="M9 8V6a3 3 0 0 1 6 0v2" /></>,
  cart: <><circle cx="9" cy="20" r="1.4" /><circle cx="18" cy="20" r="1.4" /><path d="M2 3h3l2.4 11.5a1 1 0 0 0 1 .8h9.4a1 1 0 0 0 1-.8L21 7H6" /></>,
  calendar: <><rect x="3" y="5" width="18" height="16" rx="3" /><path d="M3 10h18M8 3v4M16 3v4" /></>,
  chart: <><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></>,
  pie: <><path d="M12 3a9 9 0 1 0 9 9h-9z" /><path d="M15 3.5A9 9 0 0 1 20.5 9H15z" /></>,
  wallet: <><path d="M4 7a2 2 0 0 1 2-2h11v4" /><rect x="3" y="7" width="18" height="13" rx="3" /><path d="M16 13.5h2" /></>,
  coins: <><ellipse cx="9" cy="7" rx="6" ry="3" /><path d="M3 7v5c0 1.7 2.7 3 6 3s6-1.3 6-3V7" /><path d="M9 15v2c0 1.7 2.7 3 6 3s6-1.3 6-3v-5c0-1.6-2.4-2.9-5.5-3" /></>,
  up: <><path d="M3 17l6-6 4 4 8-8" /><path d="M15 7h6v6" /></>,
  down: <><path d="M3 7l6 6 4-4 8 8" /><path d="M15 17h6v-6" /></>,
  target: <><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><circle cx="12" cy="12" r="1.5" /></>,
  piggy: <><path d="M19 10c0-3.3-3.1-6-7-6S5 6.7 5 10c0 2 1 3.6 2.5 4.7V18h2v-2h5v2h2v-3.3C18 13.6 19 12 19 10z" /><path d="M12 4V2" /><path d="M15.5 9h.01" /></>,
  receipt: <><path d="M6 3h12v18l-3-2-3 2-3-2-3 2z" /><path d="M9 8h6M9 12h6M9 16h3" /></>,
  bell: <><path d="M6 16V11a6 6 0 0 1 12 0v5l2 2H4z" /><path d="M10 20a2 2 0 0 0 4 0" /></>,
  settings: <><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></>,
  help: <><circle cx="12" cy="12" r="9" /><path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .9-1 1.6V14" /><path d="M12 17h.01" /></>,
  plane: <><path d="M10.5 13.5L3 11l1.5-1.5 8 .5 4-4.5a2 2 0 0 1 3 3L15 12.5l.5 8L14 22l-2.5-7.5" /></>,
  exchange: <><path d="M4 8h14l-4-4" /><path d="M20 16H6l4 4" /></>,
  logout: <><path d="M14 4h4a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4" /><path d="M10 16l-4-4 4-4" /><path d="M6 12h10" /></>,
  sun: <><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></>,
  moon: <><path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z" /></>,
  menu: <><path d="M4 7h16M4 12h16M4 17h16" /></>,
  x: <><path d="M6 6l12 12M18 6L6 18" /></>,
  eye: <><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z" /><circle cx="12" cy="12" r="3" /></>,
  'eye-off': <><path d="M3 3l18 18" /><path d="M10.6 5.1A10.4 10.4 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-3.2 4.1M6.6 6.6C3.7 8.4 2 12 2 12s3.5 7 10 7c1.9 0 3.5-.5 4.9-1.3" /><path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" /></>,
  check: <><path d="M5 12.5l4.5 4.5L19 7.5" /></>,
  'check-circle': <><circle cx="12" cy="12" r="9" /><path d="M8 12.5l2.7 2.7L16 10" /></>,
  trash: <><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></>,
  edit: <><path d="M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16z" /><path d="M13.5 6.5l4 4" /></>,
  skip: <><path d="M5 5l9 7-9 7z" /><path d="M18 5v14" /></>,
  pause: <><path d="M8 5v14M16 5v14" /></>,
  play: <><path d="M7 5l12 7-12 7z" /></>,
  plus: <><path d="M12 5v14M5 12h14" /></>,
  minus: <><path d="M5 12h14" /></>,
  search: <><circle cx="11" cy="11" r="7" /><path d="M20 20l-4-4" /></>,
  link: <><path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1" /><path d="M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1" /></>,
  flame: <><path d="M12 22c4 0 7-2.8 7-6.8 0-3.6-2.6-6-4.2-9.2-.6 2.3-1.8 3.5-3 4C12 7 11 4.3 8.5 2 8.8 6 5 8.3 5 14.5 5 19 8 22 12 22z" /></>,
  star: <><path d="M12 3l2.8 5.8 6.2.9-4.5 4.4 1 6.3L12 17.5 6.5 20.4l1-6.3L3 9.7l6.2-.9z" /></>,
  gift: <><rect x="3" y="8" width="18" height="5" rx="1.5" /><path d="M5 13v8h14v-8M12 8v13" /><path d="M12 8C10 4 6.5 4.5 7 7c.2 1 2 1 5 1zM12 8c2-4 5.5-3.5 5-1-.2 1-2 1-5 1z" /></>,
  car: <><path d="M4 16v-4l2-5h12l2 5v4z" /><path d="M4 12h16" /><circle cx="7.5" cy="16.5" r="1.8" /><circle cx="16.5" cy="16.5" r="1.8" /></>,
  graduation: <><path d="M2 9l10-5 10 5-10 5z" /><path d="M6 11v5c3 2.5 9 2.5 12 0v-5" /><path d="M22 9v6" /></>,
  heart: <><path d="M12 20s-8-4.6-8-10.4A4.6 4.6 0 0 1 12 7a4.6 4.6 0 0 1 8 2.6C20 15.4 12 20 12 20z" /></>,
  palm: <><path d="M12 22V10" /><path d="M12 10C9 6 5 6 3 8c3 0 5 1 6 3" /><path d="M12 10c3-4 7-4 9-2-3 0-5 1-6 3" /><path d="M12 10c-1-4-4-6-6.5-6 1.6 1.4 2.8 3.4 3 5.5" /><path d="M12 10c1-4 4-6 6.5-6-1.6 1.4-2.8 3.4-3 5.5" /></>,
  briefcase: <><rect x="3" y="7" width="18" height="13" rx="3" /><path d="M9 7V5a2 2 0 0 1 2-2h2a2 2 0 0 1 2 2v2M3 13h18" /></>,
  laptop: <><rect x="4" y="5" width="16" height="11" rx="2" /><path d="M2 20h20" /></>,
  phone: <><rect x="7" y="2.5" width="10" height="19" rx="2.5" /><path d="M11 18.5h2" /></>,
  tire: <><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="3.5" /><path d="M12 3v5.5M12 15.5V21M3 12h5.5M15.5 12H21" /></>,
  ring: <><circle cx="12" cy="15" r="6" /><path d="M9 4h6l-1.5 3h-3z" /></>,
  beach: <><path d="M3 21h18" /><path d="M14 21L9.5 9" /><path d="M3.5 11.5a9 9 0 0 1 16-6L3.5 11.5z" /></>,
  bus: <><rect x="4" y="3" width="16" height="15" rx="3" /><path d="M4 11h16M8 21v-3M16 21v-3" /><path d="M8 14.5h.01M16 14.5h.01" /></>,
  pill: <><rect x="2.5" y="8" width="19" height="8" rx="4" transform="rotate(-45 12 12)" /><path d="M8.5 8.5l7 7" /></>,
  book: <><path d="M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2z" /><path d="M4 19a2 2 0 0 0 2 2h13" /></>,
  gamepad: <><rect x="2.5" y="7" width="19" height="11" rx="5.5" /><path d="M7 12.5h4M9 10.5v4M15.5 11.5h.01M17.5 13.5h.01" /></>,
  shirt: <><path d="M8 3l4 2 4-2 5 4-3 3-2-1v12H8V9L6 10 3 7z" /></>,
  coffee: <><path d="M4 9h13v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5z" /><path d="M17 10h1.5a2.5 2.5 0 0 1 0 5H17" /><path d="M8 2.5v3M12 2.5v3" /></>,
  box: <><path d="M3 7.5L12 3l9 4.5v9L12 21l-9-4.5z" /><path d="M3 7.5L12 12l9-4.5M12 12v9" /></>,
  key: <><circle cx="8" cy="14" r="4.5" /><path d="M11.2 10.8L20 2M17 5l2.5 2.5M14.5 7.5L17 10" /></>,
  archive: <><rect x="3" y="4" width="18" height="5" rx="1.5" /><path d="M5 9v10a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9M10 13h4" /></>,
  refresh: <><path d="M20 11a8 8 0 0 0-14.5-4.5L4 8" /><path d="M4 3v5h5" /><path d="M4 13a8 8 0 0 0 14.5 4.5L20 16" /><path d="M20 21v-5h-5" /></>,
  repeat: <><path d="M17 3l3 3-3 3" /><path d="M4 11V9a3 3 0 0 1 3-3h13" /><path d="M7 21l-3-3 3-3" /><path d="M20 13v2a3 3 0 0 1-3 3H4" /></>,
  lock: <><rect x="4" y="11" width="16" height="10" rx="3" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></>,
  mail: <><rect x="3" y="5" width="18" height="14" rx="3" /><path d="M3.5 7l8.5 6 8.5-6" /></>,
  map: <><path d="M9 4L3 6v14l6-2 6 2 6-2V4l-6 2z" /><path d="M9 4v14M15 6v14" /></>,
  compass: <><circle cx="12" cy="12" r="9" /><path d="M15.5 8.5l-2 5-5 2 2-5z" /></>,
  calculator: <><rect x="5" y="2.5" width="14" height="19" rx="2.5" /><path d="M8 6.5h8M8.5 11h.01M12 11h.01M15.5 11h.01M8.5 14.5h.01M12 14.5h.01M15.5 14.5h.01M8.5 18h.01M12 18h3.5" /></>,
  leaf: <><path d="M5 19c0-8 5-14 15-15 0 10-6 15-14 15" /><path d="M5 19c3-4 6-7 10-9" /></>,
  clipboard: <><rect x="5" y="4" width="14" height="17" rx="2.5" /><path d="M9 4V3h6v1M9 10h6M9 14h6M9 18h3" /></>,
  share: <><path d="M12 15V3M7 8l5-5 5 5" /><path d="M5 13v6a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-6" /></>,
  alert: <><path d="M12 3l10 18H2z" /><path d="M12 10v4.5M12 18h.01" /></>,
  sparkles: <><path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z" /><path d="M19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z" /></>,
  hand: <><path d="M8 13V5.5a1.5 1.5 0 0 1 3 0V11M11 10V4a1.5 1.5 0 0 1 3 0v6M14 10V5.5a1.5 1.5 0 0 1 3 0V13" /><path d="M17 9.5a1.5 1.5 0 0 1 3 0V14a8 8 0 0 1-8 8h-1a7 7 0 0 1-5.6-2.8L2.8 15a1.6 1.6 0 0 1 2.5-2L8 15.5" /></>,
  tent: <><path d="M12 4L2 20h20z" /><path d="M12 4v16M9 20l3-6 3 6" /></>,
  globe: <><circle cx="12" cy="12" r="9" /><path d="M3 12h18M12 3c2.5 2.5 3.8 5.5 3.8 9S14.5 18.5 12 21c-2.5-2.5-3.8-5.5-3.8-9S9.5 5.5 12 3z" /></>,
  arrowLeft: <><path d="M19 12H5M11 6l-6 6 6 6" /></>,
  arrowRight: <><path d="M5 12h14M13 6l6 6-6 6" /></>,
  chevronLeft: <><path d="M15 5l-7 7 7 7" /></>,
  chevronRight: <><path d="M9 5l7 7-7 7" /></>,
  chevronDown: <><path d="M5 9l7 7 7-7" /></>,
  card: <><rect x="2.5" y="5" width="19" height="14" rx="3" /><path d="M2.5 10h19M6.5 15h4" /></>,
  copy: <><rect x="8" y="8" width="13" height="13" rx="2.5" /><path d="M16 8V5.5A2.5 2.5 0 0 0 13.5 3h-8A2.5 2.5 0 0 0 3 5.5v8A2.5 2.5 0 0 0 5.5 16H8" /></>,
};

export type IconName = keyof typeof P;

export function Icon({
  name,
  size = 18,
  strokeWidth = 2,
  className,
  style,
  title,
}: {
  name: string;
  size?: number;
  strokeWidth?: number;
  className?: string;
  style?: CSSProperties;
  title?: string;
}) {
  const body = P[name] ?? P.box;
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={`icon ${className ?? ''}`}
      style={style}
      role={title ? 'img' : undefined}
      aria-label={title}
      aria-hidden={title ? undefined : true}
      focusable="false"
    >
      {title && <title>{title}</title>}
      {body}
    </svg>
  );
}

/**
 * Иконки групп, целей и категорий хранятся в данных как эмодзи (так их сохраняет сервер).
 * Здесь они переводятся в линейные иконки; незнакомый символ показывается как есть.
 */
const EMOJI: Record<string, string> = {
  '🏠': 'home', '🏡': 'home', '👨‍👩‍👧‍👦': 'users', '👨‍👩‍👧': 'users', '👥': 'users', '👤': 'user', '🧑': 'user', '🧒': 'child', '👑': 'crown',
  '🛍️': 'bag', '🛍': 'bag', '🛒': 'cart', '📅': 'calendar', '🗓️': 'calendar', '🗓': 'calendar', '📊': 'chart', '🍩': 'pie',
  '💰': 'wallet', '💵': 'wallet', '📈': 'up', '📉': 'down', '🎯': 'target', '🐷': 'piggy', '🧾': 'receipt', '🔔': 'bell',
  '⚙️': 'settings', '❓': 'help', '✈️': 'plane', '💱': 'exchange', '🚪': 'logout', '🌙': 'moon', '☀️': 'sun',
  '✕': 'x', '✓': 'check', '✅': 'check-circle', '🗑': 'trash', '🗑️': 'trash', '✏️': 'edit', '⏭': 'skip', '⏭️': 'skip',
  '⏸': 'pause', '⏸️': 'pause', '🔍': 'search', '🔗': 'link', '🔥': 'flame', '⭐': 'star', '☆': 'star', '🎁': 'gift',
  '🚗': 'car', '🎓': 'graduation', '❤️': 'heart', '🌴': 'palm', '💼': 'briefcase', '💻': 'laptop', '🧑‍💻': 'laptop',
  '📱': 'phone', '🛞': 'tire', '💍': 'ring', '🏖️': 'beach', '🏖': 'beach', '🚌': 'bus', '💊': 'pill', '📚': 'book',
  '🎮': 'gamepad', '👕': 'shirt', '☕': 'coffee', '📦': 'box', '🔑': 'key', '🗄': 'archive', '🗄️': 'archive',
  '🔄': 'refresh', '🔁': 'repeat', '🔒': 'lock', '✉️': 'mail', '🗺️': 'map', '🗺': 'map', '🧭': 'compass',
  '🧮': 'calculator', '🍃': 'leaf', '📋': 'clipboard', '📤': 'share', '⚠️': 'alert', '🎉': 'sparkles', '👋': 'hand',
  '⛺': 'tent', '🏕️': 'tent', '🌍': 'globe', '🌎': 'globe', '💳': 'card',
};

export function iconForEmoji(e: string | undefined): string | undefined {
  if (!e) return undefined;
  return EMOJI[e] ?? EMOJI[e.replace(/️/g, '')] ?? EMOJI[e + '️'];
}

/** Показывает линейную иконку вместо эмодзи из данных (группы, цели, категории). */
export function Emo({ e, size = 18, className, style }: { e?: string; size?: number; className?: string; style?: CSSProperties }) {
  const name = iconForEmoji(e);
  if (name) return <Icon name={name} size={size} className={className} style={style} />;
  return e ? <span className={className} style={style} aria-hidden="true">{e}</span> : null;
}

/** Иконка категории: цветная подложка и линейный значок цвета категории. */
export function CatIcon({
  cat,
  size = 20,
  className = 'cat-icon',
}: {
  cat: { icon: string; color: string };
  size?: number;
  className?: string;
}) {
  return (
    <div className={className} style={{ background: `${cat.color}24`, color: cat.color }}>
      <Emo e={cat.icon} size={size} />
    </div>
  );
}
