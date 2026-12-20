/* =====================================================================
   IntegrateX - shared helpers (loaded first, used by every other script)
   ===================================================================== */

function $(id) {
  return document.getElementById(id);
}

/** Escapes text before it is placed into innerHTML (prevents HTML injection). */
function esc(value) {
  if (value === null || value === undefined) {
    return '';
  }
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

/**
 * Calls the backend and returns the parsed JSON (or null for 204 / empty bodies).
 * options.body may be an object (sent as JSON) or a string (sent as-is, as JSON).
 * On an error response it throws an Error carrying the server's message.
 */
async function api(path, options) {
  const opts = options || {};
  const init = { method: opts.method || 'GET', headers: { 'Accept': 'application/json' } };

  if (opts.body !== undefined && opts.body !== null) {
    init.headers['Content-Type'] = 'application/json';
    init.body = typeof opts.body === 'string' ? opts.body : JSON.stringify(opts.body);
  }

  let response;
  try {
    response = await fetch(path, init);
  } catch (networkError) {
    throw new Error('Cannot reach the server. Is the application running?');
  }

  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch (parseError) {
      data = null;
    }
  }

  if (!response.ok) {
    let message = (data && data.message) ? data.message : ('Request failed (HTTP ' + response.status + ')');
    if (data && data.fieldErrors) {
      const lines = Object.entries(data.fieldErrors).map(([field, msg]) => field + ': ' + msg);
      message += '\n' + lines.join('\n');
    }
    const error = new Error(message);
    error.status = response.status;
    throw error;
  }
  return data;
}

/* ---------------------------------------------------------------- toasts */

function toast(message, type) {
  const box = document.createElement('div');
  box.className = 'toast toast-' + (type || 'info');
  box.textContent = message;
  $('toast-container').appendChild(box);
  setTimeout(function () { box.remove(); }, 4000);
}

/* ---------------------------------------------------------------- modals */

function openModal(id) {
  $(id).hidden = false;
}

function closeModal(id) {
  $(id).hidden = true;
}

/** Any element with data-close inside a modal closes that modal. */
document.addEventListener('click', function (event) {
  const closer = event.target.closest('[data-close]');
  if (closer) {
    const modal = closer.closest('.modal');
    if (modal) {
      modal.hidden = true;
    }
  }
});

document.addEventListener('keydown', function (event) {
  if (event.key === 'Escape') {
    document.querySelectorAll('.modal').forEach(function (modal) { modal.hidden = true; });
  }
});

/* ------------------------------------------------------------ formatting */

function fmtDate(value) {
  if (!value) {
    return '-';
  }
  const date = new Date(value);
  if (isNaN(date.getTime())) {
    return esc(value);
  }
  return date.toLocaleString([], {
    year: 'numeric', month: 'short', day: '2-digit',
    hour: '2-digit', minute: '2-digit'
  });
}

function fmtMs(value) {
  if (value === null || value === undefined) {
    return '-';
  }
  return value >= 1000 ? (value / 1000).toFixed(2) + ' s' : value + ' ms';
}

/** Pretty-prints JSON text; returns the original text if it is not valid JSON. */
function prettyJson(text) {
  if (text === null || text === undefined || text === '') {
    return '';
  }
  try {
    return JSON.stringify(JSON.parse(text), null, 2);
  } catch (e) {
    return String(text);
  }
}

function statusBadge(status) {
  const cls = status === 'SUCCESS' ? 'badge-success'
            : status === 'FAILED' ? 'badge-failed'
            : status === 'PROCESSED' ? 'badge-success'
            : status === 'RECEIVED' ? 'badge-info'
            : 'badge-muted';
  return '<span class="badge ' + cls + '">' + esc(status) + '</span>';
}

function httpCell(code) {
  if (code === null || code === undefined) {
    return '<span class="badge badge-muted">no response</span>';
  }
  const cls = code >= 200 && code < 300 ? 'badge-success'
            : code >= 400 ? 'badge-failed'
            : 'badge-warn';
  return '<span class="badge ' + cls + '">' + code + '</span>';
}

function emptyRow(columns, message) {
  return '<tr><td class="empty" colspan="' + columns + '">' + esc(message) + '</td></tr>';
}

function debounce(fn, delay) {
  let timer = null;
  return function () {
    const args = arguments;
    clearTimeout(timer);
    timer = setTimeout(function () { fn.apply(null, args); }, delay);
  };
}