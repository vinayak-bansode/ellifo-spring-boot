package com.ellifo.backend.service;

import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OrganizationDataService {
    private final UserRepository users;
    private final SubjectRepository subjects;
    private final StudentRepository students;
    private final AcademicYearRepository academicYears;
    private final TeacherStandardSubjectRepository assignments;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> users(Integer orgId) {
        return users.findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(
                orgId, List.of("PARENT", "STUDENT")).stream().map(user -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", user.getId()); data.put("first_name", user.getFirstName());
            data.put("last_name", user.getLastName()); data.put("email", user.getEmail());
            data.put("phone", user.getPhone()); data.put("role", user.getRole());
            data.put("permissions", user.getPermissions()); data.put("organization_id", orgId);
            data.put("is_active", user.isActive()); data.put("createdAt", user.getCreatedAt());
            return data;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> subjects(Integer orgId) {
        return subjects.findAllByOrganization_Id(orgId).stream().map(subject -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", subject.getId()); data.put("organization_id", orgId);
            data.put("standard_id", subject.getStandard() == null ? null : subject.getStandard().getId());
            data.put("academic_year_id", subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId());
            data.put("name", subject.getName()); data.put("code", subject.getCode());
            data.put("description", subject.getDescription()); data.put("is_active", subject.isActive());
            data.put("is_elective", subject.isElective()); return data;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> students(Integer orgId) {
        return students.findAllByOrganization_Id(orgId).stream().map(student -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", student.getId()); data.put("first_name", student.getFirstName());
            data.put("middle_name", student.getMiddleName()); data.put("last_name", student.getLastName());
            data.put("email", student.getEmail()); data.put("phone", student.getPhone());
            data.put("date_of_birth", student.getDateOfBirth()); data.put("gender", student.getGender());
            data.put("class_name", student.getClassName()); data.put("section", student.getSection());
            data.put("stream", student.getStream()); data.put("admission_date", student.getAdmissionDate());
            data.put("organization_id", orgId); data.put("status", student.getStatus());
            data.put("is_active", student.getActive()); return data;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> academicYears(Integer orgId) {
        return academicYears.findAllByOrganization_Id(orgId).stream().map(year -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", year.getId()); data.put("organization_id", orgId); data.put("name", year.getName());
            data.put("start_date", year.getStartDate()); data.put("end_date", year.getEndDate());
            data.put("is_current", year.isCurrent()); data.put("status", year.getStatus().name());
            data.put("is_active", year.isActive());
            data.put("created_by", year.getCreatedBy() == null ? null : year.getCreatedBy().getId());
            data.put("extra_data", year.getExtraData()); data.put("createdAt", year.getCreatedAt());
            data.put("updatedAt", year.getUpdatedAt()); return data;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> teacherAssignments(Integer orgId) {
        return assignments.findAllByOrganization_Id(orgId).stream().map(assignment -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", assignment.getId()); data.put("user_id", assignment.getUser().getId());
            data.put("organization_id", orgId); data.put("type", assignment.getType());
            data.put("academic_year_id", assignment.getAcademicYear() == null ? null : assignment.getAcademicYear().getId());
            data.put("standard_id", assignment.getStandard() == null ? null : assignment.getStandard().getId());
            data.put("subject_id", assignment.getSubject() == null ? null : assignment.getSubject().getId());
            data.put("class_teacher", assignment.isClassTeacher());
            data.put("teacher_name", assignment.getUser().getFirstName() + " " + assignment.getUser().getLastName());
            data.put("teacher_email", assignment.getUser().getEmail());
            data.put("created_at", assignment.getCreatedAt());
            data.put("updated_at", assignment.getUpdatedAt());
            if (assignment.getStandard() != null) {
                Map<String, Object> standard = new LinkedHashMap<>();
                standard.put("id", assignment.getStandard().getId());
                standard.put("class_name", assignment.getStandard().getClassName());
                standard.put("section", assignment.getStandard().getSection());
                standard.put("stream", assignment.getStandard().getStream());
                standard.put("room_name", assignment.getStandard().getRoomName());
                data.put("Standard", standard);
            }
            if (assignment.getSubject() != null) {
                Map<String, Object> subject = new LinkedHashMap<>();
                subject.put("id", assignment.getSubject().getId());
                subject.put("name", assignment.getSubject().getName());
                subject.put("code", assignment.getSubject().getCode());
                subject.put("is_elective", assignment.getSubject().isElective());
                data.put("Subject", subject);
            }
            return data;
        }).toList();
    }
}
