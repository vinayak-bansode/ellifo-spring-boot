package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

/** Server-rendered class pages and class-scoped actions. */
@Controller
@Validated
@RequiredArgsConstructor
public class ClassUiController {
    private final StandardService standardService;
    private final SubjectService subjectService;
    private final StudentImportExportService studentImportExportService;
    private final TeacherStandardSubjectService assignmentService;
    private final UserService userService;
    private final CurrentUserService currentUserService;
    private final OrganizationRepository organizationRepository;
    private final AcademicYearRepository academicYearRepository;

    @GetMapping("/classes")
    public String classes(Authentication authentication, Model model) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return "redirect:/login";
        Integer userId = Integer.valueOf(authentication.getName());
        Integer organizationId = currentUserService.organizationId();
        addPageContext(model, jwtAuthentication.getToken(), organizationId, "Classes", "Class and subject setup");
        List<StandardResponseDto> classes = standardService.listForUser(userId).data();
        List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
        List<TeacherStandardSubjectResponseDto> teacherAssignments = "ADMIN".equalsIgnoreCase(
                jwtAuthentication.getToken().getClaimAsString("role"))
                ? assignmentService.listForCurrentOrganization().data()
                : assignmentService.listForUser().data();
        Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass = new HashMap<>();
        classes.forEach(schoolClass -> subjectsByClass.put(schoolClass.id(), new java.util.ArrayList<>()));
        subjects.stream()
                .filter(subject -> subject.standardId() != null)
                .filter(subject -> subjectsByClass.containsKey(subject.standardId()))
                .forEach(subject -> subjectsByClass.get(subject.standardId()).add(subject));
        List<StandardResponseDto> classesWithSubjects = classes.stream()
                .filter(schoolClass -> !subjectsByClass.get(schoolClass.id()).isEmpty()).toList();
        Map<Integer, List<StandardResponseDto>> copySourcesByClass = new HashMap<>();
        classes.forEach(targetClass -> copySourcesByClass.put(targetClass.id(), classesWithSubjects.stream()
                .filter(sourceClass -> !sourceClass.id().equals(targetClass.id())).toList()));
        Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsByClass = new HashMap<>();
        classes.forEach(schoolClass -> assignmentsByClass.put(schoolClass.id(), new java.util.ArrayList<>()));
        teacherAssignments.stream()
                .filter(assignment -> assignment.standardId() != null)
                .filter(assignment -> assignmentsByClass.containsKey(assignment.standardId()))
                .forEach(assignment -> assignmentsByClass.get(assignment.standardId()).add(assignment));
        Map<Integer, String> classTeacherNames = new HashMap<>();
        Map<Integer, Integer> classTeacherIds = new HashMap<>();
        Map<Integer, String> classSubtitles = new HashMap<>();
        Map<Integer, Long> teacherCountsByClass = new HashMap<>();
        assignmentsByClass.forEach((classId, rows) -> {
            rows.stream().filter(TeacherStandardSubjectResponseDto::classTeacher)
                    .map(TeacherStandardSubjectResponseDto::teacherName).filter(java.util.Objects::nonNull)
                    .findFirst().ifPresent(name -> classTeacherNames.put(classId, name));
            rows.stream().filter(TeacherStandardSubjectResponseDto::classTeacher)
                    .map(TeacherStandardSubjectResponseDto::userId).filter(java.util.Objects::nonNull)
                    .findFirst().ifPresent(id -> classTeacherIds.put(classId, id));
            teacherCountsByClass.put(classId, rows.stream().map(TeacherStandardSubjectResponseDto::userId)
                    .filter(java.util.Objects::nonNull).distinct().count());
        });
        classes.forEach(schoolClass -> {
            List<String> subtitleParts = new java.util.ArrayList<>();
            if (schoolClass.stream() != null && !schoolClass.stream().isBlank())
                subtitleParts.add(schoolClass.stream());
            if (schoolClass.roomName() != null && !schoolClass.roomName().isBlank())
                subtitleParts.add("Room " + schoolClass.roomName());
            subtitleParts.add(classTeacherNames.getOrDefault(schoolClass.id(), "No class teacher"));
            classSubtitles.put(schoolClass.id(), String.join(" | ", subtitleParts));
        });
        Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = new HashMap<>();
        teacherAssignments.stream().filter(assignment -> assignment.subjectId() != null)
                .forEach(assignment -> assignmentsBySubject.computeIfAbsent(
                        assignment.subjectId(), ignored -> new java.util.ArrayList<>()).add(assignment));
        Map<Integer, String> teacherNamesBySubject = new HashMap<>();
        Map<Integer, String> teacherIdsBySubject = new HashMap<>();
        assignmentsBySubject.forEach((subjectId, rows) -> {
            teacherNamesBySubject.put(subjectId, rows.stream().map(TeacherStandardSubjectResponseDto::teacherName)
                    .filter(java.util.Objects::nonNull).distinct().collect(java.util.stream.Collectors.joining(", ")));
            teacherIdsBySubject.put(subjectId, rows.stream().map(TeacherStandardSubjectResponseDto::userId)
                    .filter(java.util.Objects::nonNull).distinct().map(String::valueOf)
                    .collect(java.util.stream.Collectors.joining(",")));
        });
        Map<String, Long> streamCounts = new LinkedHashMap<>();
        classes.stream().map(StandardResponseDto::stream).filter(stream -> stream != null && !stream.isBlank())
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(stream -> streamCounts.put(stream,
                        classes.stream().filter(schoolClass -> stream.equalsIgnoreCase(schoolClass.stream())).count()));
        java.util.Set<Integer> subjectsWithTeacher = teacherAssignments.stream()
                .filter(assignment -> !assignment.classTeacher() && assignment.subjectId() != null)
                .map(TeacherStandardSubjectResponseDto::subjectId).collect(java.util.stream.Collectors.toSet());
        Map<Integer, Long> pendingSubjectsByClass = new HashMap<>();
        subjectsByClass.forEach((classId, subjectRows) -> pendingSubjectsByClass.put(classId,
                subjectRows.stream().filter(subject -> !subjectsWithTeacher.contains(subject.id())).count()));
        model.addAttribute("classes", classes);
        model.addAttribute("subjects", subjects);
        model.addAttribute("subjectsByClass", subjectsByClass);
        model.addAttribute("classesWithSubjects", classesWithSubjects);
        model.addAttribute("copySourcesByClass", copySourcesByClass);
        model.addAttribute("assignmentsByClass", assignmentsByClass);
        model.addAttribute("classTeacherNames", classTeacherNames);
        model.addAttribute("classTeacherIds", classTeacherIds);
        model.addAttribute("classSubtitles", classSubtitles);
        model.addAttribute("teacherCountsByClass", teacherCountsByClass);
        model.addAttribute("pendingSubjectsByClass", pendingSubjectsByClass);
        model.addAttribute("teacherNamesBySubject", teacherNamesBySubject);
        model.addAttribute("teacherIdsBySubject", teacherIdsBySubject);
        model.addAttribute("streamCounts", streamCounts);
        model.addAttribute("facultyCount", teacherAssignments.stream()
                .map(TeacherStandardSubjectResponseDto::userId).filter(java.util.Objects::nonNull).distinct().count());
        model.addAttribute("pendingTeacherCount", subjects.stream()
                .filter(subject -> !subjectsWithTeacher.contains(subject.id())).count());
        model.addAttribute("canAddClass", hasExactPermission(authentication, "ADD_STANDARD"));
        model.addAttribute("canEditClass", hasExactPermission(authentication, "EDIT_STANDARD"));
        model.addAttribute("canDeleteClass", hasExactPermission(authentication, "DELETE_STANDARD"));
        model.addAttribute("canAddSubject", hasExactPermission(authentication, "ADD_SUBJECT"));
        model.addAttribute("canManageSubject", hasExactPermission(authentication, "ADD_SUBJECT")
                || hasExactPermission(authentication, "EDIT_SUBJECT")
                || hasExactPermission(authentication, "DELETE_SUBJECT")
                || hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
        model.addAttribute("activeTeachers", userService.listByOrganization(organizationId).data().stream()
                .filter(UserListItemResponseDto::active)
                .sorted(java.util.Comparator.comparing(user -> firstNonBlank(
                        user.firstName() + " " + user.lastName(), "Teacher " + user.id()),
                        String.CASE_INSENSITIVE_ORDER))
                .toList());
        model.addAttribute("canAssignClassTeacher", hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
        model.addAttribute("canAddStudent", hasExactPermission(authentication, "ADD_STUDENT"));
        model.addAttribute("canViewStudents", hasExactPermission(authentication, "VIEW_STUDENT"));
        return "product/classes/classes";
    }

    @PostMapping("/classes/save")
    public String saveClass(
            Authentication authentication, @Valid @ModelAttribute ClassForm form,
            RedirectAttributes redirectAttributes) {
        try {
            StandardRequestDto request = new StandardRequestDto();
            request.setClass_name(form.className());
            request.setSection(form.section());
            request.setStream(form.stream());
            request.setRoom_name(form.roomName());
            if (form.id() == null)
                standardService.createForUser(Integer.valueOf(authentication.getName()), request);
            else
                standardService.updateForUser(Integer.valueOf(authentication.getName()), form.id(), request);
            redirectAttributes.addFlashAttribute("successMessage", "Class saved.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/classes";
    }

    @PostMapping("/classes/{id}/delete")
    public String deleteClass(Authentication authentication, @PathVariable Integer id,
                              RedirectAttributes redirectAttributes) {
        try {
            ApiResponseDto<?> result = standardService.deleteForUser(Integer.valueOf(authentication.getName()), id);
            redirectAttributes.addFlashAttribute("successMessage", result.message());
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/classes";
    }

    @PostMapping("/classes/class-teacher/save")
    @RequiresPermission("ADD_TEACHER_ASSIGNMENT")
    public String assignClassTeacher(
            @Valid @ModelAttribute ClassTeacherForm form,
            RedirectAttributes redirectAttributes) {
        try {
            standardService.requireInOrganization(form.standardId(), currentUserService.organizationId());
            TeacherStandardSubjectRequestDto request = new TeacherStandardSubjectRequestDto();
            request.setUserId(form.userId());
            request.setStandardId(form.standardId());
            request.setType("CLASS_TEACHER");
            request.setClassTeacher(true);
            assignmentService.create(request);
            redirectAttributes.addFlashAttribute("successMessage", "Class teacher assigned successfully.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/classes";
    }

    @PostMapping("/classes/{id}/students/import")
    @RequiresPermission("ADD_STUDENT")
    public String importStudentsToClass(
            @PathVariable Integer id,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            RedirectAttributes redirectAttributes) {
        try {
            Map<String, Object> result = studentImportExportService.importForCurrentOrganization(id, file);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Import complete: " + result.get("created_count") + " students added, "
                            + result.get("duplicate_count") + " duplicates skipped, "
                            + result.get("error_count") + " row errors.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/classes";
    }

    @PostMapping("/classes/{id}/subjects/quick-add")
    public String quickAddSubject(@PathVariable Integer id, @Valid @ModelAttribute QuickSubjectForm form,
                                  RedirectAttributes redirectAttributes) {
        try {
            SubjectRequestDto request = new SubjectRequestDto();
            request.setName(form.name());
            request.setStandardId(id);
            request.setAcademicYearId(currentUserService.academicYearId());
            request.setActive(true);
            request.setElective(false);
            subjectService.create(request);
            redirectAttributes.addFlashAttribute("successMessage", "Subject added to class.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/classes";
    }

    private void addPageContext(Model model, Jwt jwt, Integer organizationId, String title, String subtitle) {
        model.addAttribute("displayName", firstNonBlank(jwt.getClaimAsString("name"),
                jwt.getClaimAsString("first_name"), jwt.getClaimAsString("email"), "School administrator"));
        model.addAttribute("roleLabel", firstNonBlank(jwt.getClaimAsString("role"), "User").replace('_', ' '));
        model.addAttribute("profileEmail", firstNonBlank(jwt.getClaimAsString("email"), "Account email"));
        model.addAttribute("organizationName", organizationRepository.findById(organizationId)
                .map(organization -> organization.getName()).orElse("Your school"));
        Integer academicYearId = currentUserService.academicYearId();
        model.addAttribute("academicYear", academicYearId == null ? "Academic year"
                : academicYearRepository.findByIdAndOrganization_Id(academicYearId, organizationId)
                .map(year -> year.getName()).orElse("Academic year"));
        model.addAttribute("pageTitle", title);
        model.addAttribute("pageSubtitle", subtitle);
    }

    private String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    /**
     * Matches the exact grants required by the existing write services before showing an action.
     */
    private boolean hasExactPermission(Authentication authentication, String permissionName) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return false;
        Jwt jwt = jwtAuthentication.getToken();
        if ("ADMIN".equalsIgnoreCase(jwt.getClaimAsString("role"))) return true;
        Object rawPermissions = jwt.getClaims().get("permissions");
        if (!(rawPermissions instanceof Collection<?> permissions)) return false;
        return permissions.stream().anyMatch(grant -> {
            if (grant instanceof String name) return permissionName.equalsIgnoreCase(name);
            if (grant instanceof Map<?, ?> values) {
                for (String key : List.of("permission", "name", "key")) {
                    Object value = values.get(key);
                    if (value instanceof String name && permissionName.equalsIgnoreCase(name)) return true;
                }
            }
            return false;
        });
    }

    private String firstNonBlank(String first, String second, String third, String fallback) {
        for (String value : List.of(first == null ? "" : first, second == null ? "" : second,
                third == null ? "" : third)) {
            if (!value.isBlank()) return value;
        }
        return fallback;
    }

    public record ClassForm(Integer id, @NotBlank String className, @NotBlank String section, String stream, String roomName) {}
    public record ClassTeacherForm(@NotNull Integer standardId, @NotNull Integer userId) {}
    public record QuickSubjectForm(@NotBlank String name) {}
}
