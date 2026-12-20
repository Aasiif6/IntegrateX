/* =====================================================================
   IntegrateX - webhooks view
   ===================================================================== */

let webhooksCache = [];

function newSampleWebhook() {
  const eventId = 'evt_' + Date.now();
  return JSON.stringify({
    eventId: eventId,
    eventType: 'order.created',
    data: { orderId: 'ORD-7001', amount: 1200, currency: 'INR' }
  }, null, 2);
}

async function loadWebhooks() {
  try {
    webhooksCache = await api('/api/webhooks');
    renderWebhooks();
  } catch (error) {
    toast(error.message, 'error');
  }
}

function renderWebhooks() {
  const body = $('webhook-body');

  if (webhooksCache.length === 0) {
    body.innerHTML = emptyRow(6, 'No webhook events received yet.');
    return;
  }

  body.innerHTML = webhooksCache.map(function (event) {
    return '<tr>' +
      '<td>#' + event.id + '</td>' +
      '<td><code>' + esc(event.eventId) + '</code></td>' +
      '<td>' + esc(event.eventType) + '</td>' +
      '<td>' + statusBadge(event.processingStatus) + '</td>' +
      '<td>' + fmtDate(event.receivedAt) + '</td>' +
      '<td class="col-actions">' +
        '<button class="btn btn-ghost btn-sm" data-action="payload" data-id="' + event.id + '">View</button>' +
      '</td>' +
      '</tr>';
  }).join('');
}

async function sendWebhook() {
  const textarea = $('webhook-payload');
  const button = $('btn-send-webhook');
  const body = textarea.value.trim();

  if (!body) {
    toast('Enter a JSON payload first', 'error');
    return;
  }
  try {
    JSON.parse(body);
  } catch (e) {
    toast('The payload is not valid JSON', 'error');
    return;
  }

  button.disabled = true;
  try {
    const event = await api('/api/webhooks/receive', { method: 'POST', body: body });
    toast('Webhook accepted: ' + event.eventId, 'success');
    await loadWebhooks();
    // Prepare a fresh event so the next click is not a duplicate by accident.
    textarea.value = newSampleWebhook();
  } catch (error) {
    // A duplicate eventId shows the server's 409 message here.
    toast(error.message, 'error');
  } finally {
    button.disabled = false;
  }
}

function showWebhookPayload(id) {
  const event = webhooksCache.find(function (item) { return item.id === id; });
  if (!event) {
    return;
  }
  $('payload-title').textContent = 'Webhook ' + event.eventId;
  $('payload-body').textContent = prettyJson(event.payload) || '(empty)';
  openModal('modal-payload');
}

document.addEventListener('DOMContentLoaded', function () {
  $('webhook-payload').value = newSampleWebhook();
  $('btn-send-webhook').addEventListener('click', sendWebhook);

  $('webhook-body').addEventListener('click', function (event) {
    const button = event.target.closest('button[data-action="payload"]');
    if (button) {
      showWebhookPayload(Number(button.dataset.id));
    }
  });
});