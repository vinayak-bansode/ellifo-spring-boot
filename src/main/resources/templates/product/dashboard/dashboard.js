(() => {
  const state = document.querySelector("[data-dashboard-state]");
  const error = document.querySelector("[data-dashboard-error]");
  const metrics = document.querySelector("[data-dashboard-metrics]");
  const charts = document.querySelector("[data-dashboard-charts]");
  const activity = document.querySelector("[data-dashboard-activity]");
  const refresh = document.querySelector("[data-dashboard-refresh]");
  const dateLabel = document.querySelector("#dashboard-date");
  let requestId = 0;

  const money = (value) => new Intl.NumberFormat(undefined, { maximumFractionDigits: 0 }).format(Number(value) || 0);
  const esc = (value) => String(value ?? "").replace(/[&<>"']/g, (char) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[char]);
  const card = (label, value, note, tint = "teal") => `<article class="metric-card"><div class="metric-top"><span class="metric-icon ${tint}">${esc(label.slice(0, 2))}</span><span class="metric-label">${esc(label)}</span></div><strong>${esc(value)}</strong><p>${esc(note)}</p></article>`;
  const panel = (title, eyebrow, rows, empty) => `<article class="panel-card"><div class="panel-heading"><div><span class="eyebrow">${esc(eyebrow)}</span><h3>${esc(title)}</h3></div></div>${rows.length ? `<div class="dashboard-list">${rows.join("")}</div>` : `<div class="empty-state compact-empty"><strong>${esc(empty)}</strong></div>`}</article>`;
  const row = (tag, title, detail, badge = "") => `<div class="dashboard-row"><span class="calendar-type">${esc(tag)}</span><span class="row-main"><b>${esc(title)}</b><small>${esc(detail)}</small></span>${badge ? `<span class="row-tag">${esc(badge)}</span>` : ""}</div>`;

  function render(data) {
    const role = String(data.role || "").toUpperCase();
    dateLabel.textContent = `${role.replaceAll("_", " ")} · ${data.date || ""}`;
    const items = [];
    if (data.student_count != null) items.push(card("Students", data.student_count, "Active students", "teal"));
    if (data.teacher_count != null) items.push(card("Faculty", data.teacher_count, "Active teachers", "violet"));
    if (data.enquiry_stats) items.push(card("Enquiries", data.enquiry_stats.this_month ?? 0, `${data.enquiry_stats.today ?? 0} received today`, "amber"));
    if (data.admission_stats) items.push(card("Admissions", data.admission_stats.this_month ?? 0, "Submitted this month", "teal"));
    if (data.student) items.push(card("Student", data.student.name || "Student", data.student.standard?.class_name || "Class not assigned", "teal"));
    if (data.todays_attendance) items.push(card("Attendance", data.todays_attendance.status || "Not marked", data.todays_attendance.reason || data.date, "violet"));
    metrics.innerHTML = items.join("");

    const fee = data.fee_stats;
    const gender = data.gender_count;
    charts.innerHTML = [
      gender ? panel("Student demographics", "CURRENT ACADEMIC YEAR", [row("Male", gender.male ?? 0, "Enrolled students"), row("Female", gender.female ?? 0, "Enrolled students"), row("Other", gender.other ?? 0, "Enrolled students")], "No current-year enrollment data") : "",
      fee ? panel("Fee collection", "FEES", [row("Billed", `INR ${money(fee.overview?.total_billed)}`, "Total billed"), row("Collected", `INR ${money(fee.overview?.total_collected)}`, "Total collected"), row("Pending", `INR ${money(fee.overview?.total_pending)}`, "Outstanding balance"), row("This month", `INR ${money(fee.collection?.this_month?.total)}`, "Recorded payments")], "No fee data available") : ""
    ].filter(Boolean).join("");

    const timetableRows = (data.todays_timetable || []).map((item) => row(item.start_time || "Today", item.Subject?.name || item.period_name || "Class", [item.Standard?.className, item.User?.firstName, item.User?.lastName].filter(Boolean).join(" · "), item.room_info || item.type || ""));
    const calendarRows = (data.todays_calendar?.all || []).map((item) => row(item.type || "Event", item.title || "Calendar entry", item.location || item.body || "", item.start_date || ""));
    const examRows = [
      ...(data.todays_exams || []).map((item) => row("Today", item.title, item.Subject?.name || item.Standard?.class_name || "Exam", item.exam_type)),
      ...(data.tomorrows_exams || []).map((item) => row("Tomorrow", item.title, item.Subject?.name || item.Standard?.class_name || "Exam", item.exam_type))
    ];
    const hw = data.homework_due;
    const homeworkRows = hw ? [row("Today", `${hw.today?.pending ?? 0} pending`, `${hw.today?.submitted ?? 0} submitted`, `${hw.today?.total ?? 0} total`), row("Tomorrow", `${hw.tomorrow?.pending ?? 0} pending`, `${hw.tomorrow?.submitted ?? 0} submitted`, `${hw.tomorrow?.total ?? 0} total`)] : [];
    activity.innerHTML = [
      panel("Today's timetable", "SCHEDULE", timetableRows, "No timetable entries for today"),
      panel("Events and notices", "SCHOOL CALENDAR", calendarRows, "No events or notices for today"),
      panel("Exams", "ASSESSMENTS", examRows, "No active or upcoming exams"),
      hw ? panel("Homework due", "LEARNING", homeworkRows, "No homework due") : ""
    ].filter(Boolean).join("");

    const assignments = document.querySelector("[data-dashboard-assignments]");
    const assignmentRows = (data.assigned_subjects || []).map((item) => row(item.Standard?.class_name || "Class", item.Subject?.name || (item.class_teacher ? "Class teacher" : "Subject assignment"), item.User ? `${item.User.first_name || ""} ${item.User.last_name || ""}`.trim() : "", "Assigned"));
    assignments.hidden = assignmentRows.length === 0;
    assignments.innerHTML = assignmentRows.length ? `<div class="panel-heading"><div><span class="eyebrow">MY TEACHING LOAD</span><h3>Classes and subjects</h3></div></div><div class="dashboard-list">${assignmentRows.join("")}</div>` : "";

    const children = document.querySelector("[data-dashboard-children]");
    children.hidden = !(data.children || []).length;
    children.innerHTML = (data.children || []).map((child) => `<article class="child-card"><div class="child-card-heading"><span class="child-avatar">${esc((child.student?.name || "S").slice(0, 1).toUpperCase())}</span><span class="row-main"><b>${esc(child.student?.name || "Student")}</b><small>${esc(child.student?.standard?.class_name || "Class not assigned")}</small></span><span class="row-tag">${esc(child.todays_attendance?.status || "Not marked")}</span></div><p class="child-fees">Fee pending: INR ${money(child.fee_stats?.overview?.total_pending)}</p></article>`).join("");

    const fees = document.querySelector("[data-dashboard-fees]");
    fees.hidden = !fee || role === "ADMIN" || role === "CO_ORDINATOR" || role === "COORDINATOR";
    fees.innerHTML = !fees.hidden ? `<div class="panel-heading"><div><span class="eyebrow">FEES</span><h3>Fee balance</h3></div></div><div class="finance-grid"><article><small>Total pending</small><b>INR ${money(fee.overview?.total_pending)}</b></article><article><small>Total overdue</small><b>INR ${money(fee.overview?.total_overdue)}</b></article></div>` : "";
  }

  async function load() {
    const current = ++requestId;
    refresh.disabled = true;
    error.hidden = true;
    state.hidden = false;
    state.textContent = "Loading dashboard data…";
    try {
      const response = await fetch("/dashboard", { headers: { Accept: "application/json" }, credentials: "same-origin" });
      const body = await response.json();
      if (current !== requestId) return;
      if (!response.ok || body.success === false || !body.data) throw new Error(body.message || "Dashboard data could not be loaded.");
      render(body.data);
      state.hidden = true;
    } catch (cause) {
      if (current !== requestId) return;
      error.textContent = cause.message || "Dashboard data could not be loaded. Try again.";
      error.hidden = false;
      state.hidden = true;
    } finally {
      if (current === requestId) refresh.disabled = false;
    }
  }

  refresh.addEventListener("click", load);
  load();
})();
