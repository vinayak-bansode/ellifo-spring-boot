(() => {
  const form = document.querySelector("[data-student-record-form]");
  const alert = document.querySelector("[data-form-alert]");
  if (!form) return;

  const photoInput = form.querySelector("[data-photo-file]");
  const photoName = form.querySelector("[data-photo-name]");

  const studentId = form.dataset.studentId;
  const api = async (url) => {
    const response = await fetch(url, {
      headers: { Accept: "application/json" },
    });
    const result = await response.json().catch(() => ({}));
    if (!response.ok || result.success === false) {
      throw new Error(result.message || `Request failed (${response.status}).`);
    }
    return result.data ?? result;
  };

  async function loadFormData() {
    const classSelect = form.elements.namedItem("standard_id");
    const [classes, student] = await Promise.all([
      api("/standards/list"),
      studentId
        ? api(`/students/${encodeURIComponent(studentId)}`)
        : Promise.resolve(null),
    ]);
    const classRows = Array.isArray(classes) ? classes : (classes?.data ?? []);
    for (const schoolClass of classRows) {
      const option = document.createElement("option");
      option.value = schoolClass.id;
      option.textContent = [
        schoolClass.class_name ?? schoolClass.className,
        schoolClass.section,
      ]
        .filter(Boolean)
        .join(" · ");
      classSelect.append(option);
    }
    if (!student) return;
    const pageTitle = document.querySelector(".record-page-heading h1");
    const eyebrow = document.querySelector(".record-page-heading .eyebrow");
    const intro = document.querySelector(".record-page-heading p");
    const submitLabel = form.querySelector("[data-submit-label]");
    if (pageTitle) pageTitle.textContent = "Edit student profile";
    if (eyebrow) eyebrow.textContent = "STUDENT RECORD";
    if (intro)
      intro.textContent = "Update student information and enrollment details.";
    if (submitLabel) submitLabel.textContent = "Save changes";
    const cancel = form.querySelector("[data-student-cancel]");
    if (cancel) cancel.href = `/students/${encodeURIComponent(studentId)}/view`;
    const extra = student.extra_data ?? student.extraData ?? {};
    for (const [name, value] of Object.entries({ ...student, ...extra })) {
      const control = form.elements.namedItem(name);
      if (!control) continue;
      if (control instanceof RadioNodeList) {
        for (const radio of control)
          radio.checked = radio.value === String(value ?? "").toUpperCase();
      } else if (control.type === "checkbox") {
        control.checked = value === true || value === 1 || value === "true";
      } else if (control.type !== "file" && value != null) {
        control.value = String(value).slice(
          0,
          control.type === "date" ? 10 : undefined,
        );
      }
    }
    const image =
      student.profile_image ??
      student.profileImage ??
      student.photo_url ??
      student.photoUrl;
    if (image) {
      const preview = document.createElement("img");
      preview.dataset.photoPreview = "";
      preview.src = image;
      preview.alt = "Current student photo";
      photoPlaceholder?.replaceWith(preview);
    }
  }

  loadFormData().catch((error) => {
    alert.textContent = error.message || "Could not load the student form.";
    alert.hidden = false;
    form.querySelector('button[type="submit"]').disabled = true;
  });

  photoInput?.addEventListener("change", () => {
    const file = photoInput.files?.[0];
    if (!file) return;
    if (
      !["image/jpeg", "image/png"].includes(file.type) ||
      file.size > 5 * 1024 * 1024
    ) {
      photoInput.value = "";
      alert.textContent = "Choose a JPG or PNG image up to 5 MB.";
      alert.hidden = false;
      return;
    }
    photoName.textContent = file.name;
    const url = URL.createObjectURL(file);
    const photoPreview = form.querySelector("[data-photo-preview]");
    const photoPlaceholder = form.querySelector("[data-photo-placeholder]");
    if (photoPreview) {
      photoPreview.src = url;
    } else {
      const image = document.createElement("img");
      image.dataset.photoPreview = "";
      image.alt = "Selected student photo";
      image.src = url;
      photoPlaceholder?.replaceWith(image);
    }
    alert.hidden = true;
  });

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const submit = form.querySelector('button[type="submit"]');
    const label = submit.querySelector("span");
    const original = label.textContent;
    const data = Object.fromEntries(new FormData(form));
    // The file is uploaded to the dedicated photo endpoint after the student is saved.
    delete data.photo;
    for (const checkbox of form.querySelectorAll("[data-extra-boolean]")) {
      data[checkbox.name] = checkbox.checked;
    }
    for (const [key, value] of Object.entries(data)) {
      if (value === "") data[key] = null;
    }
    data.standard_id = Number(data.standard_id);
    submit.disabled = true;
    label.textContent = "Saving…";
    alert.hidden = true;

    try {
      let studentId = form.dataset.studentId || "";
      const response = await fetch(
        studentId ? `/students/${studentId}` : "/students/create",
        {
          method: studentId ? "PUT" : "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(data),
        },
      );
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false) {
        throw new Error(
          result.message ||
            "Could not save the student record. Check the required fields and try again.",
        );
      }
      studentId = result.data?.id || studentId;
      if (photoInput?.files?.[0] && studentId) {
        form.dataset.studentId = studentId;
        label.textContent = "Uploading photo…";
        const upload = new FormData();
        upload.append("file", photoInput.files[0]);
        const photoResponse = await fetch(`/students/${studentId}/photo`, {
          method: "POST",
          body: upload,
        });
        const photoResult = await photoResponse.json().catch(() => ({}));
        if (!photoResponse.ok || photoResult.success === false) {
          throw new Error(
            photoResult.message ||
              "Student saved, but the photo could not be uploaded. Try saving again.",
          );
        }
      }
      window.location.assign(
        studentId ? `/students/${studentId}/view` : "/students",
      );
    } catch (error) {
      alert.textContent = error.message || "Could not save the student record.";
      alert.hidden = false;
      alert.scrollIntoView({ behavior: "smooth", block: "center" });
      submit.disabled = false;
      label.textContent = original;
    }
  });
})();
