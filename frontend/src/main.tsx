import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App';
import '@fontsource/nunito/400.css';
import '@fontsource/nunito/600.css';
import '@fontsource/nunito/700.css';
import '@fontsource/nunito/800.css';
import '@fontsource/nunito/900.css';
import '@fontsource/unbounded/700.css';
import './index.css';

// Применяем сохранённую тему до первого рендера, чтобы не было «вспышки»
try {
  document.documentElement.dataset.theme = localStorage.getItem('kopilka.theme') ?? 'light';
} catch {
  /* ignore */
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
