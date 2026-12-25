'use strict';

// "Book My Free Demo" forms (.demo-request-form) on the homepage and landing pages.
// Submits to the same endpoint as the contact page and footer enquiry strip.
(function () {
    const ENQUIRY_API_URL = 'https://ellifo.com/api/public/contact';

    function init(form) {
        const statusEl = form.querySelector('.demo-request-status');
        const submitBtn = form.querySelector('button[type="submit"]');
        const label = submitBtn.textContent;

        function showStatus(message, isError) {
            statusEl.textContent = message;
            statusEl.classList.remove('hidden', 'text-red-600', 'text-primary-dark');
            statusEl.classList.add(isError ? 'text-red-600' : 'text-primary-dark');
        }

        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const data = new FormData(form);
            const value = (k) => (data.get(k) || '').toString().trim();

            const payload = {
                name: value('name'),
                email: value('email'),
                phone: value('phone'),
                school_name: value('school_name'),
                subject: 'Website Enquiry (' + (form.dataset.audience || 'school') + ')',
                message: [
                    value('message'),
                    value('student_count') ? 'Number of students: ' + value('student_count') : '',
                    'Page: ' + window.location.pathname,
                ].filter(Boolean).join('\n'),
            };

            submitBtn.disabled = true;
            submitBtn.textContent = 'Sending...';
            try {
                const res = await fetch(ENQUIRY_API_URL, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload),
                });
                const result = await res.json().catch(() => ({}));
                if (res.ok && result.success) {
                    window.dataLayer = window.dataLayer || [];
                    window.dataLayer.push({
                        event: 'enquiry_submit',
                        form_id: 'demo-request-form',
                        form_type: 'demo_request',
                        form_location: form.dataset.formLocation || '',
                        email: value('email'),
                        student_count: value('student_count'),
                    });
                    showStatus("Thanks! Your enquiry has been sent.", false);
                    form.reset();
                } else {
                    showStatus(result.message || 'Something went wrong. Please try again.', true);
                }
            } catch (err) {
                showStatus('Could not reach our server. Please call +91 7709196316.', true);
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = label;
            }
        });
    }

    document.querySelectorAll('.demo-request-form').forEach(init);
})();
