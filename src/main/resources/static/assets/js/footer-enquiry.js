'use strict';

// Shared enquiry form handlers included on every page:
//   1. The "Quick Enquiry" footer strip form.
//   2. Inline callback / walkthrough forms.
// Both submit to the same backend endpoint used by the full contact form on contact.html.
// NOTE: update ENQUIRY_API_URL if the backend is hosted on a different domain than the website.
(function () {
    const ENQUIRY_API_URL = 'https://ellifo.com/api/public/contact';

    async function submitEnquiry(payload) {
        const res = await fetch(ENQUIRY_API_URL, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload),
        });
        const data = await res.json();
        return { ok: res.ok && data.success, message: data.message };
    }

    // ── Footer "Quick Enquiry" strip ──────────────────────
    function initFooterForm() {
        const form = document.getElementById('footer-enquiry-form');
        if (!form) return;

        const statusEl = document.getElementById('footer-enquiry-status');
        const submitBtn = document.getElementById('footer-enquiry-submit-btn');
        const nameInput = document.getElementById('footer-enquiry-name');
        const phoneInput = document.getElementById('footer-enquiry-phone');
        const schoolInput = document.getElementById('footer-enquiry-school');
        const emailInput = document.getElementById('footer-enquiry-email');

        function showStatus(message, isError) {
            if (!statusEl) return;
            statusEl.textContent = message;
            statusEl.classList.remove('hidden', 'text-red-400', 'text-success');
            statusEl.classList.add(isError ? 'text-red-400' : 'text-success');
        }

        form.addEventListener('submit', async (e) => {
            e.preventDefault();

            const payload = {
                name: (nameInput && nameInput.value) ? nameInput.value.trim() : 'Institutional Callback Lead',
                phone: (phoneInput && phoneInput.value) ? phoneInput.value.trim() : '',
                school_name: (schoolInput && schoolInput.value) ? schoolInput.value.trim() : '',
                email: (emailInput && emailInput.value) ? emailInput.value.trim() : '',
                subject: 'Quick Enquiry & Registration (Footer)',
                message: 'Requested registration and callback details via the footer quick enquiry form on ' + window.location.pathname,
            };

            if (!payload.name || !payload.phone) {
                showStatus('Please enter your name and phone number.', true);
                return;
            }

            submitBtn.disabled = true;
            submitBtn.textContent = 'Sending...';

            try {
                const result = await submitEnquiry(payload);
                if (result.ok) {
                    window.dataLayer = window.dataLayer || [];
                    window.dataLayer.push({
                        event: 'enquiry_submit',
                        form_id: 'footer-enquiry-form',
                        form_type: 'footer_callback'
                    });
                    showStatus("Thanks! We'll call you back shortly.", false);
                    form.reset();
                } else {
                    showStatus(result.message || 'Something went wrong. Please try again.', true);
                }
            } catch (err) {
                showStatus('Could not reach our server. Please try again.', true);
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Request a Callback';
            }
        });
    }

    // ── Inline callback / walkthrough forms ────────────────
    // Route marked landing-page forms through the same API as the footer.
    function initInlineEnquiryForms() {
        document.querySelectorAll('form[data-enquiry-form]').forEach((form) => {
            const submitBtn = form.querySelector('button[type="submit"]');
            let statusEl = form.querySelector('[data-enquiry-status]');
            if (!statusEl) {
                statusEl = document.createElement('p');
                statusEl.dataset.enquiryStatus = 'true';
                statusEl.className = 'hidden basis-full text-sm font-semibold';
                statusEl.setAttribute('role', 'status');
                statusEl.setAttribute('aria-live', 'polite');
                form.appendChild(statusEl);
            }

            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                const controls = Array.from(form.querySelectorAll('input, select, textarea'))
                    .filter((el) => !['submit', 'button', 'reset', 'hidden'].includes(el.type) &&
                        (!['radio', 'checkbox'].includes(el.type) || el.checked));
                const values = controls.map((el) => {
                    const label = el.labels && el.labels[0] ? el.labels[0].textContent.trim().replace(/\s+/g, ' ') : '';
                    return {
                        label: (label || el.placeholder || el.name || el.type || 'Details').replace(/\s*\*\s*$/, ''),
                        value: (el.value || '').trim(),
                        type: el.type,
                    };
                }).filter((item) => item.value);
                const get = (predicate) => values.find(predicate)?.value || '';
                const phone = get((item) => item.type === 'tel' || /phone|mobile|contact/i.test(item.label));
                const email = get((item) => item.type === 'email' || /email/i.test(item.label));
                const school = get((item) => /school|institution|college|academy/i.test(item.label));
                const name = get((item) => item.type === 'text' && !/school|institution|college|academy/i.test(item.label)) || 'Website enquiry';

                statusEl.textContent = '';
                statusEl.classList.remove('hidden', 'text-red-600', 'text-red-400', 'text-success', 'text-primary-dark');
                if (!phone) {
                    statusEl.textContent = 'Please enter your phone number.';
                    statusEl.classList.add('text-red-600');
                    return;
                }

                const payload = {
                    name,
                    phone,
                    school_name: school,
                    email,
                    subject: 'Website callback / demo request',
                    message: 'Page: ' + window.location.pathname + '\n' + values.map((item) => item.label + ': ' + item.value).join('\n'),
                };
                if (submitBtn) {
                    submitBtn.disabled = true;
                    submitBtn.dataset.originalText = submitBtn.textContent;
                    submitBtn.textContent = 'Sending...';
                }
                try {
                    const result = await submitEnquiry(payload);
                    if (!result.ok) throw new Error(result.message || 'The enquiry could not be saved.');
                    statusEl.textContent = "Thanks! Your request was sent. We'll call you shortly.";
                    statusEl.classList.add('text-success');
                    window.dataLayer = window.dataLayer || [];
                    window.dataLayer.push({ event: 'enquiry_submit', form_id: form.id || 'inline-enquiry-form', form_type: 'inline_callback' });
                    form.reset();
                } catch (err) {
                    statusEl.textContent = err.message || 'Could not send your request. Please try again or call +91 7709196316.';
                    statusEl.classList.add('text-red-600');
                } finally {
                    if (submitBtn) {
                        submitBtn.disabled = false;
                        submitBtn.textContent = submitBtn.dataset.originalText || 'Request a Callback';
                    }
                }
            });
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        initFooterForm();
        initInlineEnquiryForms();
    });
})();
