import { fileURLToPath, URL } from 'node:url'

import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const gateway = env.VITE_GATEWAY_TARGET || 'http://localhost:8090'

  return {
    plugins: [vue(), vueDevTools()],
    server: {
      host: '0.0.0.0',
      port: 5173,
      proxy: {
        // 统一走 Gateway，保留 /iris 前缀，由网关 StripPrefix 转发
        '/iris': {
          target: gateway,
          changeOrigin: true,
        },
      },
    },
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
  }
})
