(() => {
  const form = document.querySelector("[data-student-record-form]");
  const alert = document.querySelector("[data-form-alert]");
  if (!form) return;

  const photoInput = form.querySelector("[data-photo-file]");
  const photoPreview = form.querySelector("[data-photo-preview]");
  const photoPlaceholder = form.querySelector("[data-photo-placeholder]");
  const photoName = form.querySelector("[data-photo-name]");

  // Keep the required identity and enrollment fields visible first. The rest
  // of the Flutter student record is available in focused, collapsible groups.
  const sectionOrder = [
    "Personal information",
    "Address information",
    "Academic information",
    "Guardian information",
    "Father's information",
    "Mother's information",
    "Demographic information",
    "Government IDs",
    "Social and religious information",
    "Disability information (CWSN)",
    "Admission details",
    "Scholarship information",
    "School services",
    "Languages and promotion",
    "Health information",
    "Dropout information",
    "Profile photo",
  ];
  const submitActions = form.querySelector(".record-form-actions");
  const studentSections = [
    ...form.querySelectorAll("[data-student-section]"),
  ].sort((left, right) => {
    const leftTitle =
      left.querySelector("h2")?.textContent.trim().toLowerCase() || "";
    const rightTitle =
      right.querySelector("h2")?.textContent.trim().toLowerCase() || "";
    const leftIndex = sectionOrder.findIndex(
      (title) => title.toLowerCase() === leftTitle,
    );
    const rightIndex = sectionOrder.findIndex(
      (title) => title.toLowerCase() === rightTitle,
    );
    return (
      (leftIndex < 0 ? sectionOrder.length : leftIndex) -
      (rightIndex < 0 ? sectionOrder.length : rightIndex)
    );
  });
  studentSections.forEach((section) =>
    form.insertBefore(section, submitActions),
  );
  studentSections.forEach((section, index) => {
    const heading = section.querySelector(".record-section-heading");
    if (!heading) return;

    const content = document.createElement("div");
    content.className = "record-section-content";
    const children = [...section.children].filter((child) => child !== heading);
    children.forEach((child) => content.append(child));
    section.append(content);

    const contentId = `student-section-content-${index + 1}`;
    content.id = contentId;
    heading.setAttribute("role", "button");
    heading.setAttribute("tabindex", "0");
    heading.setAttribute("aria-controls", contentId);
    heading.setAttribute("aria-expanded", index === 0 ? "true" : "false");

    const chevron = document.createElement("i");
    chevron.className = "iconsax icon-arrow-down-copy record-section-chevron";
    chevron.setAttribute("aria-hidden", "true");
    heading.append(chevron);

    const setExpanded = (expanded) => {
      heading.setAttribute("aria-expanded", String(expanded));
      content.hidden = !expanded;
      section.classList.toggle("is-collapsed", !expanded);
    };
    setExpanded(index === 0);
    heading.addEventListener("click", () => setExpanded(content.hidden));
    heading.addEventListener("keydown", (event) => {
      if (event.key !== "Enter" && event.key !== " ") return;
      event.preventDefault();
      setExpanded(content.hidden);
    });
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
      window.ellifoNavigate(
        form.dataset.successUrl || (studentId ? `/students/${studentId}/view` : "/students"),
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
