import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          const path = id.replace(/\\/g, '/')
          if (/\/node_modules\/(?:echarts|zrender)\//.test(path)) return 'echarts'
          if (/\/node_modules\/(?:element-plus|@element-plus)\//.test(path)) return 'element-plus'
          if (/\/node_modules\/(?:vue|@vue|vue-router|axios|marked)\//.test(path)) return 'vue-vendor'
        }
      }
    }
  },
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      }
    }
  }
})
