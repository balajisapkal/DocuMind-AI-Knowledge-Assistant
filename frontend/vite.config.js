import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '..', 'BACKEND_');
  const target = env.BACKEND_URL || 'http://localhost:8080';

  return {
    plugins: [react(), tailwindcss()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: { '/api': target, '/actuator': target },
    },
    test: {
      environment: 'jsdom',
      setupFiles: './src/tests/setup.js',
      restoreMocks: true,
    },
  };
});
