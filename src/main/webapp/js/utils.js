/* ============================================================
   utils.js — Funciones utilitarias globales
   CourierAdmin · Sistema de gestión interna
   ============================================================ */

/* Adjunta el token firmado a las solicitudes API del mismo origen. */
(function installAuthenticatedFetch() {
  const nativeFetch = window.fetch.bind(window);

  window.fetch = function authenticatedFetch(input, init) {
    const options = Object.assign({}, init || {});
    const requestUrl = typeof input === 'string' ? input : input.url;
    const url = new URL(requestUrl, window.location.href);
    const isVeloxApi = url.origin === window.location.origin && url.pathname.startsWith('/api/');
    const isPublicEndpoint = url.pathname === '/api/auth/login' ||
      url.pathname.startsWith('/api/health/') ||
      url.pathname === '/api/ping';

    if (isVeloxApi && !isPublicEndpoint) {
      const inheritedHeaders = input instanceof Request ? input.headers : undefined;
      const headers = new Headers(options.headers || inheritedHeaders);
      const token = localStorage.getItem('velox_token');
      if (token && !headers.has('Authorization')) {
        headers.set('Authorization', 'Bearer ' + token);
      }
      options.headers = headers;
    }

    return nativeFetch(input, options).then(function(response) {
      if (isVeloxApi && !isPublicEndpoint && response.status === 401) {
        localStorage.removeItem('velox_usuario');
        localStorage.removeItem('velox_token');
        if (!window.location.pathname.endsWith('/login.jsp') &&
            !window.location.pathname.endsWith('/login.html')) {
          window.location.href = 'login.jsp';
        }
      }
      return response;
    });
  };
})();

/**
 * Muestra la fecha actual en el footer del sidebar.
 */
(function initFecha() {
  const hoy = new Date();
  const el = document.getElementById('fecha-hoy');
  if (el) {
    el.textContent = hoy.toLocaleDateString('es-PE', {
      day: '2-digit',
      month: 'short',
      year: 'numeric'
    });
  }
})();

/**
 * Muestra una notificación flotante temporal.
 * @param {string} msg - Texto a mostrar
 * @param {number} duracion - Milisegundos antes de ocultarse (default: 2500)
 */
function showNotif(msg, duracion = 2500) {
  const n = document.getElementById('notif');
  if (!n) return;
  n.textContent = msg;
  n.style.display = 'block';
  clearTimeout(n._timer);
  n._timer = setTimeout(() => { n.style.display = 'none'; }, duracion);
}
