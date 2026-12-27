import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The built app is copied into the jar (folder "webui"), so every URL must be relative.
export default defineConfig({
  base: './',
  plugins: [react()],
  build: {
    outDir: 'dist',
    emptyOutDir: true,
    chunkSizeWarningLimit: 6000,
    sourcemap: false,
  },
  worker: { format: 'es' },
  server: { port: 5173, proxy: { '/api': 'http://127.0.0.1:8765' } },
});
