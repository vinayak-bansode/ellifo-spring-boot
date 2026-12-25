(() => {
  const API_HOST = ['localhost', '127.0.0.1'].includes(window.location.hostname)
    ? 'http://localhost:3000'
    : 'https://ellifo.com';
  const API = `${API_HOST}/api/public/support/conversations`;
  const key = 'ellifo_support_session_v1';
  let session = sessionStorage.getItem(key);
  if (!session) {
    const bytes = new Uint8Array(24);
    crypto.getRandomValues(bytes);
    session = Array.from(bytes, (x) => x.toString(16).padStart(2, '0')).join('');
    sessionStorage.setItem(key, session);
  }
  let conversationId = null;
  let lastId = 0;
  let poll = null;
  let unreadCount = 0;
  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' }[c]));
  const style = document.createElement('style');
  style.textContent = `
    #ellifo-chat-launch{position:relative;display:grid;place-items:center;width:48px;height:48px;padding:0;border:1px solid #ffffff33;border-radius:16px;background:#087f83;color:white;box-shadow:0 10px 15px -3px #0000001a,0 4px 6px -4px #0000001a;cursor:pointer;transition:transform .18s,background .18s}
    #ellifo-chat-launch:hover{transform:scale(1.1);background:#076c70}
    #ellifo-chat-launch:focus-visible{outline:3px solid #f2b544;outline-offset:3px}
    #ellifo-chat-launch .badge{position:absolute;right:-5px;top:-5px;display:flex;align-items:center;justify-content:center;min-width:19px;height:19px;padding:0 5px;border:2px solid #fff;border-radius:12px;background:#d64b43;color:#fff;font:700 10px/1 system-ui}
    #ellifo-chat-launch .badge[hidden]{display:none}
    #ellifo-chat-launch .chat-tip{position:absolute;right:calc(100% + 10px);padding:7px 10px;border-radius:8px;background:#102b37;color:white;font:600 12px system-ui;white-space:nowrap;opacity:0;pointer-events:none;transition:opacity .15s}
    #ellifo-chat-launch:hover .chat-tip,#ellifo-chat-launch:focus-visible .chat-tip{opacity:1}
    #ellifo-chat{position:fixed;right:24px;bottom:210px;z-index:1001;width:min(370px,calc(100vw - 28px));height:min(540px,calc(100dvh - 230px));background:white;border:1px solid #dbe4e7;border-radius:18px;box-shadow:0 18px 60px #102b3740;display:none;overflow:hidden;color:#152b37;font:14px system-ui}
    #ellifo-chat.open{display:flex;flex-direction:column}
    #ellifo-chat header{background:#102b37;color:#fff;padding:17px 18px;display:flex;justify-content:space-between;align-items:center}
    #ellifo-chat .bot-avatar{display:grid;place-items:center;width:40px;height:40px;border-radius:12px;margin-right:11px;background:#087f83;color:#fff}
    #ellifo-chat header strong{font-size:16px}
    #ellifo-chat-close{border:0;color:#fff;background:transparent;font-size:22px;cursor:pointer}
    #ellifo-chat-feed{flex:1;overflow:auto;padding:15px;background:#f5f8f9}
    #ellifo-chat-feed .bubble{white-space:pre-wrap;max-width:88%;padding:10px 12px;border-radius:13px;margin:7px 0;background:#fff;border:1px solid #e3eaec;line-height:1.45}
    #ellifo-chat-feed .mine{margin-left:auto;background:#e4f4f1;border-color:#cbe9e4}
    #ellifo-chat-feed .hint{color:#60727b;font-size:12px;margin:0 0 9px}
    #ellifo-chat-actions{display:flex;flex-wrap:wrap;gap:7px;margin-top:10px}
    #ellifo-chat-actions a,#ellifo-chat-actions button{border:1px solid #91c6c4;border-radius:16px;background:white;color:#076c70;padding:7px 10px;font:inherit;font-size:12px;text-decoration:none;cursor:pointer}
    #ellifo-chat-form{display:flex;gap:8px;padding:12px;border-top:1px solid #e5ecee}
    #ellifo-chat-input{min-width:0;flex:1;resize:none;border:1px solid #d4dfe2;border-radius:11px;padding:10px;font:inherit;max-height:90px}
    #ellifo-chat-form button{border:0;border-radius:11px;background:#087f83;color:white;padding:0 14px;font-weight:600;cursor:pointer}
    #ellifo-chat-error{color:#a33232;padding:0 13px 8px;font-size:12px}
    @media(max-width:639px){#ellifo-chat{right:10px;bottom:176px;width:calc(100vw - 20px);height:min(540px,calc(100dvh - 194px))}}
  `;
  document.head.appendChild(style);
  const root = document.createElement('div');
  root.innerHTML = `<button id="ellifo-chat-launch" aria-label="Open Ellifo support chat"><svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/><path d="M8 9h8M8 13h5"/></svg><span class="chat-tip">Chat with Ellifo</span><span class="badge" id="ellifo-chat-badge" hidden></span></button><section id="ellifo-chat" aria-label="Ellifo support chat"><header><span class="bot-avatar"><svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/><path d="M8 9h8M8 13h5"/></svg></span><div style="flex:1"><strong>Ellifo Support</strong><div style="font-size:12px;opacity:.8">We’re here to help</div></div><button id="ellifo-chat-close" aria-label="Close chat">×</button></header><div id="ellifo-chat-feed"><p class="hint">Ask a question or choose a shortcut. A support teammate can join this conversation.</p><div id="ellifo-chat-actions"><a href="https://ellifo.com/products.html">Explore features</a><a href="https://ellifo.com/pricing.html">School ERP pricing</a><a href="https://ellifo.com/contact.html">Book a free demo</a><a href="https://app.ellifo.com">Start free trial</a><button type="button" id="ellifo-chat-human">Talk to the Ellifo team</button></div></div><div id="ellifo-chat-error" role="status"></div><form id="ellifo-chat-form"><textarea id="ellifo-chat-input" rows="1" maxlength="10000" placeholder="Type your message…" aria-label="Type your message"></textarea><button type="submit">Send</button></form></section>`;
  document.body.appendChild(root);
  const launchButton = root.querySelector('#ellifo-chat-launch');
  const quickContact = document.querySelector('#quick-contact');
  if (quickContact) quickContact.insertBefore(launchButton, quickContact.firstChild);
  const panel = root.querySelector('#ellifo-chat');
  const feed = root.querySelector('#ellifo-chat-feed');
  const error = root.querySelector('#ellifo-chat-error');
  const setOpen = (open) => { panel.classList.toggle('open', open); if (open) { openConversation(); startPolling(); } };
  launchButton.addEventListener('click', () => setOpen(!panel.classList.contains('open')));
  root.querySelector('#ellifo-chat-close').addEventListener('click', () => setOpen(false));
  const api = async (url, options = {}) => {
    const response = await fetch(url, { ...options, headers: { 'Content-Type':'application/json', ...(options.headers || {}) } });
    if (!response.ok) {
      console.error(`[Ellifo support chat] API returned ${response.status}: ${url}`);
      throw new Error('Support chat is temporarily unavailable. Please try again.');
    }
    return response.json();
  };
  function updateBadge(count) {
    unreadCount = Number(count) || 0;
    const badge = root.querySelector('#ellifo-chat-badge');
    badge.hidden = unreadCount < 1;
    badge.textContent = unreadCount > 99 ? '99+' : String(unreadCount);
    launchButton.setAttribute('aria-label', unreadCount ? `Open Ellifo support chat, ${unreadCount} unread messages` : 'Open Ellifo support chat');
  }
  async function refreshUnread() {
    try {
      const data = await api(`${API}/unread?session_token=${encodeURIComponent(session)}`);
      if (data.conversation_id) {
        conversationId = data.conversation_id;
        startPolling();
      }
      updateBadge(data.unread_count);
    } catch (_) {}
  }
  function startPolling() {
    if (poll) return;
    poll = setInterval(() => panel.classList.contains('open') ? refresh() : refreshUnread(), 5000);
  }
  async function openConversation() {
    if (conversationId) return refresh();
    try {
      const data = await api(API, { method:'POST', body:JSON.stringify({ session_token:session }) });
      conversationId = data.conversation.id;
      startPolling();
      await refresh();
      error.textContent = '';
    } catch (e) { error.textContent = e.message; }
  }
  async function refresh() {
    if (!conversationId) return;
    try {
      const data = await api(`${API}/${conversationId}/messages?session_token=${encodeURIComponent(session)}&after_id=${lastId}`);
      for (const message of data.messages || []) {
        const bubble = document.createElement('div');
        bubble.className = `bubble ${message.sender_type === 'VISITOR' ? 'mine' : ''}`;
        const time = new Date(message.created_at).toLocaleTimeString([], { hour:'numeric', minute:'2-digit' });
        bubble.innerHTML = `${esc(message.body)}<div class="hint" style="text-align:right;margin-top:5px">${esc(time)}</div>`;
        feed.appendChild(bubble);
        lastId = Math.max(lastId, Number(message.id) || 0);
      }
      if ((data.messages || []).length) feed.scrollTop = feed.scrollHeight;
      error.textContent = '';
      await refreshUnread();
    } catch (e) { error.textContent = e.message; }
  }
  root.querySelector('#ellifo-chat-human').addEventListener('click', () => {
    root.querySelector('#ellifo-chat-input').value = 'Please connect me with the Ellifo support team.';
    root.querySelector('#ellifo-chat-input').focus();
  });
  root.querySelector('#ellifo-chat-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const input = root.querySelector('#ellifo-chat-input');
    const body = input.value.trim();
    if (!body) return;
    try {
      if (!conversationId) await openConversation();
      await api(`${API}/${conversationId}/messages`, { method:'POST', body:JSON.stringify({ session_token:session, body, client_message_id:crypto.randomUUID() }) });
      input.value = '';
      await refresh();
    } catch (e) { error.textContent = e.message; }
  });
  refreshUnread();
})();
