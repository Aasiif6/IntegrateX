/* =====================================================================
   IntegrateX - integrations view (CRUD, activate/deactivate, execute)
   ===================================================================== */

let integrationsCache = [];

async function loadIntegrations() {
  try {
    integrationsCache = await api('/api/integrations');
    renderIntegrations();
  } catch (error) {
    toast(error.message, 'error');
  }
}

function renderIntegrations() {
  const body = $('integrations-body');

  if (integrationsCache.length === 0) {
    body.innerHTML = emptyRow(5, 'No integrations yet. Click "Add Integration" to create one.');
    return;
  }

  body.innerHTML = integrationsCache.map(function (item) {
    const methodBadge = '<span class="badge ' + (item.httpMethod === 'GET' ? 'badge-info' : 'badge-warn') + '">' +
      esc(item.httpMethod) + '</span>';
    const activeBadge = item.active
      ? '<span class="badge badge-success">Active</span>'
      : '<span class="badge badge-muted">Inactive</span>';

    return '<tr>' +
      '<td><strong>' + esc(item.name) + '</strong>' +
        (item.description ? '<div class="hint" style="margin:2px 0 0">' + esc(item.description) + '</div>' : '') +
      '</td>' +
      '<td>' + methodBadge + '</td>' +
      '<td class="cell-url" title="' + esc(item.endpointUrl) + '">' + esc(item.endpointUrl) + '</td>' +
      '<td>' + activeBadge + '</td>' +
      '<td class="col-actions">' +
        '<button class="btn btn-primary btn-sm" data-action="execute" data-id="' + item.id + '">Execute</button>' +
        '<button class="btn btn-ghost btn-sm" data-action="toggle" data-id="' + item.id + '">' +
          (item.active ? 'Deactivate' : 'Activate') + '</button>' +
        '<button class="btn btn-ghost btn-sm" data-action="edit" data-id="' + item.id + '">Edit</button>' +
        '<button class="btn btn-danger btn-sm" data-action="delete" data-id="' + item.id + '">Delete</button>' +
      '</td>' +
      '</tr>';
  }).join('');
}

function findIntegration(id) {
  return integrationsCache.find(function (item) { return item.id === id; });
}

/* ------------------------------------------------------- add / edit modal */

function openIntegrationModal(item) {
  $('integration-form').reset();
  hideFormError('integration-error');

  if (item) {
    $('integration-modal-title').textContent = 'Edit Integration';
    $('int-id').value = item.id;
    $('int-name').value = item.name;
    $('int-url').value = item.endpointUrl;
    $('int-method').value = item.httpMethod;
    $('int-desc').value = item.description || '';
    $('int-active').checked = item.active;
  } else {
    $('integration-modal-title').textContent = 'Add Integration';
    $('int-id').value = '';
    $('int-active').checked = true;
  }
  openModal('modal-integration');
  $('int-name').focus();
}

function hideFormError(id) {
  const box = $(id);
  box.hidden = true;
  box.textContent = '';
}

function showFormError(id, message) {
  const box = $(id);
  box.textContent = message;
  box.hidden = false;
}

async function saveIntegration(event) {
  event.preventDefault();
  hideFormError('integration-error');

  const id = $('int-id').value;
  const payload = {
    name: $('int-name').value.trim(),
    endpointUrl: $('int-url').value.trim(),
    httpMethod: $('int-method').value,
    description: $('int-desc').value.trim() || null,
    active: $('int-active').checked
  };

  try {
    if (id) {
      await api('/api/integrations/' + id, { method: 'PUT', body: payload });
      toast('Integration updated', 'success');
    } else {
      await api('/api/integrations', { method: 'POST', body: payload });
      toast('Integration created', 'success');
    }
    closeModal('modal-integration');
    await loadIntegrations();
    loadDashboard();
  } catch (error) {
    showFormError('integration-error', error.message);
  }
}

/* ----------------------------------------------- toggle active / delete */

async function toggleActive(item) {
  try {
    await api('/api/integrations/' + item.id, {
      method: 'PUT',
      body: {
        name: item.name,
        endpointUrl: item.endpointUrl,
        httpMethod: item.httpMethod,
        description: item.description,
        active: !item.active
      }
    });
    toast('Integration ' + (item.active ? 'deactivated' : 'activated'), 'success');
    await loadIntegrations();
    loadDashboard();
  } catch (error) {
    toast(error.message, 'error');
  }
}

async function deleteIntegration(item) {
  const ok = window.confirm(
    'Delete "' + item.name + '"?\n\nIts transaction history will also be deleted. This cannot be undone.');
  if (!ok) {
    return;
  }
  try {
    await api('/api/integrations/' + item.id, { method: 'DELETE' });
    toast('Integration deleted', 'success');
    await loadIntegrations();
    loadDashboard();
  } catch (error) {
    toast(error.message, 'error');
  }
}

/* ----------------------------------------------------------- execute modal */

function samplePayloadFor(item) {
  const url = item.endpointUrl.toLowerCase();
  if (url.indexOf('/payments') !== -1) {
    return '{\n  "orderId": "ORD-2001",\n  "amount": 1500,\n  "currency": "INR"\n}';
  }
  if (url.indexOf('/orders') !== -1) {
    return '{\n  "customerId": "CUST-001",\n  "item": "Keyboard",\n  "quantity": 2\n}';
  }
  return '{}';
}

function openExecuteModal(item) {
  $('exec-id').value = item.id;
  $('execute-modal-title').textContent = 'Execute: ' + item.name;
  $('exec-meta').innerHTML = '<span class="badge badge-info">' + esc(item.httpMethod) + '</span> ' +
    '<code>' + esc(item.endpointUrl) + '</code>' +
    (item.active ? '' : ' <span class="badge badge-warn">Inactive: activate it first</span>');

  const isGet = item.httpMethod === 'GET';
  $('exec-payload-field').hidden = isGet;
  $('exec-payload').value = isGet ? '' : samplePayloadFor(item);

  const result = $('exec-result');
  result.hidden = true;
  result.innerHTML = '';

  $('btn-run-execute').disabled = false;
  $('btn-run-execute').textContent = 'Execute';
  openModal('modal-execute');
}

async function runExecute() {
  const id = $('exec-id').value;
  const item = findIntegration(Number(id));
  const button = $('btn-run-execute');
  const result = $('exec-result');

  let body = null;
  if (item && item.httpMethod === 'POST') {
    body = $('exec-payload').value.trim();
    if (body) {
      try {
        JSON.parse(body);
      } catch (e) {
        result.hidden = false;
        result.innerHTML = '<div class="form-error">The payload is not valid JSON.</div>';
        return;
      }
    }
  }

  button.disabled = true;
  button.textContent = 'Running...';
  result.hidden = true;

  try {
    const tx = await api('/api/integrations/' + id + '/execute', { method: 'POST', body: body || null });

    result.hidden = false;
    result.innerHTML =
      '<div class="detail-meta">' +
        '<span>Transaction <strong>#' + tx.id + '</strong></span>' +
        '<span>Status ' + statusBadge(tx.status) + '</span>' +
        '<span>HTTP ' + httpCell(tx.httpStatusCode) + '</span>' +
        '<span>Time <strong>' + fmtMs(tx.executionTime) + '</strong></span>' +
      '</div>' +
      (tx.errorMessage ? '<div class="form-error">' + esc(tx.errorMessage) + '</div>' : '') +
      '<div class="viewer-label" style="margin-top:12px">Response</div>' +
      '<pre class="viewer">' + esc(prettyJson(tx.responsePayload) || '(no response body)') + '</pre>';

    toast('Executed: ' + tx.status, tx.status === 'SUCCESS' ? 'success' : 'error');
    loadDashboard();
  } catch (error) {
    result.hidden = false;
    result.innerHTML = '<div class="form-error">' + esc(error.message) + '</div>';
  } finally {
    button.disabled = false;
    button.textContent = 'Execute';
  }
}

/* ------------------------------------------------------------ event wiring */

document.addEventListener('DOMContentLoaded', function () {
  $('btn-add-integration').addEventListener('click', function () { openIntegrationModal(null); });
  $('integration-form').addEventListener('submit', saveIntegration);
  $('btn-run-execute').addEventListener('click', runExecute);

  $('integrations-body').addEventListener('click', function (event) {
    const button = event.target.closest('button[data-action]');
    if (!button) {
      return;
    }
    const item = findIntegration(Number(button.dataset.id));
    if (!item) {
      return;
    }
    switch (button.dataset.action) {
      case 'execute': openExecuteModal(item); break;
      case 'toggle': toggleActive(item); break;
      case 'edit': openIntegrationModal(item); break;
      case 'delete': deleteIntegration(item); break;
    }
  });
});