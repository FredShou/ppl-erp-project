import { defineConfig, loadEnv, type ProxyOptions } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), 'ERP_')
  const proxy: Record<string, ProxyOptions> = {
    '/api': {
      target: env.ERP_API_TARGET || 'http://localhost:8080',
      configure(server) {
        server.on('proxyReq', (outgoing, incoming) => {
          outgoing.removeHeader('X-ERP-Client-IP')
          const ip = incoming.socket.remoteAddress
          if (ip) outgoing.setHeader('X-ERP-Client-IP', ip.replace(/^::ffff:/, ''))
        })
      },
    },
  }
  // 默认绑定 0.0.0.0，允许通过 localhost、127.0.0.1 或局域网 IP 访问
  const host = env.ERP_DEV_HOST || '0.0.0.0'

  return {
    plugins: [vue()],
    server: { host, proxy },
    preview: { host, proxy },
  }
})
