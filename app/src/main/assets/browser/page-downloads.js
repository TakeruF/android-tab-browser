(function () {
  if (window !== window.top || window.__nagiPageDownloads || !window.nagiDownload) return;
  const limit = 32 * 1024 * 1024;
  let pending = null;
  let pendingHttp = null;
  let busy = false;
  document.addEventListener('input', function () { window.__nagiEdited = true; }, true);
  async function capture(url, name) {
    if (busy || pending || pendingHttp || url.length > limit * 2 || !/^(blob:|data:)/i.test(url)) return;
    busy = true;
    try {
      // Fetch immediately: many exporters revoke their object URL after anchor.click().
      const blob = await (await fetch(url)).blob();
      if (blob.size > limit) throw new Error('size');
      const id = String(Date.now()) + '-' + Math.random().toString(36).slice(2);
      pending = { id, blob };
      window.nagiDownload.postMessage(JSON.stringify({id, size: blob.size,
        name: (name || 'download').slice(0, 160), mime: blob.type || 'application/octet-stream'}));
    } catch (_) {
      window.nagiDownload.postMessage(JSON.stringify({error: true}));
    } finally { busy = false; }
  }
  window.__nagiPageDownloads = {
    capture,
    isBusy: function () { return busy || pending !== null || pendingHttp !== null; },
    read: async function (id, offset) {
      if (!pending || pending.id !== id) throw new Error('expired');
      const bytes = new Uint8Array(await pending.blob.slice(offset, offset + 49152).arrayBuffer());
      let text = '';
      for (let i = 0; i < bytes.length; i++) text += String.fromCharCode(bytes[i]);
      return btoa(text);
    },
    release: function (id) {
      if (pending && pending.id === id) pending = null;
      if (pendingHttp && pendingHttp.id === id) pendingHttp = null;
    },
    resume: function (id) {
      if (!pendingHttp || pendingHttp.id !== id) return;
      const anchor = pendingHttp.anchor;
      pendingHttp = null;
      // The first event has already reached the site's click handlers. Resume
      // only the browser default, without running those handlers a second time.
      const fallback = document.createElement('a');
      fallback.href = anchor.href;
      for (const attribute of ['download', 'target', 'rel', 'referrerpolicy', 'ping']) {
        if (anchor.hasAttribute(attribute)) fallback.setAttribute(attribute, anchor.getAttribute(attribute));
      }
      fallback.click();
    }
  };
  document.addEventListener('click', function (event) {
    const anchor = event.target.closest && event.target.closest('a[download]');
    if (!anchor || event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    if (!event.isTrusted && !(navigator.userActivation && navigator.userActivation.isActive)) return;
    let url;
    try { url = new URL(anchor.href, document.baseURI); } catch (_) { return; }
    if (/^https?:$/.test(url.protocol)) {
      let sameOrigin;
      try {
        sameOrigin = 'Origin' in globalThis
          ? Origin.from(url).isSameOrigin(Origin.from(window))
          : url.origin !== 'null' && url.origin === location.origin;
      } catch (_) { return; }
      if (!sameOrigin || url.username || url.password || anchor.href.length > 2800) return;
      event.preventDefault();
      if (busy || pending || pendingHttp) return;
      const id = String(Date.now()) + '-' + Math.random().toString(36).slice(2);
      pendingHttp = {id, anchor};
      // Native code owns the request, including any authenticated attachment response.
      window.nagiDownload.postMessage(JSON.stringify({kind: 'http', id, url: anchor.href,
        name: anchor.download.slice(0, 160)}));
      return;
    }
    if (!/^(blob:|data:)/i.test(anchor.href)) return;
    event.preventDefault();
    capture(anchor.href, anchor.download);
  }, true);
})();
