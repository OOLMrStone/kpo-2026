const submissionForm = document.querySelector('#submission');
const lookup = document.querySelector('#lookup');
const uploadStatus = document.querySelector('#upload-status');
const reportStatus = document.querySelector('#report-status');
const rows = document.querySelector('#submissions');
const dateFormat = new Intl.DateTimeFormat('ru', { dateStyle: 'short', timeStyle: 'short' });
const statuses = {
  PASSED: ['Проверка пройдена', 'good'],
  FAILED: ['Проверка не пройдена', 'bad'],
  RECEIVED: ['Приём файла не подтверждён', 'neutral'],
  STORED: ['Файл сохранён. Отчёт пока отсутствует', 'neutral'],
  STORE_ERROR: ['Хранилище не подтвердило приём файла', 'bad'],
  ANALYSIS_ERROR: ['Файл сохранён. Анализатор недоступен', 'bad'],
};
let activeLookup;

submissionForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const data = new FormData(submissionForm);
  if (data.get('file').size > 5 * 1024 * 1024) {
    showStatus(uploadStatus, 'Файл больше 5 МиБ.', 'bad');
    return;
  }
  const button = submissionForm.querySelector('button');
  button.disabled = true;
  showStatus(uploadStatus, 'Файл проверяется…');
  try {
    const response = await fetch('/api/submissions', { method: 'POST', body: data });
    const body = await response.json().catch(() => null);
    const result = body?.submission ?? body;
    if (!result?.id) {
      const fallback = response.status === 413 ? 'Файл больше 5 МиБ.' : 'Не удалось отправить файл.';
      throw new Error(body?.detail || body?.message || fallback);
    }
    const [label, tone] = statuses[result.status];
    showStatus(uploadStatus, body?.detail || label, tone);
    if (response.ok) submissionForm.elements.file.value = '';
    lookup.elements.assignmentId.value = data.get('assignmentId');
    await showReports(result.id);
  } catch (error) {
    showStatus(uploadStatus, error instanceof TypeError ? 'Gateway недоступен.' : error.message, 'bad');
  } finally {
    button.disabled = false;
  }
});

lookup.addEventListener('submit', (event) => {
  event.preventDefault();
  showReports();
});

async function showReports(expandedId) {
  activeLookup?.abort();
  const controller = new AbortController();
  activeLookup = controller;
  const assignmentId = lookup.elements.assignmentId.value;
  rows.replaceChildren();
  showStatus(reportStatus, 'Получаем результаты…');

  try {
    const response = await fetch('/api/assignments/' + encodeURIComponent(assignmentId) + '/reports',
      { signal: controller.signal });
    const results = await response.json();
    if (!response.ok) throw new Error(results.detail || results.message || 'Сводка недоступна.');
    if (activeLookup !== controller) return;
    if (results.length === 0) {
      showStatus(reportStatus, 'По этому заданию пока нет сдач.');
      return;
    }
    const passed = results.filter(({ status }) => status === 'PASSED').length;
    const failed = results.filter(({ status }) => status === 'FAILED').length;
    showStatus(reportStatus, ['Сдач ' + results.length, 'Прошли ' + passed, 'Замечания ' + failed,
      'Без результата ' + (results.length - passed - failed)].join(' · '));
    rows.replaceChildren(...results.map((result) => renderRow(result, expandedId)));
  } catch (error) {
    if (error.name !== 'AbortError' && activeLookup === controller) {
      showStatus(reportStatus, error instanceof TypeError ? 'Gateway недоступен.' : error.message, 'bad');
    }
  }
}

function renderRow(result, expandedId) {
  const [label, tone] = statuses[result.status];
  const row = document.createElement('li');
  const details = document.createElement('details');
  const summary = document.createElement('summary');
  const verdict = element('span', label);
  verdict.className = 'verdict';
  verdict.dataset.tone = tone;
  summary.append(element('strong', result.student), verdict);
  details.append(summary, element('p', result.filename + ' · ' + dateFormat.format(new Date(result.submittedAt))));
  if (result.report) {
    const checks = document.createElement('ul');
    for (const check of result.report.checks) checks.append(element('li', check.message));
    details.append(checks);
  }
  details.open = result.id === expandedId;
  row.append(details);
  return row;
}

function element(tag, text) {
  const node = document.createElement(tag);
  node.textContent = text;
  return node;
}

function showStatus(node, text, tone = 'neutral') {
  node.textContent = text;
  node.dataset.tone = tone;
  node.hidden = false;
}
