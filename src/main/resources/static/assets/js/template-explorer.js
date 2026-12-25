// Template gallery explorer: checkbox filters (type, board, orientation),
// search, result count and the mobile filter drawer. Cards are static HTML
// ([data-gallery-item]) so search engines index every template; previews use
// the lightbox in design-gallery.js.
(function () {
    const root = document.getElementById('template-catalogue');
    if (!root) return;

    const items = [...root.querySelectorAll('[data-gallery-item]')];
    const boxes = [...root.querySelectorAll('input[type="checkbox"][data-filter]')];
    const search = root.querySelector('[data-filter-search]');
    const empty = root.querySelector('[data-empty-state]');
    const drawer = root.querySelector('[data-filter-drawer]');

    function selected(group) {
        return boxes.filter((b) => b.dataset.filter === group && b.checked).map((b) => b.value);
    }

    function apply() {
        const types = selected('type');
        const boards = selected('board');
        const orientations = selected('orientation');
        const query = (search?.value || '').trim().toLowerCase();
        let shown = 0;

        items.forEach((item) => {
            const match =
                (!types.length || types.includes(item.dataset.type)) &&
                (!boards.length || boards.includes(item.dataset.board)) &&
                (!orientations.length || orientations.includes(item.dataset.orientation)) &&
                (!query || item.dataset.search.includes(query));
            item.classList.toggle('hidden', !match);
            if (match) shown++;
        });

        root.querySelectorAll('[data-result-count]').forEach((el) => (el.textContent = shown));
        empty?.classList.toggle('hidden', shown > 0);
        const active = types.length + boards.length + orientations.length + (query ? 1 : 0);
        root.querySelectorAll('[data-active-count]').forEach((el) => {
            el.textContent = active;
            el.classList.toggle('hidden', !active);
        });
        renderChips(query);
        syncPills(types);
    }

    // Removable chips for every active filter, shown above the grid
    const chips = root.querySelector('[data-active-chips]');
    function renderChips(query) {
        if (!chips) return;
        chips.replaceChildren();
        const make = (label, onRemove) => {
            const b = document.createElement('button');
            b.type = 'button';
            b.className =
                'inline-flex items-center gap-1 pl-3 pr-2 py-1 rounded-full bg-white ring-1 ring-slate-200 text-xs font-semibold text-[#0B1B50] hover:ring-[#1fc3b4]';
            b.innerHTML = '<span></span><span class="material-symbols-outlined text-[16px] text-slate-400">close</span>';
            b.firstChild.textContent = label;
            b.setAttribute('aria-label', 'Remove filter ' + label);
            b.addEventListener('click', () => {
                onRemove();
                apply();
            });
            chips.appendChild(b);
        };
        boxes
            .filter((b) => b.checked)
            .forEach((b) => make(b.closest('label').querySelector('span span').textContent, () => (b.checked = false)));
        if (query) make('“' + query + '”', () => (search.value = ''));
    }

    // Category pills in the hero: pick one template type (or all)
    const pills = [...document.querySelectorAll('[data-quick-type]')];
    const PILL_ON = ['bg-[#0B1B50]', 'text-white', 'ring-[#0B1B50]', 'shadow-md'];
    const PILL_OFF = ['bg-white/80', 'text-[#0B1B50]', 'ring-slate-200', 'hover:ring-[#1fc3b4]', 'hover:bg-white'];
    function syncPills(types) {
        pills.forEach((p) => {
            const on = p.dataset.quickType === 'all' ? types.length === 0 : types.length === 1 && types[0] === p.dataset.quickType;
            p.setAttribute('aria-pressed', on);
            PILL_ON.forEach((c) => p.classList.toggle(c, on));
            PILL_OFF.forEach((c) => p.classList.toggle(c, !on));
        });
    }
    pills.forEach((p) =>
        p.addEventListener('click', () => {
            boxes.filter((b) => b.dataset.filter === 'type').forEach((b) => (b.checked = b.value === p.dataset.quickType));
            apply();
            root.scrollIntoView({ behavior: 'smooth', block: 'start' });
        })
    );

    boxes.forEach((b) => b.addEventListener('change', apply));
    search?.addEventListener('input', apply);
    root.querySelectorAll('[data-filter-clear]').forEach((btn) =>
        btn.addEventListener('click', () => {
            boxes.forEach((b) => (b.checked = false));
            if (search) search.value = '';
            apply();
        })
    );

    // Mobile drawer
    function setDrawer(open) {
        if (!drawer) return;
        drawer.classList.toggle('hidden', !open);
        document.body.style.overflow = open ? 'hidden' : '';
    }
    root.querySelectorAll('[data-filter-open]').forEach((b) => b.addEventListener('click', () => setDrawer(true)));
    root.querySelectorAll('[data-filter-close]').forEach((b) => b.addEventListener('click', () => setDrawer(false)));
    drawer?.addEventListener('click', (e) => {
        if (e.target === drawer) setDrawer(false);
    });
    window.addEventListener('resize', () => {
        if (window.innerWidth >= 1024) document.body.style.overflow = '';
    });

    // Deep links: template-gallery.html?type=id-cards (or #id-cards)
    const wanted = new URLSearchParams(location.search).get('type') || location.hash.replace('#', '');
    const preset = boxes.find((b) => b.dataset.filter === 'type' && b.value === wanted);
    if (preset) preset.checked = true;
    apply();
})();
