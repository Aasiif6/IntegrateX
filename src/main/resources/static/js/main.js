/* =====================================================================
   IntegrateX - navigation (loaded last)
   ===================================================================== */

const VIEWS = {
  dashboard:    { title: 'Dashboard',           load: function () { loadDashboard(); } },
  integrations: { title: 'Integrations',        load: function () { loadIntegrations(); } },
  transactions: { title: 'Transaction History', load: function () { loadTransactions(); } },
  failures:     { title: 'Failure Management',  load: function () { loadFailures(); } },
  webhooks:     { title: 'Webhooks',            load: function () { loadWebhooks(); } }
};

let currentView = 'dashboard';

function showView(name) {
  if (!VIEWS[name]) {
    name = 'dashboard';
  }
  currentView = name;

  Object.keys(VIEWS).forEach(function (key) {
    $('view-' + key).hidden = (key !== name);
  });

  document.querySelectorAll('.nav-link').forEach(function (link) {
    link.classList.toggle('active', link.dataset.view === name);
  });

  $('page-title').textContent = VIEWS[name].title;
  $('sidebar').classList.remove('open');

  VIEWS[name].load();
  // The Failures badge in the sidebar comes from the dashboard stats.
  if (name !== 'dashboard') {
    loadDashboard();
  }
}

function routeFromHash() {
  showView(window.location.hash.replace('#', '') || 'dashboard');
}

document.addEventListener('DOMContentLoaded', function () {
  window.addEventListener('hashchange', routeFromHash);

  $('btn-refresh').addEventListener('click', function () {
    VIEWS[currentView].load();
    if (currentView !== 'dashboard') {
      loadDashboard();
    }
    toast('Refreshed', 'success');
  });

  $('menu-btn').addEventListener('click', function () {
    $('sidebar').classList.toggle('open');
  });

  routeFromHash();
});