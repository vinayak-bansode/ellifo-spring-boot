(() => {
  const showToast = (message, type) => window.showToast?.(message, type);
  // --- Add / Edit Subject Dialog ---
  const subjectDialog = document.querySelector("[data-subject-dialog]");
  const saveSubjectForm = document.querySelector("[data-save-subject-form]");

  document.querySelectorAll("[data-open-subject-form]").forEach((button) => {
    button.addEventListener("click", () => openSubjectForm());
  });
  document.querySelectorAll("[data-edit-subject]").forEach((button) => {
    button.addEventListener("click", () => openSubjectForm(button.dataset));
  });
  subjectDialog?.querySelectorAll("[data-close-dialog]").forEach((button) => {
    button.addEventListener("click", () => subjectDialog?.close());
  });

  function openSubjectForm(subject = null) {
    if (!subjectDialog || !saveSubjectForm) return;
    saveSubjectForm.reset();
    saveSubjectForm.elements.id.value = subject?.id || "";
    saveSubjectForm.elements.standardId.value = subject?.standardId || subjectDialog.dataset.defaultClassId || "";
    saveSubjectForm.elements.standardId.dispatchEvent(new Event("change", { bubbles: true }));
    saveSubjectForm.elements.name.value = subject?.name || "";
    saveSubjectForm.elements.code.value = subject?.code || "";
    saveSubjectForm.elements.description.value = subject?.description || "";
    saveSubjectForm.querySelector("[data-elective-toggle]").checked = subject?.elective === "true";
    const activeValue = saveSubjectForm.querySelector("[data-active-value]");
    if (activeValue) activeValue.value = subject?.active === "false" ? "false" : "true";

    subjectDialog.querySelector("[data-dialog-title]").textContent = subject ? "Edit Subject" : "New Subject";
    subjectDialog.querySelector("[data-submit-label]").textContent = subject ? "Save Changes" : "Create Subject";
    subjectDialog.showModal();
  }

  saveSubjectForm?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = saveSubjectForm;
    const submitBtn = form.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = "Saving...";

    const id = form.elements.id.value;
    const body = {
      standard_id: parseInt(form.elements.standardId.value, 10),
      name: form.elements.name.value.trim(),
      code: form.elements.code.value.trim() || null,
      description: form.elements.description.value.trim() || null,
      is_elective: form.querySelector("[data-elective-toggle]").checked,
      is_active: form.querySelector("[data-active-value]")?.value !== "false"
    };

    try {
      const url = id ? `/subjects/${id}` : "/subjects/create";
      const method = id ? "PUT" : "POST";
      const response = await fetch(url, {
        method,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body)
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast(`Subject ${id ? "updated" : "created"} successfully!`, "success");
        subjectDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || "Could not save subject.", "error");
      }
    } catch (_) {
      showToast("Network error.", "error");
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

})();
