'use strict';

// Pushes a `cta_click` event to GTM for every primary call to action, so the
// website → demo / free-trial funnel can be measured.
//   data-cta="book-demo | start-free-trial | talk-to-sales | ..."
//   data-cta-location="home-hero | home-pricing-starter | ..." (where on the page)
// The header "Book Demo" / "Start Free Trial" buttons are tracked via their data-path.
(function () {
    const SELECTOR = '[data-cta], a[data-path="book-demo"], a[data-path="start-free-trial"]';

    document.addEventListener('click', (e) => {
        const el = e.target.closest(SELECTOR);
        if (!el) return;
        window.dataLayer = window.dataLayer || [];
        window.dataLayer.push({
            event: 'cta_click',
            cta: el.dataset.cta || el.dataset.path,
            cta_location: el.dataset.ctaLocation || 'header',
            cta_url: el.getAttribute('href') || '',
            page_path: window.location.pathname,
        });
    });
})();
