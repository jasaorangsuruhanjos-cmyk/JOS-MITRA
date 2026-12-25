
/* JOS Mitra PWA — dedicated origin mitra.jasaorangsuruhan.my.id */
const CACHE_NAME = "jos-mitra-pwa-v12";
const APP_PATH = "/index.html";

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then(async (cache) => {
      try {
        await cache.add(APP_PATH);
      } catch (error) {
        console.warn("Cache awal JOS Mitra dilewati:", error);
      }
    })
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) =>
            key.startsWith("jos-mitra-pwa-") && key !== CACHE_NAME
          )
          .map((key) => caches.delete(key))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET" || request.mode !== "navigate") return;

  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;

  event.respondWith(
    fetch(request)
      .then((response) => {
        if (response && response.ok) {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
        }
        return response;
      })
      .catch(async () => {
        const cached = await caches.match(request);
        if (cached) return cached;
        const app = await caches.match(APP_PATH);
        if (app) return app;
        return new Response(
          "JOS Mitra sedang offline. Periksa koneksi internet lalu coba lagi.",
          { headers: { "Content-Type": "text/plain; charset=utf-8" } }
        );
      })
  );
});

self.addEventListener("push", (event) => {
  let data = {};
  try { data = event.data ? event.data.json() : {}; } catch (_) {
    try { data = { body: event.data ? event.data.text() : "" }; } catch (_) {}
  }
  const title = data.title || "JOS - Pesanan Baru Tersedia";
  const options = {
    body: data.body || "Ada pesanan baru yang tersedia. Buka aplikasi JOS Mitra.",
    icon: "/icons/icon-192.png", badge: "/icons/icon-192.png",
    vibrate: [300, 120, 300, 120, 500],
    tag: data.tag || (data.order_id ? "jos-order-" + data.order_id : "jos-mitra-alert"),
    renotify: true, requireInteraction: true,
    data: { url: data.url || "/", order_id: data.order_id || "" },
    actions: [{ action: "open", title: "Buka JOS Mitra" }]
  };
  event.waitUntil(self.registration.showNotification(title, options));
});
self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const target = new URL(event.notification.data?.url || "/", self.location.origin).href;
  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
    for (const client of windows) {
      if ("focus" in client) { await client.focus(); if ("navigate" in client) await client.navigate(target); return; }
    }
    if (self.clients.openWindow) await self.clients.openWindow(target);
  })());
});
