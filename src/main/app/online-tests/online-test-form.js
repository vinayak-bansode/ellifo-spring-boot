(() => {
  const page = document.querySelector('[data-test-editor]');
  if (!page) return;
  const $ = selector => page.querySelector(selector);
  const form = $('[data-test-editor-form]');
  const fields = form.elements;
  const questionHost = $('[data-editor-questions]');
  const errorBox = $('[data-editor-error]');
  const formulaDialog = document.querySelector('[data-formula-dialog]');
  const bankDialog = document.querySelector('[data-bank-dialog]');
  let testId = Number(page.dataset.testId) || null;
  let standards = [], subjects = [], questions = [], bank = [];
  let step = 0, locked = false, saving = false, dirty = false, activeInput = null, previewTimer;
  const can = permission => Boolean(window.EllifoPermissions?.can(permission));
  const text = (tag, value, className) => { const el = document.createElement(tag); el.textContent = value; if (className) el.className = className; return el; };
  const showError = message => { errorBox.textContent = message; errorBox.hidden = !message; };
  const rich = (host, value) => window.EllifoTestContent.render(host, value);
  async function request(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  function draft(source = {}) {
    return { question_text: source.question_text || '', marks: Number(source.marks) || 1, explanation: source.explanation || '',
      options: (source.OnlineTestOptions || source.options || [{}, {}]).map(option => ({ option_text: option.option_text || '', is_correct: Boolean(option.is_correct) })) };
  }
  function refillSubjects(selected = '') {
    const select = fields.namedItem('subject_id');
    const standardId = fields.namedItem('standard_id').value;
    select.replaceChildren(new Option(standardId ? 'Select subject' : 'Select class first', ''));
    subjects.filter(row => String(row.standard_id) === standardId).forEach(row => select.add(new Option(row.name, String(row.id))));
    select.disabled = !standardId;
    select.value = String(selected);
  }
  function updateTotals() {
    const marks = questions.reduce((sum, question) => sum + Number(question.marks || 0), 0);
    $('[data-editor-totals]').textContent = `${questions.length} questions · ${marks} marks`;
    $('[data-question-summary]').textContent = `${questions.length} questions · ${marks} marks`;
  }
  function action(label, handler, className = 'secondary-button') {
    const button = text('button', label, className); button.type = 'button'; button.disabled = locked;
    button.addEventListener('click', handler); return button;
  }
  function editor(label, value, onInput, rows = 3) {
    const wrapper = text('label', label); const input = document.createElement('textarea');
    input.rows = rows; input.value = value; input.disabled = locked; input.spellcheck = false;
    input.addEventListener('focus', () => { activeInput = input; });
    input.addEventListener('input', () => { onInput(input.value); dirty = true; });
    wrapper.append(input); return wrapper;
  }
  function renderQuestionPreview(host, question, index) {
    window.MathJax?.typesetClear?.([host]); host.replaceChildren();
    const title = text('div', '', 'test-preview-prompt'); host.append(title); rich(title, question.question_text);
    const options = text('ol', '', 'test-preview-options');
    question.options.forEach(option => {
      const row = document.createElement('li'); const content = document.createElement('span');
      if (option.is_correct) row.classList.add('is-correct');
      row.append(content); rich(content, option.option_text); options.append(row);
    });
    host.append(options);
    if (question.explanation) { const heading = text('strong', 'Explanation'); const explanation = text('div', '', 'test-preview-explanation'); host.append(heading, explanation); rich(explanation, question.explanation); }
    host.setAttribute('aria-label', `Preview of question ${index + 1}`);
  }
  function renderQuestions() {
    window.MathJax?.typesetClear?.([questionHost]); questionHost.replaceChildren();
    questions.forEach((question, index) => {
      const card = text('article', '', 'test-editor-question');
      const heading = text('header', '', 'test-editor-section-heading');
      const remove = action('Remove question', () => {
        if (questions.length === 1) return showError('Keep at least one question in the test.');
        questions.splice(index, 1); dirty = true; renderQuestions();
      });
      heading.append(text('h3', `Question ${index + 1}`), remove);
      const content = document.createElement('fieldset'); content.disabled = locked;
      const prompt = editor('Question — HTML / MathML / LaTeX', question.question_text, value => { question.question_text = value; schedulePreview(); }, 4);
      prompt.querySelector('textarea').className = 'test-question-prompt';
      const marksLabel = text('label', 'Marks'); const marks = document.createElement('input');
      marks.type = 'number'; marks.min = '1'; marks.step = '1'; marks.value = question.marks;
      marks.addEventListener('input', () => { question.marks = Number(marks.value); dirty = true; updateTotals(); }); marksLabel.append(marks);
      content.append(prompt, marksLabel, text('p', 'Answer choices · select one correct answer', 'test-editor-help'));
      question.options.forEach((option, optionIndex) => {
        const row = text('div', '', 'test-editor-option'); const radio = document.createElement('input');
        radio.type = 'radio'; radio.name = `correct-${index}`; radio.checked = option.is_correct;
        radio.setAttribute('aria-label', `Correct answer: option ${optionIndex + 1} of question ${index + 1}`);
        radio.addEventListener('change', () => { question.options.forEach(item => { item.is_correct = item === option; }); dirty = true; schedulePreview(); });
        const optionEditor = editor(`Option ${String.fromCharCode(65 + optionIndex)}`, option.option_text, value => { option.option_text = value; schedulePreview(); }, 2);
        const removeOption = action('Remove', () => {
          if (question.options.length <= 2) return showError('Each question needs at least two options.');
          question.options.splice(optionIndex, 1); dirty = true; renderQuestions();
        });
        removeOption.setAttribute('aria-label', `Remove option ${optionIndex + 1}`);
        row.append(radio, optionEditor, removeOption); content.append(row);
      });
      content.append(action('+ Add option', () => { question.options.push({ option_text: '', is_correct: false }); dirty = true; renderQuestions(); }));
      content.append(editor('Explanation (optional)', question.explanation, value => { question.explanation = value; schedulePreview(); }));
      const preview = document.createElement('details'); preview.className = 'test-question-preview';
      preview.append(text('summary', 'Preview rendered question')); const previewBody = text('div', '', 'test-question-preview-body'); preview.append(previewBody);
      function schedulePreview() { if (!preview.open) return; clearTimeout(previewTimer); previewTimer = setTimeout(() => renderQuestionPreview(previewBody, question, index), 350); }
      prompt.querySelector('textarea').addEventListener('input', schedulePreview);
      preview.addEventListener('toggle', () => { if (preview.open) renderQuestionPreview(previewBody, question, index); });
      card.append(heading, content, preview); questionHost.append(card);
    }); updateTotals();
    $('[data-question-add]').disabled = locked; $('[data-math-open]').disabled = locked; $('[data-bank-open]').disabled = locked;
  }
  function validateDetails() {
    if (!fields.namedItem('title').value.trim()) throw new Error('Enter a test title.');
    if (!fields.namedItem('standard_id').value || !fields.namedItem('subject_id').value) throw new Error('Choose a class and subject.');
    const duration = Number(fields.namedItem('duration_minutes').value);
    if (!Number.isInteger(duration) || duration < 1) throw new Error('Enter a duration of at least one whole minute.');
  }
  function validateQuestions() {
    if (!questions.length) throw new Error('Add at least one question.');
    questions.forEach((question, index) => {
      if (!question.question_text.trim()) throw new Error(`Enter question ${index + 1}.`);
      if (!Number.isInteger(question.marks) || question.marks < 1) throw new Error(`Enter positive whole marks for question ${index + 1}.`);
      if (question.options.length < 2 || question.options.some(option => !option.option_text.trim())) throw new Error(`Fill in at least two answer choices for question ${index + 1}.`);
      if (question.options.filter(option => option.is_correct).length !== 1) throw new Error(`Choose one correct answer for question ${index + 1}.`);
    });
  }
  function renderPreview() {
    $('[data-preview-title]').textContent = fields.namedItem('title').value;
    $('[data-preview-meta]').textContent = `${fields.namedItem('standard_id').selectedOptions[0]?.textContent} · ${fields.namedItem('subject_id').selectedOptions[0]?.textContent} · ${fields.namedItem('duration_minutes').value} minutes · ${questions.reduce((sum, q) => sum + q.marks, 0)} marks`;
    rich($('[data-preview-instructions]'), fields.namedItem('instructions').value);
    const host = $('[data-editor-preview]'); window.MathJax?.typesetClear?.([host]); host.replaceChildren();
    questions.forEach((question, index) => { const card = text('article', '', 'test-preview-question'); card.append(text('h3', `Question ${index + 1} · ${question.marks} marks`)); const content = document.createElement('div'); card.append(content); renderQuestionPreview(content, question, index); host.append(card); });
  }
  function go(next) {
    if (saving) return;
    try { if (next > 0) validateDetails(); if (next > 1 && !locked) validateQuestions(); }
    catch (error) { showError(error.message); return; }
    showError(''); step = next;
    page.querySelectorAll('[data-editor-panel]').forEach(panel => { panel.hidden = Number(panel.dataset.editorPanel) !== step; });
    page.querySelectorAll('[data-editor-step]').forEach(button => { const selected = Number(button.dataset.editorStep) === step; button.classList.toggle('active', selected); button.setAttribute('aria-current', selected ? 'step' : 'false'); });
    $('[data-editor-back]').hidden = step === 0; $('[data-editor-next]').hidden = step === 2;
    $('[data-editor-next]').textContent = step === 0 ? 'Next: Questions' : 'Next: Preview';
    $('[data-editor-save]').hidden = step !== 2; $('[data-editor-save]').textContent = testId ? 'Save changes' : 'Save draft';
    $('[data-editor-publish]').hidden = step !== 2 || locked || !can('EDIT_ONLINE_TEST');
    if (step === 2) renderPreview();
    page.scrollIntoView?.({ behavior: 'smooth', block: 'start' });
  }
  async function save(publish) {
    if (saving) return;
    try {
      validateDetails(); if (!locked) validateQuestions();
      showError(''); saving = true; page.setAttribute('aria-busy', 'true');
      form.querySelectorAll('button[type="submit"], [data-editor-publish]').forEach(button => { button.disabled = true; });
      const payload = { title: fields.namedItem('title').value.trim(), standard_id: Number(fields.namedItem('standard_id').value), subject_id: Number(fields.namedItem('subject_id').value), duration_minutes: Number(fields.namedItem('duration_minutes').value), instructions: fields.namedItem('instructions').value.trim() };
      if (!locked) payload.questions = questions;
      const saved = await request(testId ? `/api/online-tests/${testId}` : '/api/online-tests/create', { method: testId ? 'PUT' : 'POST', body: JSON.stringify(payload) });
      testId = Number(saved.id || testId);
      if (publish) {
        if (!testId) throw new Error('The test was saved, but its ID was not returned. Open it from the list before publishing.');
        history.replaceState(null, '', `/online-tests/form?id=${testId}`);
        await request(`/api/online-tests/${testId}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'ACTIVE' }) });
      }
      dirty = false; window.location.assign('/online-tests');
    } catch (error) { showError(error.message); }
    finally { saving = false; page.removeAttribute('aria-busy'); form.querySelectorAll('button[type="submit"], [data-editor-publish]').forEach(button => { button.disabled = false; }); }
  }
  form.addEventListener('submit', event => { event.preventDefault(); if (step === 2) save(false); else go(step + 1); });
  form.addEventListener('input', () => { dirty = true; });
  $('[data-editor-publish]').addEventListener('click', () => save(true));
  $('[data-editor-next]').addEventListener('click', () => go(step + 1)); $('[data-editor-back]').addEventListener('click', () => go(step - 1));
  page.querySelectorAll('[data-editor-step]').forEach(button => button.addEventListener('click', () => go(Number(button.dataset.editorStep))));
  $('[data-preview-edit]').addEventListener('click', () => go(1));
  $('[data-question-add]').addEventListener('click', () => { if (locked) return; questions.push(draft()); dirty = true; renderQuestions(); questionHost.lastElementChild?.scrollIntoView?.({ block: 'center', behavior: 'smooth' }); });
  fields.namedItem('standard_id').addEventListener('change', () => { refillSubjects(); dirty = true; });
  document.querySelectorAll('[data-close-dialog]').forEach(button => button.addEventListener('click', () => button.closest('dialog').close()));
  const formulaSource = formulaDialog.querySelector('[data-formula-source]');
  function formulaPreview() { rich(formulaDialog.querySelector('[data-formula-preview]'), `\\[${formulaSource.value}\\]`); }
  $('[data-math-open]').addEventListener('click', () => { if (locked) return; if (!activeInput?.isConnected) activeInput = questionHost.querySelector('.test-question-prompt'); formulaDialog.showModal(); formulaPreview(); });
  formulaSource.addEventListener('input', formulaPreview);
  formulaDialog.querySelectorAll('[data-formula-example]').forEach(button => button.addEventListener('click', () => { formulaSource.value = button.dataset.formulaExample; formulaPreview(); }));
  formulaDialog.querySelector('[data-formula-insert]').addEventListener('click', () => {
    if (!activeInput?.isConnected || locked) return;
    activeInput.setRangeText(`\\(${formulaSource.value}\\)`, activeInput.selectionStart, activeInput.selectionEnd, 'end');
    activeInput.dispatchEvent(new Event('input', { bubbles: true })); formulaDialog.close(); activeInput.focus();
  });
  function renderBank() {
    const host = bankDialog.querySelector('[data-bank-list]'); window.MathJax?.typesetClear?.([host]); host.replaceChildren();
    const query = bankDialog.querySelector('[data-bank-search]').value.toLowerCase();
    const rows = bank.filter(row => !query || `${row.question_text} ${row.test_title}`.toLowerCase().includes(query));
    if (!rows.length) host.append(text('p', 'No questions found for this subject.'));
    rows.forEach(row => {
      const card = text('article', '', 'test-bank-question'); const prompt = document.createElement('div'); card.append(prompt); rich(prompt, row.question_text);
      const duplicate = questions.some(question => question.question_text.trim() === row.question_text.trim());
      const add = action(duplicate ? 'Already added' : 'Add question', () => {
        const existing = questions.length === 1 && !questions[0].question_text.trim() && questions[0].options.every(option => !option.option_text.trim());
        if (existing) questions = []; questions.push(draft(row)); dirty = true; renderQuestions(); renderBank();
      }); add.disabled = duplicate || locked;
      card.append(text('small', `${row.test_title || 'Question bank'} · ${row.marks || 1} marks`), add); host.append(card);
    });
  }
  $('[data-bank-open]').addEventListener('click', async () => {
    if (locked) return;
    const subject = fields.namedItem('subject_id').value; if (!subject) return showError('Choose a subject in Test Details first.');
    bankDialog.showModal(); bankDialog.querySelector('[data-bank-list]').textContent = 'Loading questions…';
    try { bank = await request(`/api/online-tests/question-bank?subject_id=${encodeURIComponent(subject)}${testId ? `&exclude_test_id=${testId}` : ''}`); renderBank(); }
    catch (error) { bankDialog.querySelector('[data-bank-list]').textContent = error.message; }
  });
  bankDialog.querySelector('[data-bank-search]').addEventListener('input', renderBank);
  window.addEventListener('beforeunload', event => { if (dirty) { event.preventDefault(); event.returnValue = ''; } });
  async function init() {
    try {
      const permission = testId ? 'EDIT_ONLINE_TEST' : 'ADD_ONLINE_TEST';
      if (!can(permission)) throw new Error('You do not have permission to use this test editor.');
      [standards, subjects] = await Promise.all([request('/api/standards/list'), request('/api/subjects/list')]);
      const select = fields.namedItem('standard_id');
      standards.forEach(row => select.add(new Option([row.class_name || row.className || row.name, row.section, row.stream].filter(Boolean).join(' - '), String(row.id))));
      if (testId) {
        const test = await request(`/api/online-tests/${testId}`);
        locked = String(test.status || 'DRAFT').toUpperCase() !== 'DRAFT';
        fields.namedItem('title').value = test.title || ''; fields.namedItem('standard_id').value = String(test.standard_id || ''); refillSubjects(test.subject_id);
        fields.namedItem('instructions').value = test.instructions || ''; fields.namedItem('duration_minutes').value = test.duration_minutes || 30;
        questions = (test.OnlineTestQuestions || test.questions || []).map(draft);
        $('[data-editor-status]').textContent = test.status || 'DRAFT';
      } else questions = [draft()];
      if (!questions.length) questions = [draft()];
      $('[data-editor-lock-notice]').hidden = !locked;
      renderQuestions(); form.hidden = false; go(0); dirty = false;
    } catch (error) { showError(error.message); }
    finally { $('[data-editor-loading]').hidden = true; }
  }
  init();
})();
