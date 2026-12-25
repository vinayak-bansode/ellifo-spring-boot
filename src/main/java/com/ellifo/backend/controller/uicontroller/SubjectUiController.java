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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

/** Server-rendered subject pages and subject-assignment actions. */
@Controller
@Validated
@RequiredArgsConstructor
public class SubjectUiController {
    private final StandardService standardService;
    private final SubjectService subjectService;
    private final SubjectExportService subjectExportService;
    private final TeacherStandardSubjectService assignmentService;
    private final UserService userService;
    private final CurrentUserService currentUserService;
    private final OrganizationRepository organizationRepository;
    private final AcademicYearRepository academicYearRepository;

    @GetMapping("/subjects/manage")
    public String subjects(Authentication authentication,
                           @RequestParam(required = false) Integer classId, Model model) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return "redirect:/login";
        Integer organizationId = currentUserService.organizationId();
        addPageContext(model, jwtAuthentication.getToken(), organizationId, "Subjects", "Subjects by class and teacher");
        List<StandardResponseDto> classes = standardService.listForUser(Integer.valueOf(authentication.getName())).data();
        model.addAttribute("classes", classes);
        model.addAttribute("selectedClassId", classId == null ? "" : classId.toString());
        List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
        model.addAttribute("subjects", subjects);
        String role = jwtAuthentication.getToken().getClaimAsString("role");
        List<TeacherStandardSubjectResponseDto> teacherAssignments = "ADMIN".equalsIgnoreCase(role)
                ? assignmentService.listForCurrentOrganization().data()
                : assignmentService.listForUser().data();
        model.addAttribute("teacherAssignments", teacherAssignments);
        Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = new HashMap<>();
        teacherAssignments.forEach(assignment -> {
            if (assignment.subjectId() != null) {
                assignmentsBySubject.computeIfAbsent(assignment.subjectId(), ignored -> new java.util.ArrayList<>())
                        .add(assignment);
            } else if (assignment.classTeacher() && assignment.standardId() != null) {
                subjects.stream().filter(subject -> assignment.standardId().equals(subject.standardId()))
                        .forEach(subject -> assignmentsBySubject.computeIfAbsent(
                                subject.id(), ignored -> new java.util.ArrayList<>()).add(assignment));
            }
        });
        model.addAttribute("assignmentsBySubject", assignmentsBySubject);
        Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass = new HashMap<>();
        classes.forEach(schoolClass -> subjectsByClass.put(schoolClass.id(), new java.util.ArrayList<>()));
        subjects.stream()
                .filter(subject -> subject.standardId() != null)
                .filter(subject -> subjectsByClass.containsKey(subject.standardId()))
                .forEach(subject -> subjectsByClass.get(subject.standardId()).add(subject));
        model.addAttribute("subjectsByClass", subjectsByClass);
        Map<Integer, String> teacherIdsBySubject = new HashMap<>();
        assignmentsBySubject.forEach((subjectId, rows) -> teacherIdsBySubject.put(subjectId,
                rows.stream().map(TeacherStandardSubjectResponseDto::userId)
                        .filter(java.util.Objects::nonNull).distinct().map(String::valueOf)
                        .collect(java.util.stream.Collectors.joining(","))));
        model.addAttribute("teacherIdsBySubject", teacherIdsBySubject);
        List<UserListItemResponseDto> availableTeachers = userService.listByOrganization(organizationId).data()
                .stream().filter(UserListItemResponseDto::active)
                .sorted(java.util.Comparator.comparing(user -> firstNonBlank(
                        user.firstName() + " " + user.lastName(), "Teacher " + user.id()),
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
        Map<Integer, String> teacherOptions = new LinkedHashMap<>();
        availableTeachers.forEach(user -> teacherOptions.put(user.id(), firstNonBlank(
                user.firstName() + " " + user.lastName(), "Teacher " + user.id())));
        model.addAttribute("teacherOptions", teacherOptions);
        model.addAttribute("canAssignTeacher", hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
        model.addAttribute("canDeleteAssignment", hasExactPermission(authentication, "DELETE_TEACHER_ASSIGNMENT"));
        model.addAttribute("canAddSubject", hasExactPermission(authentication, "ADD_SUBJECT"));
        model.addAttribute("canEditSubject", hasExactPermission(authentication, "EDIT_SUBJECT"));
        model.addAttribute("canDeleteSubject", hasExactPermission(authentication, "DELETE_SUBJECT"));
        return "product/subjects/subjects";
    }

    @GetMapping("/subjects/manage/export")
    public ResponseEntity<byte[]> exportSubjects(
            Authentication authentication,
            @RequestParam(required = false) Integer classId,
            @RequestParam(required = false) Integer teacherId,
            @RequestParam(required = false) String search) throws java.io.IOException {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        byte[] workbook = subjectExportService.export(
                Integer.valueOf(authentication.getName()),
                currentUserService.organizationId(),
                jwtAuthentication.getToken().getClaimAsString("role"),
                classId,
                teacherId,
                search);
        String filename = "subjects-" + java.time.LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment()
                                .filename(filename).build().toString())
                .body(workbook);
    }

    @PostMapping("/subjects/manage/save")
    public String saveSubject(
            Authentication authentication, @Valid @ModelAttribute SubjectForm form,
            RedirectAttributes redirectAttributes) {
        try {
            SubjectRequestDto request = new SubjectRequestDto();
            request.setName(form.name());
            request.setCode(form.code());
            request.setDescription(form.description());
            request.setStandardId(form.standardId());
            request.setAcademicYearId(currentUserService.academicYearId());
            request.setActive(form.active());
            request.setElective(form.elective());
            if (form.id() == null) subjectService.create(request);
            else subjectService.update(form.id(), request);
            redirectAttributes.addFlashAttribute("successMessage", "Subject saved.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/subjects/manage";
    }

    @PostMapping("/subjects/manage/{id}/delete")
    public String deleteSubject(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        try {
            ApiResponseDto<?> result = subjectService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", result.message());
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/subjects/manage";
    }

    @PostMapping("/subjects/manage/copy")
    public String copySubjects(@Valid @ModelAttribute CopySubjectsForm form,
                               RedirectAttributes redirectAttributes) {
        try {
            SubjectCopyRequestDto request = new SubjectCopyRequestDto();
            request.setFromStandardId(form.fromStandardId());
            request.setToStandardId(form.toStandardId());
            var result = subjectService.copyToStandard(request);
            redirectAttributes.addFlashAttribute("successMessage", result.message());
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/" + ("classes".equals(form.returnTo()) ? "classes" : "subjects/manage");
    }

    @PostMapping("/subjects/manage/assign")
    public String assignTeacher(
            @Valid @ModelAttribute AssignTeacherForm form,
            RedirectAttributes redirectAttributes) {
        try {
            Integer organizationId = currentUserService.organizationId();
            standardService.requireInOrganization(form.standardId(), organizationId);
            var subject = subjectService.requireInOrganization(form.subjectId(), organizationId);
            if (subject.getStandard() == null || !form.standardId().equals(subject.getStandard().getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Subject does not belong to the selected class");
            }
            TeacherStandardSubjectRequestDto request = new TeacherStandardSubjectRequestDto();
            request.setUserId(form.userId());
            request.setStandardId(form.standardId());
            request.setSubjectId(form.subjectId());
            request.setType("SUBJECT_TEACHER");
            request.setClassTeacher(false);
            assignmentService.create(request);
            redirectAttributes.addFlashAttribute("successMessage", "Teacher assigned to subject.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/subjects/manage";
    }

    @PostMapping("/subjects/manage/assignments/{id}/delete")
    @RequiresPermission("DELETE_TEACHER_ASSIGNMENT")
    public String removeTeacherAssignment(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer standardId,
            @RequestParam Integer subjectId,
            RedirectAttributes redirectAttributes) {
        try {
            Integer organizationId = currentUserService.organizationId();
            if (standardId != null) standardService.requireInOrganization(standardId, organizationId);
            subjectService.requireInOrganization(subjectId, organizationId);
            TeacherStandardSubjectResponseDto assignment = assignmentService.getById(id).data();
            if (!java.util.Objects.equals(standardId, assignment.standardId())
                    || (assignment.subjectId() != null && !subjectId.equals(assignment.subjectId()))) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher assignment not found");
            }
            assignmentService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", "Teacher removed from the subject.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return standardId == null ? "redirect:/subjects/manage"
                : "redirect:/subjects/manage?classId=" + standardId;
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

    public record SubjectForm(Integer id, Integer standardId, @NotBlank String name, String code, String description, Boolean active, Boolean elective) {}
    public record CopySubjectsForm(@NotNull Integer fromStandardId, @NotNull Integer toStandardId, String returnTo) {}
    public record AssignTeacherForm(@NotNull Integer userId, @NotNull Integer standardId, @NotNull Integer subjectId) {}
}
