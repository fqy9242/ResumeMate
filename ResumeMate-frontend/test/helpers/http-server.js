import { createServer } from 'node:http'

export function createHttpFixture() {
  const requests = []
  const sendJson = (response, data, status = 200) => {
    response.writeHead(status, { 'Content-Type': 'application/json' })
    response.end(JSON.stringify(data))
  }
  let handle = (_request, response) => sendJson(response, { success: true, data: {} })
  const server = createServer(async (incoming, response) => {
    try {
      const chunks = []
      for await (const chunk of incoming) chunks.push(chunk)
      const bytes = Buffer.concat(chunks)
      const request = { method: incoming.method, url: incoming.url, headers: incoming.headers, bytes, body: bytes.toString() }
      requests.push(request)
      await handle(request, response)
    } catch (error) {
      if (!response.headersSent) sendJson(response, { success: false, message: error.message }, 500)
      else response.destroy(error)
    }
  })
  return {
    requests,
    sendJson,
    respondWith(handler) { handle = handler },
    reset() {
      requests.length = 0
      handle = (_request, response) => sendJson(response, { success: true, data: {} })
    },
    async listen() {
      await new Promise((resolve, reject) => {
        server.once('error', reject)
        server.listen(0, '127.0.0.1', resolve)
      })
      return `http://127.0.0.1:${server.address().port}`
    },
    async close() {
      server.closeAllConnections()
      await new Promise((resolve) => server.close(resolve))
    },
  }
}
