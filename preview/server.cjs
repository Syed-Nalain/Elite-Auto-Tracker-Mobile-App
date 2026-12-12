const http = require('node:http');
const net = require('node:net');

const port = Number(process.env.PREVIEW_PORT || 8090);
const upstream = { hostname: '127.0.0.1', port: 8082 };
const preview = `<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Elite Auto Tracker</title><link rel="icon" type="image/png" href="/elite-favicon.png">
<style>html,body{margin:0;height:100%;font:14px system-ui;background:#eef0f3;color:#30343b}body{display:flex;flex-direction:column;align-items:center}header{padding:12px;text-align:center}small{display:block;margin-top:4px;color:#626972}iframe{width:min(100%,390px);height:calc(100dvh - 76px);border:1px solid #cbd0d8;border-radius:12px 12px 0 0;background:white;box-sizing:border-box}</style>
</head><body><header>Traccar Manager · local WebView preview<small>Dashboard from localhost:8082 · native mobile features excluded</small></header>
<iframe title="Local Traccar dashboard" src="/"></iframe></body></html>`;

function proxy(req, res, path, fallback = false) {
  const headers = { ...req.headers, host: 'localhost:8082' };
  // Let the local dashboard use its normal browser authentication.
  const request = http.request({ ...upstream, path, method: req.method, headers }, response => {
    const navigation = req.headers['sec-fetch-dest'] === 'iframe' || req.headers.accept?.includes('text/html');
    if (!fallback && req.method === 'GET' && response.statusCode === 404 && navigation && !path.startsWith('/api/')) {
      response.resume();
      proxy(req, res, '/', true);
      return;
    }
    const outputHeaders = { ...response.headers, 'cache-control': 'no-store' };
    if (outputHeaders.location) outputHeaders.location = outputHeaders.location.replace('http://localhost:8082', `http://localhost:${port}`);
    res.writeHead(response.statusCode, outputHeaders);
    response.pipe(res);
  });
  request.on('error', error => {
    if (!res.headersSent) res.writeHead(502, { 'content-type': 'text/plain' });
    res.end(`Local Traccar server is unavailable: ${error.message}`);
  });
  if (fallback) request.end(); else req.pipe(request);
}

const server = http.createServer((req, res) => {
  if (req.url === '/__preview' || req.url === '/__preview/') {
    res.writeHead(200, { 'content-type': 'text/html; charset=utf-8', 'cache-control': 'no-store' });
    res.end(preview);
    return;
  }
  proxy(req, res, req.url);
});

server.on('upgrade', (req, socket, head) => {
  const connection = net.connect(upstream.port, upstream.hostname, () => {
    connection.write(`${req.method} ${req.url} HTTP/${req.httpVersion}\r\n`);
    for (const [name, value] of Object.entries(req.headers)) connection.write(`${name}: ${name === 'host' ? 'localhost:8082' : value}\r\n`);
    connection.write('\r\n');
    if (head.length) connection.write(head);
    socket.pipe(connection).pipe(socket);
  });
  connection.on('error', () => socket.destroy());
  socket.on('error', () => connection.destroy());
  socket.on('close', () => connection.destroy());
});
server.listen(port, '127.0.0.1', () => console.log(`Preview: http://localhost:${port}/__preview`));
