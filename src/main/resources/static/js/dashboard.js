/* =====================================================================
   IntegrateX - dashboard view
   ===================================================================== */

async function loadDashboard() {
  try {
    const stats = await api('/api/dashboard/stats');

    $('stat-total-integrations').textContent = stats.totalIntegrations;
    $('stat-active-integrations').textContent = stats.activeIntegrations;
    $('stat-total-transactions').textContent = stats.totalTransactions;
    $('stat-success').textContent = stats.successfulTransactions;
    $('stat-failed').textContent = stats.failedTransactions;
    $('stat-rate').textContent = stats.successPercentage.toFixed(1) + '%';
    $('stat-rate-bar').style.width = stats.successPercentage + '%';

    updateFailedBadge(stats.failedTransactions);
    renderRecent(stats.recentTransactions);
  } catch (error) {
    toast(error.message, 'error');
  }
}

function updateFailedBadge(count) {
  const badge = $('failed-badge');
  badge.textContent = count;
  badge.hidden = !(count > 0);
}

function renderRecent(transactions) {
  const body = $('recent-body');

  if (!transactions || transactions.length === 0) {
    body.innerHTML = emptyRow(6, 'No transactions yet. Execute an integration to see activity here.');
    return;
  }

  body.innerHTML = transactions.map(function (tx) {
    return '<tr class="clickable" data-tx-id="' + tx.id + '">' +
      '<td>#' + tx.id + '</td>' +
      '<td>' + esc(tx.integrationName) + '</td>' +
      '<td>' + statusBadge(tx.status) + '</td>' +
      '<td>' + httpCell(tx.httpStatusCode) + '</td>' +
      '<td>' + fmtMs(tx.executionTime) + '</td>' +
      '<td>' + fmtDate(tx.createdAt) + '</td>' +
      '</tr>';
  }).join('');
}

/* Clicking a recent row opens the transaction detail viewer. */
document.addEventListener('click', function (event) {
  const row = event.target.closest('#recent-body tr[data-tx-id]');
  if (row) {
    openTransactionDetail(Number(row.dataset.txId));
  }
});