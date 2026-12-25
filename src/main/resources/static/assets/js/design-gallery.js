// Design galleries (ID card and report card designs): orientation filter and
// click-to-enlarge lightbox. Markup: [data-gallery-root] wraps
// [data-gallery-filter] buttons and [data-gallery-item] figures, each with a
// [data-gallery-open] button around its <img>.
(function () {
    const roots = document.querySelectorAll('[data-gallery-root]');
    if (!roots.length) return;

    roots.forEach((root) => {
        const buttons = root.querySelectorAll('[data-gallery-filter]');
        buttons.forEach((btn) => {
            btn.addEventListener('click', () => {
                const value = btn.dataset.galleryFilter;
                buttons.forEach((b) => {
                    const active = b === btn;
                    b.setAttribute('aria-pressed', active);
                    b.classList.toggle('bg-primary', active);
                    b.classList.toggle('text-on-primary', active);
                    b.classList.toggle('bg-surface-container-lowest', !active);
                    b.classList.toggle('text-on-surface', !active);
                });
                root.querySelectorAll('[data-gallery-item]').forEach((item) => {
                    item.classList.toggle('hidden', value !== 'all' && item.dataset.orientation !== value);
                });
            });
        });
    });

    // Lightbox shared by every gallery on the page
    const box = document.createElement('div');
    box.className = 'fixed inset-0 z-[2000] hidden items-center justify-center bg-black/80 p-4 sm:p-8';
    box.setAttribute('role', 'dialog');
    box.setAttribute('aria-modal', 'true');
    box.innerHTML =
        '<button type="button" data-lb-close aria-label="Close" class="absolute top-4 right-4 w-11 h-11 rounded-full bg-white/15 hover:bg-white/25 text-white text-2xl leading-none">&times;</button>' +
        '<button type="button" data-lb-prev aria-label="Previous design" class="absolute left-2 sm:left-6 top-1/2 -translate-y-1/2 w-11 h-11 rounded-full bg-white/15 hover:bg-white/25 text-white text-2xl leading-none">&#8249;</button>' +
        '<button type="button" data-lb-next aria-label="Next design" class="absolute right-2 sm:right-6 top-1/2 -translate-y-1/2 w-11 h-11 rounded-full bg-white/15 hover:bg-white/25 text-white text-2xl leading-none">&#8250;</button>' +
        '<figure class="flex flex-col items-center gap-3 max-w-full max-h-full">' +
        '<img data-lb-img alt="" class="max-w-full max-h-[78vh] w-auto h-auto object-contain rounded-xl shadow-2xl bg-white">' +
        '<figcaption data-lb-caption class="text-white text-sm sm:text-base font-semibold text-center"></figcaption>' +
        '</figure>';
    document.body.appendChild(box);

    const img = box.querySelector('[data-lb-img]');
    const caption = box.querySelector('[data-lb-caption]');
    let items = [];
    let index = 0;

    function show(i) {
        index = (i + items.length) % items.length;
        const source = items[index].querySelector('img');
        img.src = source.currentSrc || source.src;
        img.alt = source.alt;
        caption.textContent = items[index].dataset.title || source.alt;
    }

    function open(item) {
        const root = item.closest('[data-gallery-root]');
        items = [...root.querySelectorAll('[data-gallery-item]')].filter((el) => !el.classList.contains('hidden'));
        show(items.indexOf(item));
        box.classList.remove('hidden');
        box.classList.add('flex');
        document.body.style.overflow = 'hidden';
        box.querySelector('[data-lb-close]').focus();
    }

    function close() {
        box.classList.add('hidden');
        box.classList.remove('flex');
        document.body.style.overflow = '';
    }

    document.querySelectorAll('[data-gallery-open]').forEach((btn) => {
        btn.addEventListener('click', () => open(btn.closest('[data-gallery-item]')));
    });
    box.querySelector('[data-lb-close]').addEventListener('click', close);
    box.querySelector('[data-lb-prev]').addEventListener('click', () => show(index - 1));
    box.querySelector('[data-lb-next]').addEventListener('click', () => show(index + 1));
    box.addEventListener('click', (e) => {
        if (e.target === box) close();
    });
    document.addEventListener('keydown', (e) => {
        if (box.classList.contains('hidden')) return;
        if (e.key === 'Escape') close();
        if (e.key === 'ArrowLeft') show(index - 1);
        if (e.key === 'ArrowRight') show(index + 1);
    });
})();
