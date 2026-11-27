import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const backendPort = process.env.ADO_MONEY_BACKEND_PORT ?? '8080'

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': `http://localhost:${backendPort}`,
    },
  },
})
