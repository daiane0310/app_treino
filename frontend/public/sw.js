const PREFIXO = 'kady-offline-'
const CACHE = PREFIXO + 'v1'
const PAGINA = '/sem-conexao.html'

self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.add(new Request(PAGINA, {
    cache: 'reload',
    credentials: 'omit',
    redirect: 'error',
  }))))
})

self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(chaves => Promise.all(
    chaves.filter(chave => chave.startsWith(PREFIXO) && chave !== CACHE)
      .map(chave => caches.delete(chave)),
  )))
})

self.addEventListener('fetch', event => {
  const pedido = event.request
  if (pedido.method !== 'GET' || pedido.mode !== 'navigate'
      || new URL(pedido.url).origin !== self.location.origin) return

  event.respondWith(fetch(pedido).catch(async () =>
    (await caches.match(PAGINA, { cacheName: CACHE })) ?? Response.error()))
})
