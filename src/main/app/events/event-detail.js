(() => {
  const root = document.querySelector('[data-event-detail-page]');
  if (!root) return;
  const id = root.dataset.eventId;
  const title = root.querySelector('[data-event-detail-title]');
  const type = root.querySelector('[data-event-detail-type]');
  const byline = root.querySelector('[data-event-detail-byline]');
  const meta = root.querySelector('[data-event-detail-meta]');
  const body = root.querySelector('[data-event-detail-body]');
  const attachmentSection = root.querySelector('[data-event-detail-attachments]');
  const attachmentList = root.querySelector('[data-event-detail-files]');
  const error = root.querySelector('[data-event-detail-error]');
  const edit = root.querySelector('[data-event-detail-edit]');
  const remove = root.querySelector('[data-event-detail-delete]');

  async function request(path, options = {}) {
    const response = await fetch(path.startsWith('/api/') ? path : `/api${path}`, {
      credentials: 'same-origin',
      headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) },
      ...options,
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
    return payload.data ?? payload;
  }

  function dateLabel(value) {
    if (!value) return '—';
    const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value));
    if (!match) return '—';
    return new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'long', year: 'numeric' })
      .format(new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3])));
  }

  function sanitizeHtml(html) {
    const doc = new DOMParser().parseFromString(String(html ?? ''), 'text/html');
    doc.querySelectorAll('script,style,iframe,object,embed,form,svg,math').forEach((node) => node.remove());
    const allowed = new Set(['P','BR','DIV','SPAN','STRONG','B','EM','I','U','S','UL','OL','LI','BLOCKQUOTE','H1','H2','H3','H4','H5','H6','A','IMG','HR','TABLE','THEAD','TBODY','TR','TD','TH','SUB','SUP']);
    [...doc.body.querySelectorAll('*')].forEach((node) => {
      if (!allowed.has(node.tagName)) {
        node.replaceWith(...Array.from(node.childNodes));
        return;
      }
      [...node.attributes].forEach((attribute) => {
        const key = attribute.name.toLowerCase();
        if (key.startsWith('on') || key === 'srcdoc') node.removeAttribute(attribute.name);
        else if (key === 'href' && node.tagName === 'A' && !/^(https?:|mailto:|\/|#)/i.test(attribute.value.trim())) node.removeAttribute('href');
        else if (key === 'src' && node.tagName === 'IMG' && !/^(https?:|\/|data:image\/(png|jpe?g|gif|webp);base64,)/i.test(attribute.value.trim())) node.removeAttribute('src');
        else if (key === 'style') {
          const safe = attribute.value.split(';').filter((part) => {
            const [property, ...rest] = part.split(':');
            return ['color','background-color','text-align','font-weight','font-style','text-decoration','font-size'].includes(property?.trim().toLowerCase())
              && /^[#(),.%\w\s-]+$/.test(rest.join(':').trim());
          });
          if (safe.length) node.setAttribute('style', safe.join(';'));
          else node.removeAttribute('style');
        } else if (!['alt','title','width','height','style'].includes(key)) node.removeAttribute(attribute.name);
      });
      if (node.tagName === 'A' && node.hasAttribute('href')) node.setAttribute('rel', 'noopener noreferrer');
    });
    return doc.body.innerHTML;
  }

  function addMeta(label, value) {
    const item = document.createElement('div');
    const caption = document.createElement('span');
    caption.textContent = label;
    const content = document.createElement('strong');
    content.textContent = value || '—';
    item.append(caption, content);
    meta.append(item);
  }

  function renderAttachments(files) {
    if (!Array.isArray(files) || !files.length) return;
    attachmentList.replaceChildren();
    files.forEach((file) => {
      const urlValue = String(file.url || '');
      let url;
      try { url = new URL(urlValue, window.location.origin); } catch (_) { return; }
      if (!/^https?:$/.test(url.protocol) || url.origin !== window.location.origin) return;
      const link = document.createElement('a');
      link.href = url.pathname + url.search;
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
      link.textContent = file.original_name || file.filename || 'Download attachment';
      attachmentList.append(link);
    });
    attachmentSection.hidden = !attachmentList.childElementCount;
  }

  async function load() {
    try {
      const record = await request(`/api/academic-planner/${encodeURIComponent(id)}`);
      title.textContent = record.title || 'Event or announcement';
      type.textContent = record.type || 'EVENT';
      byline.textContent = [record.creator_name, record.created_at ? `Created ${dateLabel(record.created_at)}` : '']
        .filter(Boolean).join(' · ');
      edit.href = `/events/${encodeURIComponent(id)}/edit`;
      [
        ['Start date', dateLabel(record.start_date)],
        ['End date', dateLabel(record.end_date || record.start_date)],
        ['Location', record.location || '—'],
        ['Status', record.status || '—'],
        ['Priority', record.priority || 'Normal'],
        ['Audience', Array.isArray(record.target_audience) && record.target_audience.length
          ? `${record.target_audience.length} selected class${record.target_audience.length === 1 ? '' : 'es'}`
          : 'Whole school'],
      ].forEach(([label, value]) => addMeta(label, value));
      body.innerHTML = sanitizeHtml(record.body || '<p>No description was added.</p>');
      renderAttachments(record.attachments);
    } catch (loadError) {
      body.textContent = '';
      error.textContent = loadError.message || 'Could not load this event or announcement.';
      error.hidden = false;
    }
  }

  remove.addEventListener('click', async () => {
    if (!window.confirm('Delete this event or announcement?')) return;
    remove.disabled = true;
    try {
      await request(`/api/academic-planner/delete?ids=${encodeURIComponent(id)}`, { method: 'DELETE' });
      if (typeof window.showToast === 'function') window.showToast('Event or announcement deleted.', 'success');
      window.location.assign('/events');
    } catch (deleteError) {
      error.textContent = deleteError.message || 'Could not delete this item.';
      error.hidden = false;
      remove.disabled = false;
    }
  });

  load();
})();
