(() => {
  const root = document.querySelector('[data-student-profile]');
  if (!root) return;
  const id = root.dataset.studentId;
  const get = (record, key) => record?.[key] ?? record?.[key.replace(/_([a-z])/g, (_, c) => c.toUpperCase())];
  const text = (value, fallback = 'Not recorded') => value == null || value === '' ? fallback : String(value);
  const request = async (path) => {
    const response = await fetch(path, { headers: { Accept: 'application/json' } });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
    return payload.data ?? payload;
  };
  const addStat = (host, icon, label, value) => {
    const card = document.createElement('article');
    card.innerHTML = `<span class="profile-stat-icon"><i class="${icon}" aria-hidden="true"></i></span><div><small></small><b></b></div>`;
    card.querySelector('small').textContent = label;
    card.querySelector('b').textContent = text(value, 'Not provided');
    host.append(card);
  };
  const addSection = (host, title, subtitle, entries) => {
    const section = document.createElement('section');
    section.className = 'profile-info-card';
    const header = document.createElement('header');
    const heading = document.createElement('div');
    const h2 = document.createElement('h2'); h2.textContent = title;
    const p = document.createElement('p'); p.textContent = subtitle;
    heading.append(h2, p); header.append(heading); section.append(header);
    const list = document.createElement('dl'); list.className = 'profile-detail-grid';
    for (const [label, value] of entries) {
      const item = document.createElement('div');
      const dt = document.createElement('dt'); dt.textContent = label;
      const dd = document.createElement('dd'); dd.textContent = text(value);
      item.append(dt, dd); list.append(item);
    }
    section.append(list); host.append(section);
  };
  async function load() {
    try {
      const [student, user] = await Promise.all([
        request(`/students/${encodeURIComponent(id)}`),
        request('/users/me').catch(() => ({})),
      ]);
      const name = [get(student, 'first_name'), get(student, 'middle_name'), get(student, 'last_name')].filter(Boolean).join(' ');
      root.querySelector('[data-profile-name]').textContent = name || 'Student profile';
      root.querySelector('[data-profile-class]').textContent = [get(student, 'class_name'), get(student, 'section')].filter(Boolean).join(' · ') || 'Class not assigned';
      root.querySelector('[data-profile-roll]').textContent = get(student, 'roll_number') ? `Roll ${get(student, 'roll_number')}` : '';
      root.querySelector('[data-profile-gender]').textContent = text(get(student, 'gender'));
      root.querySelector('[data-profile-status]').textContent = text(get(student, 'status') || (get(student, 'active') === false ? 'LEFT' : 'ACTIVE'));
      root.querySelector('[data-profile-id]').textContent = `#${id}`;
      const photo = get(student, 'profile_image') || get(student, 'photo_url');
      if (photo) {
        const image = document.createElement('img'); image.src = photo; image.alt = `${name} photo`;
        root.querySelector('[data-profile-avatar]').replaceChildren(image);
      } else root.querySelector('[data-profile-avatar]').textContent = (name || 'S').slice(0, 1).toUpperCase();
      const editUrl = `/students/${encodeURIComponent(id)}/edit`;
      root.querySelectorAll('[data-profile-edit]').forEach((link) => { link.href = editUrl; });
      const permissions = Array.isArray(user.permissions) ? user.permissions : [];
      const canEdit = /ADMIN|SUPER_ADMIN/i.test(String(user.role || user.role_name || '')) || permissions.some((item) => String(item.permission ?? item.code ?? item).toUpperCase() === 'EDIT_STUDENT');
      if (!canEdit) root.querySelectorAll('[data-profile-edit]').forEach((link) => link.remove());
      const stats = root.querySelector('[data-profile-stats]');
      addStat(stats, 'iconsax icon-call-copy', 'Phone', get(student, 'phone'));
      addStat(stats, 'iconsax icon-sms-copy', 'Email', get(student, 'email'));
      addStat(stats, 'iconsax icon-building-copy', 'Admission number', get(student, 'admission_number') || get(student, 'registration_number'));
      const sections = root.querySelector('[data-profile-sections]');
      addSection(sections, 'Personal information', 'Contact and identifying details', [
        ['Date of birth', get(student, 'date_of_birth')], ['Gender', get(student, 'gender')], ['Blood group', get(student, 'blood_group')],
        ['Aadhaar number', get(student, 'aadhar_number')], ['Email', get(student, 'email')], ['Primary phone', get(student, 'phone')], ['Alternate phone', get(student, 'alternate_phone')],
      ]);
      addSection(sections, 'Class and admission', 'Academic placement and school identifiers', [
        ['Class', get(student, 'class_name')], ['Section', get(student, 'section')], ['Stream', get(student, 'stream')], ['Roll number', get(student, 'roll_number')],
        ['Registration number', get(student, 'registration_number')], ['Admission date', get(student, 'admission_date')], ['Admission number', get(student, 'admission_number')], ['Enrollment ID', get(student, 'enrollment_id')],
      ]);
      addSection(sections, 'Parent and guardian', 'Family contact details', [
        ['Guardian name', get(student, 'parent_name')], ['Guardian phone', get(student, 'parent_phone')], ['Guardian email', get(student, 'parent_email')],
        ['Father', get(student, 'father_name')], ['Father phone', get(student, 'father_phone')], ['Mother', get(student, 'mother_name')], ['Mother phone', get(student, 'mother_phone')],
      ]);
      addSection(sections, 'Address', 'Residential information', [
        ['Street', get(student, 'address')], ['City', get(student, 'city')], ['State', get(student, 'state')], ['Postal code', get(student, 'postal_code')], ['Country', get(student, 'country')],
      ]);
      const extra = get(student, 'extra_data') || {};
      const extraEntries = Object.entries(extra).map(([key, value]) => [key.replaceAll('_', ' '), value]);
      if (get(student, 'remarks')) extraEntries.unshift(['Notes', get(student, 'remarks')]);
      if (extraEntries.length) addSection(sections, 'Additional record details', 'Other information saved on this student profile', extraEntries);
    } catch (error) {
      const alert = root.querySelector('[data-profile-error]');
      alert.textContent = error.message || 'Could not load this student profile.';
      alert.hidden = false;
      root.querySelector('[data-profile-name]').textContent = 'Student profile unavailable';
    }
  }
  load();
})();
