import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Dev: the React app runs on :5173 and forwards /api to Spring Boot on :8080.
// Production: `npm run build` output is served by Spring Boot itself (same origin, no CORS).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
})
