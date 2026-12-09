import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// В dev-режиме /api проксируется на API gateway (по умолчанию http://localhost:8000),
// поэтому фронт и API живут на одном origin и CORS не нужен.
const gateway = process.env.VITE_GATEWAY_URL ?? 'http://localhost:8000';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    open: true,
    proxy: {
      '/api': { target: gateway, changeOrigin: true },
    },
  },
  preview: {
    port: 4173,
    proxy: {
      '/api': { target: gateway, changeOrigin: true },
    },
  },
});
