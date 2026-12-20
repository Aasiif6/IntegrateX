/* =====================================================================
   IntegrateX - transactions view, failures view, detail viewer, retry
   ===================================================================== */

let currentDetailId = null;

/* ------------------------------------------------------- transaction list */

async function loadTransactions() {
  const params = new URLSearchParams();
  const search = $('tx-search').value.trim();
  const status = $('tx-status').value;
  if (search) {
    params.set('search', search);
  }
  if (status) {
    params.set('status', status);
  }

  try {
    const query = params.toString();
    const list = await api('/api/transactions' + (query ? '?' + query : ''));
    renderTransactions(list);
  } catch (error) {
    toast(error.message, 'error');
  }
}

function renderTransactions(list) {
  const body = $('tx-body');

  if (!list || list.length === 0) {
    body.innerHTML = emptyRow(8, 'No transactions match your search.');
    return;
  }

  body.innerHTML = list.map(function (tx) {
    const retryButton = tx.status === 'FAILED'
      ? '<button class="btn btn-success btn-sm" data-action="retry" data-id="' + tx.id + '">Retry</button>'
      : '';
    return '<tr>' +
      '<td>#' + tx.id + '</td>' +
      '<td>' + esc(tx.integrationName) + '</td>' +
      '<td>' + statusBadge(tx.status) + '</td>' +
      '<td>' + httpCell(tx.httpStatusCode) + '</td>' +
      '<td>' + fmtMs(tx.executionTime) + '</td>' +
      '<td>' + tx.retryCount + '</td>' +
      '<td>' + fmtDate(tx.createdAt) + '</td>' +
      '<td class="col-actions">' +
        '<button class="btn btn-ghost btn-sm" data-action="view" data-id="' + tx.id + '">View</button>' +
        retryButton +
      '</td>' +
      '</tr>';
  }).join('');
}

/* --------------------------------------------------------- failures list */

async function loadFailures() {
  try {
    const list = await api('/api/transactions/failed');
    renderFailures(list);
    updateFailedBadge(list.length);
  } catch (error) {
    toast(error.message, 'error');
  }
}

function renderFailures(list) {
  const body = $('failed-body');

  if (!list || list.length === 0) {
    body.innerHTML = emptyRow(7, 'No failed transactions. Everything is healthy.');
    return;
  }

  body.innerHTML = list.map(function (tx) {
    return '<tr>' +
      '<td>#' + tx.id + '</td>' +
      '<td>' + esc(tx.integrationName) + '</td>' +
      '<td>' + httpCell(tx.httpStatusCode) + '</td>' +
      '<td class="cell-error" title="' + esc(tx.errorMessage) + '">' + esc(tx.errorMessage || '-') + '</td>' +
      '<td>' + tx.retryCount + '</td>' +
      '<td>' + fmtDate(tx.createdAt) + '</td>' +
      '<td class="col-actions">' +
        '<button class="btn btn-ghost btn-sm" data-action="view" data-id="' + tx.id + '">View</button>' +
        '<button class="btn btn-success btn-sm" data-action="retry" data-id="' + tx.id + '">Retry</button>' +
      '</td>' +
      '</tr>';
  }).join('');
}

/* ------------------------------------------------------------ detail view */

async function openTransactionDetail(id) {
  try {
    const tx = await api('/api/transactions/' + id);
    currentDetailId = tx.id;

    $('detail-title').textContent = 'Transaction #' + tx.id + ' - ' + tx.integrationName;
    $('detail-meta').innerHTML =
      '<span>Status ' + statusBadge(tx.status) + '</span>' +
      '<span>HTTP ' + httpCell(tx.httpStatusCode) + '</span>' +
      '<span>Time <strong>' + fmtMs(tx.executionTime) + '</strong></span>' +
      '<span>Retries <strong>' + tx.retryCount + '</strong></span>' +
      '<span>Created <strong>' + fmtDate(tx.createdAt) + '</strong></span>';

    const errorBox = $('detail-error');
    if (tx.errorMessage) {
      errorBox.textContent = tx.errorMessage;
      errorBox.hidden = false;
    } else {
      errorBox.hidden = true;
      errorBox.textContent = '';
    }

    $('detail-request').textContent = prettyJson(tx.requestPayload) || '(no request body)';
    $('detail-response').textContent = prettyJson(tx.responsePayload) || '(no response body)';

    const retryButton = $('btn-detail-retry');
    retryButton.hidden = tx.status !== 'FAILED';
    retryButton.disabled = false;
    retryButton.textContent = 'Retry';

    openModal('modal-detail');
  } catch (error) {
    toast(error.message, 'error');
  }
}

/* ------------------------------------------------------------------ retry */

async function retryTransaction(id, button) {
  if (button) {
    button.disabled = true;
    button.textContent = 'Retrying...';
  }
  try {
    const tx = await api('/api/transactions/' + id + '/retry', { method: 'POST' });
    toast('Retry #' + tx.retryCount + ' finished: ' + tx.status, tx.status === 'SUCCESS' ? 'success' : 'error');

    loadDashboard();
    loadTransactions();
    loadFailures();

    // If the detail modal is showing this transaction, refresh it with the new result.
    if (!$('modal-detail').hidden && currentDetailId === id) {
      openTransactionDetail(id);
    }
  } catch (error) {
    toast(error.message, 'error');
    if (button) {
      button.disabled = false;
      button.textContent = 'Retry';
    }
  }
}

/* ----------------------------------------------------------- event wiring */

function handleRowAction(event) {
  const button = event.target.closest('button[data-action]');
  if (!button) {
    return;
  }
  const id = Number(button.dataset.id);
  if (button.dataset.action === 'view') {
    openTransactionDetail(id);
  } else if (button.dataset.action === 'retry') {
    retryTransaction(id, button);
  }
}

document.addEventListener('DOMContentLoaded', function () {
  $('tx-body').addEventListener('click', handleRowAction);
  $('failed-body').addEventListener('click', handleRowAction);

  $('tx-search').addEventListener('input', debounce(loadTransactions, 300));
  $('tx-status').addEventListener('change', loadTransactions);

  $('btn-detail-retry').addEventListener('click', function () {
    if (currentDetailId !== null) {
      retryTransaction(currentDetailId, $('btn-detail-retry'));
    }
  });
});