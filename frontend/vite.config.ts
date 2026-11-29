import react from '@vitejs/plugin-react'
import { loadEnv } from 'vite'
import { defineConfig } from 'vitest/config'

// Le frontend et l'API sont servis sous la même origine : en développement, Vite relaie /api
// vers le backend. changeOrigin: false laisse l'en-tête Host intact, donc les cookies de session
// et CSRF appartiennent à l'origine du frontend et aucun réglage CORS n'est nécessaire.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), 'VITE_')
  const cible = process.env.VITE_API_TARGET || env.VITE_API_TARGET || 'http://127.0.0.1:8081'

  return {
    plugins: [react()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': { target: cible, changeOrigin: false },
      },
    },
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: ['./src/test/setup.ts'],
      maxWorkers: 2,
      testTimeout: 15_000,
      css: false,
    },
  }
})
