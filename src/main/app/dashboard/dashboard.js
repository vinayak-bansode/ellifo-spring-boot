(() => {
  const state = document.querySelector("[data-dashboard-state]");
  const error = document.querySelector("[data-dashboard-error]");
  const metrics = document.querySelector("[data-dashboard-metrics]");
  const charts = document.querySelector("[data-dashboard-charts]");
  const assignments = document.querySelector("[data-dashboard-assignments]");
  const schedulePanel = document.querySelector(".dashboard-schedule-panel");
  const calendar = document.querySelector("[data-dashboard-calendar]");
  const calendarTitle = document.querySelector("[data-dashboard-calendar-title]");
  const calendarRange = document.querySelector("[data-dashboard-calendar-range]");
  const calendarStatus = document.querySelector("[data-dashboard-calendar-status]");
  const dayDialog = document.querySelector("[data-dashboard-day-dialog]");
  const dayDialogTitle = document.querySelector("[data-dashboard-day-dialog-title]");
  const dayDialogContent = document.querySelector("[data-dashboard-day-dialog-content]");
  const refresh = document.querySelector("[data-dashboard-refresh]");
  const dateLabel = document.querySelector("#dashboard-date");
  let requestId = 0;
  let calendarRequestId = 0;
  let dashboardData = null;
  let activeCalendarCategory = "timetable";
  let calendarStart = new Date();
  calendarStart.setHours(0, 0, 0, 0);
  let calendarLoading = false;
  let calendarData = { events: [], timetable: [], assignments: [], exams: [] };

  const money = (value) => new Intl.NumberFormat(undefined, { maximumFractionDigits: 0 }).format(Number(value) || 0);
  const crownIcon = '<svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="m3 8 4.5 3L12 5l4.5 6L21 8l-1.5 10h-15L3 8Z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/><path d="M5 21h14" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>';
  const number = (value) => {
    const parsed = Number(value);
    return Number.isFinite(parsed) ? Math.max(0, parsed) : 0;
  };
  const esc = (value) => String(value ?? "").replace(/[&<>"']/g, (char) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[char]);
  const formatDate = (value) => {
    if (!value) return "";
    const parsed = new Date(`${value}T00:00:00`);
    return Number.isNaN(parsed.getTime()) ? String(value) : parsed.toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" });
  };
  const formatTime = (value) => {
    const time = String(value || "");
    const match = /^(\d{1,2}):(\d{2})(?::\d{2})?$/.exec(time);
    if (!match) return time;
    const hour = Number(match[1]);
    return `${String(hour % 12 || 12).padStart(2, "0")}:${match[2]} ${hour >= 12 ? "PM" : "AM"}`;
  };
  const dateKey = (date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
  const parseDate = (value) => {
    const key = String(value || "").slice(0, 10);
    const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(key);
    return match ? new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3])) : null;
  };
  const addDays = (date, amount) => {
    const next = new Date(date);
    next.setDate(next.getDate() + amount);
    return next;
  };
  const metricCard = (caption, value, note, tint = "teal", icon = "category-2") => {
    const displayValue = typeof value === "number" ? new Intl.NumberFormat().format(value) : String(value ?? "—");
    return `<article class="metric-card ${tint}">
      <span class="metric-caption">${esc(caption)}</span>
      <div class="metric-body">
        <div class="metric-info">
          <strong class="metric-number">${esc(displayValue)}</strong>
          <span class="metric-note">${esc(note)}</span>
        </div>
        <span class="metric-icon ${tint}" aria-hidden="true">
          <i class="iconsax icon-${icon}-copy"></i>
        </span>
      </div>
    </article>`;
  };
  const panelHeading = (eyebrow, title, trailing = "") => `<header class="panel-heading"><div><span class="eyebrow">${esc(eyebrow)}</span><h3>${esc(title)}</h3></div>${trailing}</header>`;
  const standardName = (item) => {
    const standard = item?.Standard || item?.standard || {};
    return [standard.class_name || standard.className || item?.class_name || item?.className, standard.section || item?.section, standard.stream || item?.stream].filter(Boolean).join(" - ");
  };

  function updateHeroGreeting(data) {
    const greetingEl = document.getElementById("dashboard-hero-greeting");
    if (!greetingEl) return;
    const hour = new Date().getHours();
    const timeGreeting = hour < 12 ? "Good Morning" : hour < 17 ? "Good Afternoon" : "Good Evening";
    const userName = data.student?.name || (data.displayName ? data.displayName.split(" ")[0] : "Administrator");
    greetingEl.textContent = `${timeGreeting}, ${userName}`;
  }

  function renderMetrics(data) {
    const items = [];
    if (data.teacher_count != null) items.push(metricCard("FACULTY", data.teacher_count, "Teachers", "teal", "teacher"));
    if (data.student_count != null) items.push(metricCard("STUDENTS", data.student_count, "Active Students", "violet", "people"));
    if (data.enquiry_stats) items.push(metricCard("INQUIRIES", data.enquiry_stats.this_month ?? 0, "Enquiries", "amber", "message-2"));
    if (data.admission_stats) items.push(metricCard("ADMISSIONS", data.admission_stats.this_month ?? 0, "New Inflow", "green", "user-add"));
    if (data.student) items.push(metricCard("STUDENT", data.student.name || "Student", standardName(data.student) || "Class not assigned", "teal", "people"));
    if (data.todays_attendance) items.push(metricCard("ATTENDANCE", data.todays_attendance.status || "Not marked", data.todays_attendance.reason || formatDate(data.date), "violet", "calendar-1"));
    metrics.innerHTML = items.join("");
  }

  let demoChartInstance = null;
  let feeChartInstance = null;

  function demographicsCardHtml(gender) {
    const counts = [
      ["male", "Boys (Male)", number(gender.male)],
      ["female", "Girls (Female)", number(gender.female)],
      ["other", "Other", number(gender.other)]
    ];
    const total = counts.reduce((sum, item) => sum + item[2], 0);
    const percentages = counts.map((item) => total ? item[2] * 100 / total : 0);
    const legend = counts.map(([key, label, count], index) => {
      const percent = percentages[index];
      return `<div class="gender-item"><div class="gender-item-label"><span><i class="legend-dot ${key}"></i>${esc(label)}</span><b>${money(count)} <small>(${percent.toFixed(1)}%)</small></b></div><div class="legend-progress"><i class="${key}" style="width:${percent.toFixed(2)}%"></i></div></div>`;
    }).join("");
    return `<article class="panel-card chart-card demographics-card">${panelHeading("CURRENT ACADEMIC YEAR", "Student demographics", `<span class="chart-count">${money(total)} enrolled</span>`)}<div class="demographics-content"><div class="demographics-chart-box" style="position:relative; width:130px; height:130px;"><canvas id="demographicsCanvas" width="130" height="130"></canvas><div class="demographics-center-text" style="position:absolute; top:50%; left:50%; transform:translate(-50%, -50%); text-align:center; pointer-events:none;"><b style="display:block; font-size:16px; font-weight:800; line-height:1; color:var(--color-slate-800);">${money(total)}</b><span style="font-size:9px; color:var(--color-slate-400);">Enrolled</span></div></div><div class="gender-legend">${legend}</div></div></article>`;
  }

  function feeCardHtml(fee, date) {
    const overview = fee.overview || {};
    const monthValue = fee.collection?.this_month?.total;
    const monthDate = new Date(`${date || new Date().toISOString().slice(0, 10)}T00:00:00`);
    const monthLabel = Number.isNaN(monthDate.getTime()) ? "Fee overview" : monthDate.toLocaleDateString(undefined, { month: "long", year: "numeric" });
    const badges = `<div class="fee-summary"><span class="collected"><i></i>Collected this month: ₹ ${money(monthValue)}</span><span class="pending"><i></i>Pending: ₹ ${money(overview.total_pending)}</span></div>`;
    return `<article class="panel-card chart-card fee-chart-card">${panelHeading("FEES", "Fee collection", `<span class="chart-month">${esc(monthLabel)}</span>`)}${badges}<div class="fee-canvas-wrap" style="position:relative; height:160px; width:100%;"><canvas id="feeCanvas"></canvas></div></article>`;
  }

  function initChartCanvas(data) {
    if (data.gender_count) {
      const canvas = document.getElementById("demographicsCanvas");
      if (canvas) {
        if (demoChartInstance) demoChartInstance.destroy();
        const m = number(data.gender_count.male);
        const f = number(data.gender_count.female);
        const o = number(data.gender_count.other);
        demoChartInstance = new window.Chart(canvas, {
          type: "doughnut",
          data: {
            labels: ["Boys", "Girls", "Other"],
            datasets: [{
              data: [m, f, o],
              backgroundColor: ["#2563eb", "#ec4899", "#fbbf24"],
              borderWidth: 2,
              borderColor: "#ffffff"
            }]
          },
          options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
              legend: { display: false },
              tooltip: {
                callbacks: {
                  label: (ctx) => ` ${ctx.label}: ${ctx.formattedValue} students`
                }
              }
            },
            cutout: "70%"
          }
        });
      }
    }

    if (data.fee_stats) {
      const canvas = document.getElementById("feeCanvas");
      if (canvas) {
        if (feeChartInstance) feeChartInstance.destroy();
        const overview = data.fee_stats.overview || {};
        const collection = data.fee_stats.collection || {};
        const trend = Array.isArray(collection.monthly_trend) ? collection.monthly_trend : [];

        if (trend.length > 0) {
          feeChartInstance = new window.Chart(canvas, {
            type: "bar",
            data: {
              labels: trend.map(item => item.month),
              datasets: [{
                label: "Fee Collected (₹)",
                data: trend.map(item => number(item.total)),
                backgroundColor: "rgba(13, 148, 136, 0.75)",
                borderColor: "#0d9488",
                borderWidth: 1.5,
                borderRadius: 6
              }]
            },
            options: {
              responsive: true,
              maintainAspectRatio: false,
              plugins: {
                legend: { display: false },
                tooltip: {
                  callbacks: {
                    label: (ctx) => ` Collected: ₹ ${money(ctx.raw)}`
                  }
                }
              },
              scales: {
                y: {
                  beginAtZero: true,
                  ticks: {
                    callback: (val) => `₹${money(val)}`
                  },
                  grid: { color: "#f1f5f9" }
                },
                x: {
                  grid: { display: false }
                }
              }
            }
          });
        } else {
          feeChartInstance = new window.Chart(canvas, {
            type: "bar",
            data: {
              labels: ["Billed", "Collected", "Pending", "Overdue"],
              datasets: [{
                label: "Amount (₹)",
                data: [
                  number(overview.total_billed),
                  number(overview.total_collected),
                  number(overview.total_pending),
                  number(overview.total_overdue)
                ],
                backgroundColor: ["#3b82f6", "#10b981", "#f59e0b", "#ef4444"],
                borderRadius: 6
              }]
            },
            options: {
              responsive: true,
              maintainAspectRatio: false,
              plugins: {
                legend: { display: false },
                tooltip: {
                  callbacks: {
                    label: (ctx) => ` ₹ ${money(ctx.raw)}`
                  }
                }
              },
              scales: {
                y: {
                  beginAtZero: true,
                  ticks: { callback: (val) => `₹${money(val)}` },
                  grid: { color: "#f1f5f9" }
                },
                x: { grid: { display: false } }
              }
            }
          });
        }
      }
    }
  }

  function renderCharts(data) {
    const cards = [];
    if (data.gender_count) cards.push(demographicsCardHtml(data.gender_count));
    if (data.fee_stats) cards.push(feeCardHtml(data.fee_stats, data.date));
    charts.innerHTML = cards.join("");
    charts.hidden = cards.length === 0;

    if (cards.length > 0 && typeof window.Chart !== "undefined") {
      setTimeout(() => initChartCanvas(data), 50);
    }
  }

  function renderAssignments(data) {
    const role = String(data.role || "").toUpperCase();
    const rows = Array.isArray(data.assigned_subjects) ? data.assigned_subjects : [];
    const subjectRows = role === "STUDENT" && Array.isArray(data.subjects) ? data.subjects : [];
    const displayedRows = rows.length ? rows : subjectRows;
    assignments.hidden = displayedRows.length === 0;
    if (assignments.hidden) {
      assignments.replaceChildren();
      syncAssignmentPanelHeight();
      return;
    }
    const list = displayedRows.map((item, index) => {
      const subject = item.Subject || item.subject || item;
      const classTeacher = Boolean(item.class_teacher);
      const subjectName = subject.name || item.name || "Subject";
      const className = standardName(item) || standardName(data.student) || (role === "STUDENT" ? "My subjects" : "Class 1");
      const initials = String(subject.code || subjectName).slice(0, 3).toUpperCase();
      const tone = ["mint", "amber", "violet", "blue", "teal", "pink"][index % 6];

      const badgeContent = classTeacher
        ? `<span class="assignment-subject-badge crown-gold">${crownIcon}</span>`
        : `<span class="assignment-subject-badge ${tone}">${esc(initials)}</span>`;

      const subtitleText = classTeacher
        ? '<span class="class-teacher-text">Class Teacher</span>'
        : esc(subjectName);

      return `<article class="assignment-card">
        ${badgeContent}
        <div class="assignment-copy">
          <b title="${esc(className)}">${esc(className)}</b>
          <small>${subtitleText}</small>
        </div>
        <i class="iconsax icon-arrow-right-3-copy assignment-arrow" aria-hidden="true"></i>
      </article>`;
    }).join("");
    assignments.innerHTML = `${panelHeading("THIS TERM", "My Classes And Subjects", `<span class="assignment-count">${displayedRows.length}</span>`)}<div class="assignment-list">${list}</div>`;
    syncAssignmentPanelHeight();
  }

  function syncAssignmentPanelHeight() {
    if (assignments.hidden || window.matchMedia("(max-width: 1100px)").matches) {
      assignments.style.height = "";
      return;
    }
    assignments.style.height = `${schedulePanel.getBoundingClientRect().height}px`;
  }

  async function apiData(path) {
    const response = await fetch(path, {
      credentials: "same-origin",
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(10000)
    });
    const payload = await response.json().catch(() => null);
    if (!response.ok || !payload || payload.success === false) {
      throw new Error(payload?.message || `Could not load ${path}.`);
    }
    return Object.prototype.hasOwnProperty.call(payload, "data") ? payload.data : payload;
  }

  function apiRows(value) {
    if (Array.isArray(value)) return value;
    if (Array.isArray(value?.content)) return value.content;
    if (Array.isArray(value?.rows)) return value.rows;
    if (Array.isArray(value?.data)) return value.data;
    return [];
  }

  function plannerRows(value) {
    if (Array.isArray(value)) return value;
    return Object.values(value || {}).flatMap((items) => Array.isArray(items) ? items : []);
  }

  async function loadTimetable(from, to, data) {
    const params = new URLSearchParams({ from: dateKey(from), to: dateKey(to), include_cancelled: "false" });
    const role = String(data.role || "").toUpperCase();
    if (role === "TEACHER" || role === "ADMIN" || role === "STAFF" || role === "SUPERADMIN") {
      try {
        const selfEntries = apiRows(await apiData(`/timetables/teacher-self?${params}`));
        if (selfEntries && selfEntries.length > 0) return selfEntries;
      } catch (_) {}
      return [];
    }

    let standardIds = [];
    if (role === "STUDENT") {
      standardIds = [data.student?.standard?.id].filter(Boolean);
    } else if (role === "PARENT") {
      standardIds = (data.children || []).map((child) => child.student?.standard?.id).filter(Boolean);
    }
    standardIds = [...new Set(standardIds.map(Number))];
    if (!standardIds.length) return [];
    return apiRows(await apiData(`/timetables/standard/${standardIds.join(",")}?${params}`));
  }

  async function loadPlannerItems(from, to) {
    const months = [];
    const cursor = new Date(from.getFullYear(), from.getMonth(), 1);
    while (cursor <= to) {
      months.push({ year: cursor.getFullYear(), month: cursor.getMonth() + 1 });
      cursor.setMonth(cursor.getMonth() + 1);
    }
    const calendars = await Promise.all(months.map(({ year, month }) => apiData(`/academic-planner/calendar/view?year=${year}&month=${month}`)));
    const unique = new Map();
    calendars.flatMap(plannerRows).forEach((item) => unique.set(`${item.id}|${item.start_date}`, item));
    return [...unique.values()];
  }

  function expandWeeklyEntries(entries, from, dayCount) {
    const replaced = new Set(entries
      .filter((entry) => entry.override_of_id != null && entry.override_date)
      .map((entry) => `${entry.override_of_id}|${String(entry.override_date).slice(0, 10)}`));
    const result = new Map();
    const weekDays = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];
    for (let offset = 0; offset < dayCount; offset++) {
      const date = addDays(from, offset);
      const key = dateKey(date);
      const dayRows = [];
      for (const entry of entries) {
        if (entry.is_active === false || entry.is_cancelled) continue;
        if (entry.specific_date) {
          if (String(entry.specific_date).slice(0, 10) === key) dayRows.push(entry);
          continue;
        }
        if (String(entry.day_of_week || "").toUpperCase() !== weekDays[date.getDay()]) continue;
        if (replaced.has(`${entry.id}|${key}`)) continue;
        dayRows.push(entry);
      }
      result.set(key, dayRows);
    }
    return result;
  }

  function rangeOccurrences(items, date) {
    const key = dateKey(date);
    return items.filter((item) => {
      const start = String(item.start_date || item.due_date || "").slice(0, 10);
      const end = String(item.end_date || item.start_date || item.due_date || "").slice(0, 10);
      return start && end && start <= key && end >= key;
    });
  }

  function timetableEntry(entry) {
    const teacher = [entry.User?.first_name || entry.User?.firstName, entry.User?.last_name || entry.User?.lastName].filter(Boolean).join(" ");
    return {
      category: "timetable",
      time: formatTime(entry.start_time),
      title: entry.Subject?.name || entry.subject?.name || entry.period_name || entry.type || "Class",
      detail: [standardName(entry), teacher].filter(Boolean).join(" · "),
      classTeacher: classTeacherFor(entry.standard_id || entry.Standard?.id || entry.standard?.id)
    };
  }

  function classTeacherFor(standardId) {
    if (standardId == null) return null;
    const assignment = (dashboardData?.assigned_subjects || []).find((row) =>
      Boolean(row.class_teacher) && Number(row.standard_id) === Number(standardId));
    const teacher = assignment?.User || assignment?.user;
    if (!teacher) return null;
    return {
      name: [teacher.first_name || teacher.firstName, teacher.last_name || teacher.lastName].filter(Boolean).join(" "),
      phone: String(teacher.phone || teacher.phone_number || "").trim(),
      email: String(teacher.email || "").trim()
    };
  }

  function calendarEntry(item, category) {
    if (category === "events") {
      const kind = String(item.type || "Event").toLowerCase();
      return {
        category: "events",
        time: "All day",
        title: item.title || "School event",
        detail: item.location || item.body || "",
        classTeacher: classTeacherFor(item.standard_id || item.Standard?.id),
        kind: kind === "holiday" ? "Holiday" : kind === "announcement" ? "Notice" : "Event"
      };
    }
    if (category === "assignments") {
      return {
        category: "assignments",
        time: "Due",
        title: item.title || "Assignment",
        detail: [item.subject_name, item.standard_name].filter(Boolean).join(" · "),
        classTeacher: classTeacherFor(item.standard_id || item.Standard?.id)
      };
    }
    return {
      category: "exams",
      time: "Exam",
      title: item.title || "Assessment",
      detail: [item.exam_type, item.subject_name, item.standard_name].filter(Boolean).join(" · "),
      classTeacher: classTeacherFor(item.standard_id || item.Standard?.id)
    };
  }

  function calendarItemsFor(date, timetableByDate) {
    if (activeCalendarCategory === "timetable") {
      return (timetableByDate.get(dateKey(date)) || [])
        .sort((left, right) => String(left.start_time || "").localeCompare(String(right.start_time || "")))
        .map(timetableEntry);
    }
    const source = calendarData[activeCalendarCategory] || [];
    return rangeOccurrences(source, date).map((item) => calendarEntry(item, activeCalendarCategory));
  }

  function renderCalendar() {
    const end = addDays(calendarStart, 13);
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const todayKey = dateKey(today);
    const isUpcoming = dateKey(calendarStart) === todayKey;
    calendarTitle.textContent = isUpcoming ? "Next 2 weeks" : "Two-week schedule";
    calendarRange.textContent = `${calendarStart.toLocaleDateString(undefined, { month: "short", day: "numeric" })} – ${end.toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" })}`;
    const timetableByDate = expandWeeklyEntries(calendarData.timetable || [], calendarStart, 14);
    const visibleItems = [];
    const cells = Array.from({ length: 14 }, (_, offset) => {
      const date = addDays(calendarStart, offset);
      const key = dateKey(date);
      const items = calendarItemsFor(date, timetableByDate);
      visibleItems.push(...items);
      const entries = items.slice(0, 3).map((item) => `<article class="dashboard-day-entry ${item.category}"><span class="day-entry-time">${esc(item.time || "")}</span><b>${esc(item.title)}</b>${item.detail ? `<small>${esc(item.detail)}</small>` : ""}${item.kind ? `<span class="day-entry-kind">${esc(item.kind)}</span>` : ""}</article>`).join("");
      const more = items.length > 3 ? `<button type="button" class="dashboard-day-more" data-calendar-day="${key}" aria-label="Show all schedule items on ${esc(date.toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" }))}">+${items.length - 3} more</button>` : "";
      const todayLabel = key === todayKey ? '<span class="dashboard-day-today">Today</span>' : "";
      return `<article class="dashboard-day${key === todayKey ? " today" : ""}" role="gridcell" aria-label="${esc(date.toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" }))}"><header><span>${esc(date.toLocaleDateString(undefined, { weekday: "short" }))}</span><b>${date.getDate()}</b>${todayLabel}</header><div class="dashboard-day-entries">${entries}${more}</div></article>`;
    }).join("");
    calendar.innerHTML = cells;
    if (calendarLoading) {
      calendarStatus.textContent = "Loading your two-week schedule…";
      calendarStatus.classList.remove("error");
      calendarStatus.hidden = false;
    } else if (calendarData.errors?.length) {
      calendarStatus.textContent = `Some schedule data could not load: ${calendarData.errors.join(", ")}. Use Refresh to try again.`;
      calendarStatus.classList.add("error");
      calendarStatus.hidden = false;
    } else if (!visibleItems.length) {
      const labels = { timetable: "timetable entries", events: "events", assignments: "assignments", exams: "exams" };
      calendarStatus.textContent = `No ${labels[activeCalendarCategory]} in this two-week period.`;
      calendarStatus.classList.remove("error");
      calendarStatus.hidden = false;
    } else {
      calendarStatus.textContent = "";
      calendarStatus.classList.remove("error");
      calendarStatus.hidden = true;
    }
    syncAssignmentPanelHeight();
  }

  function showDaySchedule(date) {
    if (!date) return;
    const key = dateKey(date);
    const timetableByDate = expandWeeklyEntries(calendarData.timetable || [], calendarStart, 14);
    const groups = [
      {
        key: "timetable",
        label: "Timetable",
        items: (timetableByDate.get(key) || [])
          .sort((left, right) => String(left.start_time || "").localeCompare(String(right.start_time || "")))
          .map(timetableEntry)
      },
      { key: "events", label: "Events", items: rangeOccurrences(calendarData.events || [], date).map((item) => calendarEntry(item, "events")) },
      { key: "assignments", label: "Assignments", items: rangeOccurrences(calendarData.assignments || [], date).map((item) => calendarEntry(item, "assignments")) },
      { key: "exams", label: "Exams", items: rangeOccurrences(calendarData.exams || [], date).map((item) => calendarEntry(item, "exams")) }
    ];
    dayDialogTitle.textContent = date.toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric", year: "numeric" });
    const sections = groups.filter((group) => group.items.length).map((group) => {
      const entries = group.items.map((item) => {
        const classTeacher = item.classTeacher;
        const contactLinks = classTeacher?.email
          ? `<span class="assignment-contact-links"><a href="mailto:${esc(classTeacher.email)}" aria-label="Email ${esc(classTeacher.name || "class teacher")}" title="Email"><i class="iconsax icon-sms-copy" aria-hidden="true"></i></a></span>`
          : "";
        const classTeacherDetails = classTeacher
          ? `<span class="dashboard-dialog-class-teacher">${crownIcon}<b>Class teacher:</b> ${esc(classTeacher.name || "Teacher")}${contactLinks}</span>`
          : "";
        return `<article class="dashboard-dialog-entry ${group.key}"><span class="dashboard-dialog-time">${esc(item.time || "All day")}</span><div class="dashboard-dialog-entry-copy"><b>${esc(item.title)}</b>${item.detail ? `<small>${esc(item.detail)}</small>` : ""}${classTeacherDetails}${item.kind ? `<span class="day-entry-kind">${esc(item.kind)}</span>` : ""}</div></article>`;
      }).join("");
      return `<section class="dashboard-day-dialog-section ${group.key}"><h3>${esc(group.label)} <span>${group.items.length}</span></h3><div class="dashboard-dialog-entry-list">${entries}</div></section>`;
    }).join("");
    dayDialogContent.innerHTML = sections || '<p class="dashboard-day-dialog-empty">Nothing is scheduled for this day.</p>';
    dayDialog.showModal();
  }

  async function loadCalendar(data) {
    const current = ++calendarRequestId;
    const from = new Date(calendarStart);
    const to = addDays(from, 13);
    calendarLoading = true;
    calendarData = { events: [], timetable: [], assignments: [], exams: [], errors: [] };
    renderCalendar();
    const sources = [
      ["Timetable", () => loadTimetable(from, to, data)],
      ["Events", () => loadPlannerItems(from, to)],
      ["Assignments", () => apiData("/homework/class").then(apiRows)],
      ["Exams", () => apiData("/exams/list").then(apiRows)]
    ];
    const results = await Promise.allSettled(sources.map(([, load]) => load()));
    if (current !== calendarRequestId) return;
    calendarLoading = false;
    results.forEach((result, index) => {
      if (result.status === "rejected") {
        calendarData.errors.push(sources[index][0]);
        return;
      }
      const key = ["timetable", "events", "assignments", "exams"][index];
      let rows = result.value;
      if (key === "events") {
        rows = rows.filter((item) => ["event", "holiday", "announcement", "other"].includes(String(item.type || "").toLowerCase()));
      } else if (key === "assignments") {
        rows = rows.filter((item) => String(item.status || "").toUpperCase() !== "DRAFT");
      }
      calendarData[key] = rows;
    });
    renderCalendar();
  }

  function renderChildren(data) {
    const children = document.querySelector("[data-dashboard-children]");
    const rows = data.children || [];
    children.hidden = rows.length === 0;
    children.innerHTML = rows.map((child) => {
      const student = child.student || {};
      const name = student.name || "Student";
      const subjects = (child.subjects || []).slice(0, 5).map((subject) => subject.name || subject.Subject?.name).filter(Boolean);
      const timetable = (child.todays_timetable || []).slice(0, 2);
      return `<article class="child-card"><div class="child-card-heading"><span class="child-avatar">${esc(name.slice(0, 1).toUpperCase())}</span><span class="row-main"><b>${esc(name)}</b><small>${esc(standardName(student) || "Class not assigned")}</small></span><span class="row-tag">${esc(child.todays_attendance?.status || "Not marked")}</span></div>${subjects.length ? `<div class="child-subjects"><b>Subjects</b>${subjects.map((subject) => `<span>${esc(subject)}</span>`).join("")}</div>` : ""}${timetable.length ? `<div class="child-schedule"><b>Today's schedule</b>${timetable.map((item) => `<span>${esc(formatTime(item.start_time))} · ${esc(item.Subject?.name || item.period_name || "Class")}</span>`).join("")}</div>` : ""}<p class="child-fees">Fee pending: ₹ ${money(child.fee_stats?.overview?.total_pending)}</p></article>`;
    }).join("");
  }

  function render(data) {
    dashboardData = data;
    const role = String(data.role || "").toUpperCase();
    dateLabel.textContent = formatDate(data.date) || dateKey(new Date());
    updateHeroGreeting(data);
    renderMetrics(data);
    renderCharts(data);
    renderAssignments(data);
    renderChildren(data);
    loadCalendar(data);
  }

  document.querySelector(".dashboard-calendar-tabs").addEventListener("click", (event) => {
    const button = event.target.closest("[data-dashboard-calendar-tab]");
    if (!button) return;
    activeCalendarCategory = button.dataset.dashboardCalendarTab;
    document.querySelectorAll("[data-dashboard-calendar-tab]").forEach((tab) => {
      const selected = tab === button;
      tab.classList.toggle("active", selected);
      tab.setAttribute("aria-pressed", String(selected));
    });
    renderCalendar();
  });
  calendar.addEventListener("click", (event) => {
    const button = event.target.closest("[data-calendar-day]");
    if (!button || !calendar.contains(button)) return;
    showDaySchedule(parseDate(button.dataset.calendarDay));
  });
  dayDialog.querySelector("[data-dashboard-day-dialog-close]").addEventListener("click", () => dayDialog.close());
  dayDialog.addEventListener("click", (event) => {
    if (event.target === dayDialog) dayDialog.close();
  });
  if ("ResizeObserver" in window) {
    const scheduleObserver = new ResizeObserver(syncAssignmentPanelHeight);
    scheduleObserver.observe(schedulePanel);
  } else {
    window.addEventListener("resize", syncAssignmentPanelHeight);
  }
  window.matchMedia("(max-width: 1100px)").addEventListener("change", syncAssignmentPanelHeight);
  document.querySelector("[data-dashboard-calendar-prev]").addEventListener("click", () => {
    calendarStart = addDays(calendarStart, -14);
    if (dashboardData) loadCalendar(dashboardData);
  });
  document.querySelector("[data-dashboard-calendar-next]").addEventListener("click", () => {
    calendarStart = addDays(calendarStart, 14);
    if (dashboardData) loadCalendar(dashboardData);
  });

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
