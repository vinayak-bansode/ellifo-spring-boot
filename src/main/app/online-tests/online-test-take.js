(() => {
  const root = document.querySelector("[data-test-take]");
  if (!root) return;
  const token = root.dataset.publicToken;
  const loading = root.querySelector("[data-test-loading]");
  const intro = root.querySelector("[data-test-intro]");
  const taking = root.querySelector("[data-test-taking]");
  const complete = root.querySelector("[data-test-complete]");
  const unavailable = root.querySelector("[data-test-unavailable]");
  const error = root.querySelector("[data-test-error]");
  const questionContainer = root.querySelector("[data-test-questions]");
  const answerForm = root.querySelector("[data-test-answer-form]");
  let testData = null;
  let attemptId = null;
  let deadline = null;
  let timerId = null;
  let submitting = false;

  async function request(url, options = {}) {
    const response = await fetch(url, {
      credentials: "same-origin",
      headers: {
        Accept: "application/json",
        ...(options.body ? { "Content-Type": "application/json" } : {}),
      },
      ...options,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result?.data ?? result;
  }

  function showUnavailable(message) {
    loading.hidden = true;
    intro.hidden = true;
    taking.hidden = true;
    unavailable.hidden = false;
    if (message)
      unavailable.querySelector("[data-test-unavailable-copy]").textContent =
        message;
  }

  function renderTest(data) {
    testData = data;
    if (data.already_attempted)
      return showUnavailable("This student has already submitted this test.");
    root.querySelector("[data-test-organization]").textContent =
      data.organization?.name || "ONLINE TEST";
    root.querySelector("[data-test-title]").textContent =
      data.test?.title || "Online test";
    window.EllifoTestContent.render(root.querySelector("[data-test-instructions]"),
      data.test?.instructions || "Answer each question, then submit your test.");
    root.querySelector("[data-test-duration]").textContent = data.test
      ?.duration_minutes
      ? `${data.test.duration_minutes} minutes`
      : "No limit";
    root.querySelector("[data-test-total]").textContent =
      data.test?.total_marks ?? "—";
    root.querySelector("[data-test-count]").textContent =
      data.questions?.length || 0;
    loading.hidden = true;
    intro.hidden = false;
  }

  async function startTest(event) {
    event.preventDefault();
    const startButton = root.querySelector("[data-test-start]");
    const guestForm = root.querySelector("[data-test-guest-form]");
    const guest = Object.fromEntries(new FormData(guestForm).entries());
    error.hidden = true;
    startButton.disabled = true;
    try {
      const result = await request(
        `/api/public/online-test/${encodeURIComponent(token)}/start`,
        { method: "POST", body: JSON.stringify(guest) },
      );
      attemptId = result.attempt_id;
      deadline = new Date(result.deadline).getTime();
      renderQuestions();
      intro.hidden = true;
      taking.hidden = false;
      updateTimer();
      timerId = window.setInterval(updateTimer, 1000);
    } catch (startError) {
      error.textContent = startError.message;
      error.hidden = false;
    } finally {
      startButton.disabled = false;
    }
  }

  function renderQuestions() {
    questionContainer.replaceChildren();
    (testData.questions || []).forEach((question, index) => {
      const card = document.createElement("section");
      card.className = "test-take-question";
      const meta = document.createElement("div");
      meta.className = "test-question-meta";
      const number = document.createElement("span");
      number.textContent = `Question ${index + 1}`;
      const marks = document.createElement("span");
      marks.textContent = `${question.marks || 0} marks`;
      meta.append(number, marks);
      const title = document.createElement("h2");
      window.EllifoTestContent.render(title, question.question_text || "");
      const options = document.createElement("div");
      options.className = "test-take-options";
      (question.OnlineTestOptions || question.options || []).forEach(
        (option, optionIndex) => {
          const label = document.createElement("label");
          label.className = "test-take-option";
          const input = document.createElement("input");
          input.type = "radio";
          input.name = `question-${question.id}`;
          input.value = String(option.id);
          input.dataset.questionId = String(question.id);
          const text = document.createElement("span");
          window.EllifoTestContent.render(text, option.option_text || `Choice ${optionIndex + 1}`);
          label.append(input, text);
          options.append(label);
        },
      );
      card.append(meta, title, options);
      questionContainer.append(card);
    });
    root.querySelector("[data-test-active-title]").textContent =
      testData.test?.title || "Online test";
    root.querySelector("[data-test-progress]").textContent =
      `${testData.questions?.length || 0} questions`;
  }

  function updateTimer() {
    const remaining = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
    const minutes = Math.floor(remaining / 60)
      .toString()
      .padStart(2, "0");
    const seconds = (remaining % 60).toString().padStart(2, "0");
    const timer = root.querySelector("[data-test-timer]");
    timer.textContent = `${minutes}:${seconds}`;
    timer.classList.toggle("test-timer-warning", remaining <= 60);
    if (!remaining && !submitting) submitAnswers(true);
  }

  async function submitAnswers(fromTimer = false) {
    if (submitting) return;
    if (
      !fromTimer &&
      !window.confirm(
        "Submit your answers now? You will not be able to change them.",
      )
    )
      return;
    submitting = true;
    const submitButton = root.querySelector("[data-test-submit]");
    const answerError = root.querySelector("[data-test-answer-error]");
    submitButton.disabled = true;
    const answers = [
      ...answerForm.querySelectorAll('input[type="radio"]:checked'),
    ].map((input) => ({
      question_id: Number(input.dataset.questionId),
      selected_option_id: Number(input.value),
    }));
    try {
      const result = await request(
        `/api/public/online-test/${encodeURIComponent(token)}/attempt/${encodeURIComponent(attemptId)}/submit`,
        { method: "POST", body: JSON.stringify({ answers }) },
      );
      window.clearInterval(timerId);
      taking.hidden = true;
      complete.hidden = false;
      complete.querySelector("[data-test-complete-title]").textContent =
        result.status === "EXPIRED" ? "Time ended" : "Test submitted";
      complete.querySelector("[data-test-complete-message]").textContent =
        `Your score: ${result.marks_obtained ?? 0} of ${result.total_marks ?? 0} marks.`;
    } catch (submitError) {
      answerError.textContent = submitError.message;
      answerError.hidden = false;
      submitButton.disabled = false;
      submitting = false;
    }
  }

  root
    .querySelector("[data-test-guest-form]")
    .addEventListener("submit", startTest);
  answerForm.addEventListener("submit", (event) => {
    event.preventDefault();
    submitAnswers(false);
  });
  request(`/api/public/online-test/${encodeURIComponent(token)}`)
    .then(renderTest)
    .catch((loadError) => showUnavailable(loadError.message));
})();
