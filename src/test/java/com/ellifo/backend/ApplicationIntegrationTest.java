package com.ellifo.backend;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.entity.GeneratedDocument;
import com.ellifo.backend.constants.GeneratedDocumentStatus;
import com.ellifo.backend.entity.RefreshToken;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.AcademicPlanner;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Timetable;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.Attendance;
import com.ellifo.backend.entity.SubjectAttendance;
import com.ellifo.backend.entity.Homework;
import com.ellifo.backend.entity.HomeworkSubmission;
import com.ellifo.backend.entity.Admission;
import com.ellifo.backend.entity.Syllabus;
import com.ellifo.backend.entity.SyllabusMapping;
import com.ellifo.backend.entity.SyllabusContentReference;
import com.ellifo.backend.entity.SyllabusItem;
import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.entity.LessonPlan;
import com.ellifo.backend.entity.LessonPlanItem;
import com.ellifo.backend.constants.TimetableDay;
import com.ellifo.backend.constants.AcademicPlannerStatus;
import com.ellifo.backend.constants.AcademicPlannerType;
import com.ellifo.backend.constants.TimetablePeriodType;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.AcademicPlannerRepository;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.RefreshTokenRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.TimetableRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.TeacherRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.HomeworkRepository;
import com.ellifo.backend.repository.HomeworkSubmissionRepository;
import com.ellifo.backend.repository.AdmissionRepository;
import com.ellifo.backend.repository.SyllabusRepository;
import com.ellifo.backend.repository.SyllabusMappingRepository;
import com.ellifo.backend.repository.SyllabusContentReferenceRepository;
import com.ellifo.backend.repository.SyllabusItemRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.FeeStructureRepository;
import com.ellifo.backend.repository.StudentFeeRepository;
import com.ellifo.backend.repository.ExamRepository;
import com.ellifo.backend.repository.OnlineTestRepository;
import com.ellifo.backend.repository.OnlineTestQuestionRepository;
import com.ellifo.backend.repository.OnlineTestOptionRepository;
import com.ellifo.backend.repository.TeacherLeaveRepository;
import com.ellifo.backend.repository.VehicleRepository;
import com.ellifo.backend.repository.TransportRouteRepository;
import com.ellifo.backend.repository.RouteStopRepository;
import com.ellifo.backend.repository.StudentTransportRepository;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.SubjectAttendanceRepository;
import com.ellifo.backend.repository.LessonPlanRepository;
import com.ellifo.backend.repository.LessonPlanItemRepository;
import com.ellifo.backend.repository.SkillRepository;
import com.ellifo.backend.repository.SkillResultRepository;
import com.ellifo.backend.repository.FeePaymentRepository;
import com.ellifo.backend.service.FeeReceiptService;
import com.ellifo.backend.repository.UserRepository;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.lesson-plan-upload-dir=target/test-uploads/lesson-plans",
                "app.pdf-upload-dir=target/test-uploads/pdf",
                "app.family-upload-dir=target/test-uploads/family"})
@ActiveProfiles("test")
class ApplicationIntegrationTest {
    @Autowired TestRestTemplate http;
    @Autowired UserRepository users;
    @Autowired OrganizationRepository organizations;
    @Autowired OrganizationConfigurationRepository configurations;
    @Autowired AcademicYearRepository academicYears;
    @Autowired AcademicPlannerRepository academicPlanners;
    @Autowired StandardRepository standards;
    @Autowired TimetableRepository timetables;
    @Autowired TeacherStandardSubjectRepository teacherAssignments;
    @Autowired TeacherRepository teacherProfiles;
    @Autowired SubjectRepository subjects;
    @Autowired HomeworkRepository homeworks;
    @Autowired HomeworkSubmissionRepository homeworkSubmissions;
    @Autowired AdmissionRepository admissions;
    @Autowired SyllabusRepository syllabi;
    @Autowired SyllabusMappingRepository syllabusMappings;
    @Autowired SyllabusContentReferenceRepository syllabusReferences;
    @Autowired SyllabusItemRepository syllabusItems;
    @Autowired StudentRepository students;
    @Autowired StudentStandardRepository studentStandards;
    @Autowired FeeStructureRepository feeStructures;
    @Autowired StudentFeeRepository studentFees;
    @Autowired ExamRepository exams;
    @Autowired OnlineTestRepository onlineTests;
    @Autowired OnlineTestQuestionRepository onlineTestQuestions;
    @Autowired OnlineTestOptionRepository onlineTestOptions;
    @Autowired TeacherLeaveRepository teacherLeaves;
    @Autowired VehicleRepository transportVehicles;
    @Autowired TransportRouteRepository transportRoutes;
    @Autowired RouteStopRepository routeStops;
    @Autowired StudentTransportRepository transportAssignments;
    @Autowired AttendanceRepository attendanceRows;
    @Autowired SubjectAttendanceRepository subjectAttendanceRows;
    @Autowired LessonPlanRepository lessonPlans;
    @Autowired LessonPlanItemRepository lessonPlanItems;
    @Autowired SkillRepository skills;
    @Autowired SkillResultRepository skillResults;
    @Autowired FeePaymentRepository feePayments;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired com.ellifo.backend.repository.GeneratedDocumentRepository generatedDocuments;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired EmailComponent emailComponent;
    @Autowired PdfComponent pdfComponent;
    @MockitoBean JavaMailSender mailSender;
    @MockitoBean FeeReceiptService feeReceiptService;

    private static final String PASSWORD = "example-test-password";
    private User user;
    private Organization organization;

    @BeforeEach
    void setUp() {
        organization = new Organization();
        organization.setName("Example School");
        organization.setFeatures(Map.of("study_material", false, "ibdp_planner", true));
        organization.setExtraData(Map.of("custom", 42));
        organization = organizations.saveAndFlush(organization);

        user = new User();
        user.setFirstName("Demo");
        user.setLastName("Admin");
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPassword(encoder.encode(PASSWORD));
        user.setOrganization(organization);
        user.setPermissions(List.of("STUDY_MATERIAL_READ"));
        user.setNotificationPreferences(Map.of("push_enabled", true));
        user = users.saveAndFlush(user);
    }

    @Test
    void healthIsPublicAndProfileRequiresToken() {
        ResponseEntity<String> health = http.getForEntity("/auth/health", String.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getBody()).contains("UP");
        assertThat(http.getForEntity("/users/me", String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void corsMatchesFlutterWebAndLocalDevelopmentOrigins() {
        ResponseEntity<String> production = corsPreflight("https://app.ellifo.com");
        assertThat(production.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(production.getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("https://app.ellifo.com");
        assertThat(production.getHeaders().getAccessControlAllowMethods())
                .contains(HttpMethod.POST);
        assertThat(production.getHeaders().getAccessControlAllowHeaders())
                .contains("authorization", "content-type");

        ResponseEntity<String> local = corsPreflight("http://localhost:4444");
        assertThat(local.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(local.getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("http://localhost:4444");

        ResponseEntity<String> defaultPortLocal = corsPreflight("http://localhost");
        assertThat(defaultPortLocal.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(defaultPortLocal.getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("http://localhost");

        ResponseEntity<String> localSchool = corsPreflight("http://demo-school.localhost");
        assertThat(localSchool.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(localSchool.getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("http://demo-school.localhost");

        ResponseEntity<String> unrelated = corsPreflight("https://unrelated.example");
        assertThat(unrelated.getHeaders().getAccessControlAllowOrigin()).isNull();
    }

    @Test
    void lessonPlanFlutterListHonorsAcademicYearAndTimetableFiltersAndPaginationShape() {
        TimetableFixture fixture = createTimetableFixture();
        user.setPermissions(List.of("VIEW_LESSON_PLAN"));
        user = users.saveAndFlush(user);
        Timetable linked = saveTimetable(fixture, LocalTime.of(9, 0), LocalTime.of(9, 45), TimetablePeriodType.LECTURE);
        LessonPlan matching = new LessonPlan();
        matching.setOrganizationId(organization.getId());
        matching.setAcademicYearId(fixture.academicYear().getId());
        matching.setStandardId(fixture.standard().getId());
        matching.setTeacherId(user.getId());
        matching.setTimetableId(linked.getId());
        matching.setTitle("Flutter filter fixture");
        matching.setPlannedDate(LocalDate.of(2026, 2, 1));
        lessonPlans.saveAndFlush(matching);
        LessonPlan excluded = new LessonPlan();
        excluded.setOrganizationId(organization.getId());
        excluded.setAcademicYearId(fixture.academicYear().getId() + 1000);
        excluded.setStandardId(fixture.standard().getId());
        excluded.setTeacherId(user.getId());
        excluded.setTimetableId(linked.getId());
        excluded.setTitle("Other filter fixture");
        excluded.setPlannedDate(LocalDate.of(2026, 2, 2));
        lessonPlans.saveAndFlush(excluded);
        LessonPlan otherTimetable = new LessonPlan();
        otherTimetable.setOrganizationId(organization.getId());
        otherTimetable.setAcademicYearId(fixture.academicYear().getId());
        otherTimetable.setStandardId(fixture.standard().getId());
        otherTimetable.setTeacherId(user.getId());
        otherTimetable.setTitle("Other filter fixture");
        otherTimetable.setPlannedDate(LocalDate.of(2026, 2, 3));
        lessonPlans.saveAndFlush(otherTimetable);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange(
                "/lesson-plans?academic_year_id=" + fixture.academicYear().getId()
                        + "&timetable_id=" + linked.getId() + "&search=filter&page=1&limit=1",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map body = response.getBody();
        List<Map> data = (List<Map>) body.get("data");
        assertThat(data).hasSize(1);
        assertThat(((Number) data.get(0).get("id")).intValue()).isEqualTo(matching.getId());
        assertThat(((Number) ((Map) body.get("pagination")).get("total")).intValue()).isEqualTo(1);
        assertThat(((Map) data.get(0)).get("academic_year_id")).isEqualTo(fixture.academicYear().getId());
    }

    @Test
    void lessonPlanCoverageSummaryMatchesFlutterMappingSummaryContract() {
        TimetableFixture fixture = createTimetableFixture();
        user.setPermissions(List.of("VIEW_LESSON_PLAN", "ADD_LESSON_PLAN"));
        user = users.saveAndFlush(user);
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setStandard(fixture.standard());
        subject.setAcademicYear(fixture.academicYear());
        subject.setName("Fixture Science");
        subject = subjects.saveAndFlush(subject);
        Syllabus syllabus = new Syllabus();
        syllabus.setOrganizationId(organization.getId());
        syllabus.setTitle("Fixture syllabus");
        syllabus = syllabi.saveAndFlush(syllabus);
        SyllabusMapping mapping = new SyllabusMapping();
        mapping.setOrganizationId(organization.getId());
        mapping.setSyllabusId(syllabus.getId());
        mapping.setAcademicYearId(fixture.academicYear().getId());
        mapping.setStandardId(fixture.standard().getId());
        mapping.setSubjectId(subject.getId());
        mapping = syllabusMappings.saveAndFlush(mapping);
        SyllabusItem topic = new SyllabusItem();
        topic.setOrganizationId(organization.getId());
        topic.setSyllabusId(syllabus.getId());
        topic.setItemType("TOPIC");
        topic.setTitle("Covered topic");
        topic = syllabusItems.saveAndFlush(topic);
        SyllabusItem chapter = new SyllabusItem();
        chapter.setOrganizationId(organization.getId());
        chapter.setSyllabusId(syllabus.getId());
        chapter.setItemType("CHAPTER");
        chapter.setTitle("Uncovered chapter");
        syllabusItems.saveAndFlush(chapter);
        LessonPlan plan = new LessonPlan();
        plan.setOrganizationId(organization.getId());
        plan.setAcademicYearId(fixture.academicYear().getId());
        plan.setStandardId(fixture.standard().getId());
        plan.setSubjectId(subject.getId());
        plan.setTeacherId(user.getId());
        plan.setTitle("Coverage fixture");
        plan.setPlannedDate(LocalDate.of(2026, 3, 1));
        plan = lessonPlans.saveAndFlush(plan);
        LessonPlanItem item = new LessonPlanItem();
        item.setOrganizationId(organization.getId());
        item.setLessonPlanId(plan.getId());
        item.setSourceType(com.ellifo.backend.constants.LessonPlanSourceType.SYLLABUS);
        item.setSyllabusMappingId(mapping.getId());
        item.setSyllabusItemId(topic.getId());
        item.setTitle("Covered topic");
        item.setCoverageStatus(com.ellifo.backend.constants.LessonPlanCoverageStatus.FULLY_COVERED);
        lessonPlanItems.saveAndFlush(item);

        Map<String, Object> syllabusLessonItem = Map.of("source_type", "SYLLABUS",
                "syllabus_mapping_id", mapping.getId(), "syllabus_item_id", chapter.getId(),
                "item_type", "CHAPTER", "title", "Flutter chapter title");
        Map<String, Object> syllabusLessonPlan = Map.of("academic_year_id", fixture.academicYear().getId(),
                "standard_id", fixture.standard().getId(), "subject_id", subject.getId(),
                "title", "Syllabus lesson fixture", "planned_date", "2026-03-02",
                "items", List.of(syllabusLessonItem));
        HttpHeaders addHeaders = new HttpHeaders();
        addHeaders.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> syllabusCreated = http.exchange("/lesson-plans", HttpMethod.POST,
                new HttpEntity<>(syllabusLessonPlan, addHeaders), Map.class);
        assertThat(syllabusCreated.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map syllabusPlanData = (Map) syllabusCreated.getBody().get("data");
        assertThat(((List<Map>) syllabusPlanData.get("items")).get(0).get("title")).isEqualTo("Flutter chapter title");
        assertThat(syllabusReferences.findAllByOrganizationIdAndMappingId(organization.getId(), mapping.getId()))
                .anySatisfy(reference -> assertThat(reference.getReferrerId()).isEqualTo(syllabusPlanData.get("id")));

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange("/lesson-plans/coverage-summary?mapping_id=" + mapping.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map data = (Map) response.getBody().get("data");
        assertThat(((Map) data.get("mapping")).get("id")).isEqualTo(mapping.getId());
        Map summary = (Map) data.get("summary");
        assertThat(((Number) summary.get("total_syllabus_topics")).intValue()).isEqualTo(2);
        assertThat(((Number) summary.get("fully_covered_topics")).intValue()).isEqualTo(1);
        assertThat(((Number) summary.get("uncovered_topics")).intValue()).isEqualTo(1);
        assertThat(((Number) summary.get("coverage_percentage")).intValue()).isEqualTo(50);
    }

    @Test
    void lessonPlanFlutterCreateUpdatePublishCompletePersistsChildrenAndReturnsModelShape() {
        TimetableFixture fixture = createTimetableFixture();
        user.setPermissions(List.of("ADD_LESSON_PLAN", "VIEW_LESSON_PLAN", "EDIT_LESSON_PLAN", "DELETE_LESSON_PLAN", "PUBLISH_LESSON_PLAN"));
        user = users.saveAndFlush(user);
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        byte[] uploadBytes = "lesson plan attachment fixture".getBytes(StandardCharsets.UTF_8);
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders filePartHeaders = new HttpHeaders();
        filePartHeaders.setContentType(MediaType.TEXT_PLAIN);
        filePartHeaders.setContentDispositionFormData("file", "lesson-fixture.txt");
        multipart.add("file", new HttpEntity<>(uploadBytes, filePartHeaders));
        HttpHeaders uploadHeaders = new HttpHeaders();
        uploadHeaders.setBearerAuth(token);
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<Map> uploaded = http.exchange("/lesson-plans/attachments", HttpMethod.POST,
                new HttpEntity<>(multipart, uploadHeaders), Map.class);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map uploadData = (Map) uploaded.getBody().get("data");
        Map<String, Object> attachment = Map.of("attachment_type", "ATTACHMENT", "purpose", "ATTACHMENT",
                "title", "Fixture file", "file_key", uploadData.get("file_key"),
                "file_name", uploadData.get("file_name"), "file_type", uploadData.get("file_type"),
                "file_size", uploadData.get("file_size"), "visibility", "EVERYONE");
        Map<String, Object> privateAttachment = Map.of("attachment_type", "LINK", "purpose", "REFERENCE",
                "title", "Teacher only fixture", "url", "https://example.test/private", "visibility", "TEACHER_ONLY");
        Map<String, Object> item = Map.of("source_type", "CUSTOM", "item_type", "TOPIC",
                "title", "Fixture opening topic", "planned_minutes", 25, "sort_order", 0,
                "teacher_notes", "Private fixture note");
        Map<String, Object> note = Map.of("content", "Teacher preparation note", "visibility", "TEACHER_ONLY");
        Map<String, Object> createBody = Map.of("academic_year_id", fixture.academicYear().getId(),
                "standard_id", fixture.standard().getId(), "teacher_id", user.getId(), "title", "Flutter lesson fixture",
                "planned_date", "2026-04-10", "items", List.of(item), "notes", List.of(note),
                "attachments", List.of(attachment, privateAttachment));
        ResponseEntity<Map> created = http.exchange("/lesson-plans", HttpMethod.POST,
                new HttpEntity<>(createBody, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map createdPlan = (Map) created.getBody().get("data");
        int planId = ((Number) createdPlan.get("id")).intValue();
        assertThat(createdPlan.get("status")).isEqualTo("DRAFT");
        assertThat(createdPlan.get("concurrency_stamp")).isEqualTo(1);
        assertThat(createdPlan.get("academic_year_id")).isEqualTo(fixture.academicYear().getId());
        assertThat(((List<Map>) createdPlan.get("items"))).singleElement()
                .satisfies(row -> assertThat(row.get("title")).isEqualTo("Fixture opening topic"));
        assertThat(lessonPlans.findById(planId)).isPresent();
        assertThat(lessonPlanItems.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(organization.getId(), planId))
                .singleElement().satisfies(row -> assertThat(row.getTeacherNotes()).isEqualTo("Private fixture note"));
        int attachmentId = ((Number) ((List<Map>) createdPlan.get("attachments")).get(0).get("id")).intValue();
        ResponseEntity<byte[]> downloaded = http.exchange("/lesson-plans/" + planId + "/attachments/" + attachmentId + "/file",
                HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
        assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(downloaded.getBody()).containsExactly(uploadBytes);

        ResponseEntity<Map> updated = http.exchange("/lesson-plans/" + planId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "Updated Flutter lesson fixture"), headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map) updated.getBody().get("data")).get("title")).isEqualTo("Updated Flutter lesson fixture");
        assertThat(lessonPlans.findById(planId).orElseThrow().getTitle()).isEqualTo("Updated Flutter lesson fixture");

        int itemId = ((Number) ((List<Map>) ((Map) updated.getBody().get("data")).get("items")).get(0).get("id")).intValue();
        Instant coveredAt = Instant.parse("2026-04-10T10:15:00Z");
        ResponseEntity<Map> coverage = http.exchange("/lesson-plans/" + planId + "/items/" + itemId + "/coverage",
                HttpMethod.POST, new HttpEntity<>(Map.of("coverage_status", "PARTIALLY_COVERED",
                        "covered_minutes", 12, "coverage_notes", "Fixture progress note", "covered_at", coveredAt.toString()), headers), Map.class);
        assertThat(coverage.getStatusCode()).isEqualTo(HttpStatus.OK);
        LessonPlanItem persistedItem = lessonPlanItems.findById(itemId).orElseThrow();
        assertThat(persistedItem.getCoverageStatus()).isEqualTo(com.ellifo.backend.constants.LessonPlanCoverageStatus.PARTIALLY_COVERED);
        assertThat(persistedItem.getCoveredMinutes()).isEqualTo(12);
        assertThat(persistedItem.getCoveredAt()).isEqualTo(coveredAt);

        ResponseEntity<Map> published = http.exchange("/lesson-plans/" + planId + "/publish", HttpMethod.POST,
                new HttpEntity<>(headers), Map.class);
        assertThat(((Map) published.getBody().get("data")).get("status")).isEqualTo("PUBLISHED");
        assertThat(lessonPlans.findById(planId).orElseThrow().getPublishedAt()).isNotNull();
        ResponseEntity<Map> completed = http.exchange("/lesson-plans/" + planId + "/complete", HttpMethod.POST,
                new HttpEntity<>(headers), Map.class);
        assertThat(((Map) completed.getBody().get("data")).get("status")).isEqualTo("COMPLETED");
        assertThat(lessonPlans.findById(planId).orElseThrow().getCompletedAt()).isNotNull();

        Map<String, Object> deleteDraftBody = Map.of("academic_year_id", fixture.academicYear().getId(),
                "standard_id", fixture.standard().getId(), "title", "Draft delete fixture", "planned_date", "2026-04-11");
        ResponseEntity<Map> deleteDraft = http.exchange("/lesson-plans", HttpMethod.POST,
                new HttpEntity<>(deleteDraftBody, headers), Map.class);
        int deleteDraftId = ((Number) ((Map) deleteDraft.getBody().get("data")).get("id")).intValue();
        ResponseEntity<Map> deletedDraft = http.exchange("/lesson-plans/" + deleteDraftId, HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(deletedDraft.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(lessonPlans.findById(deleteDraftId)).isEmpty();

        user.setRole("STUDENT");
        user.setPermissions(List.of("VIEW_LESSON_PLAN"));
        users.saveAndFlush(user);
        HttpHeaders studentHeaders = new HttpHeaders();
        studentHeaders.setBearerAuth(login(user, PASSWORD).getBody().accessToken());
        ResponseEntity<Map> studentView = http.exchange("/lesson-plans/" + planId, HttpMethod.GET,
                new HttpEntity<>(studentHeaders), Map.class);
        Map studentPlan = (Map) studentView.getBody().get("data");
        assertThat((List<Map>) studentPlan.get("attachments")).singleElement()
                .satisfies(row -> assertThat(row.get("visibility")).isEqualTo("EVERYONE"));
        assertThat(((List<Map>) studentPlan.get("items")).get(0)).doesNotContainKey("teacher_notes");
        int privateAttachmentId = ((Number) ((List<Map>) createdPlan.get("attachments")).stream()
                .filter(row -> "TEACHER_ONLY".equals(row.get("visibility"))).findFirst().orElseThrow().get("id")).intValue();
        ResponseEntity<byte[]> privateDownload = http.exchange("/lesson-plans/" + planId + "/attachments/" + privateAttachmentId + "/file",
                HttpMethod.GET, new HttpEntity<>(studentHeaders), byte[].class);
        assertThat(privateDownload.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void flutterSkillAndResultCallsIncludingTrailingSlashListPersistAndReturnModelFields() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_SKILL", "EDIT_SKILL", "DELETE_SKILL"));
        user = users.saveAndFlush(user);
        Student student = createStudent("Skill Fixture", UUID.randomUUID() + "@example.com");
        addStudentToStandard(student, fixture);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        Map<String, Object> skillBody = Map.of("name", "Fixture participation", "type", "Numeric",
                "level", "Class", "standard_id", fixture.standard().getId(), "is_active", true,
                "is_published", true, "options", List.of());
        ResponseEntity<Map> createdSkill = http.exchange("/skills", HttpMethod.POST,
                new HttpEntity<>(skillBody, headers), Map.class);
        assertThat(createdSkill.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map skill = (Map) createdSkill.getBody().get("data");
        int skillId = ((Number) skill.get("id")).intValue();
        assertThat(skill.get("name")).isEqualTo("Fixture participation");
        assertThat(skills.findById(skillId)).isPresent();

        ResponseEntity<Map> recorded = http.exchange("/skill-results/record", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_id", student.getId(), "skill_id", skillId,
                        "term", "Term 1", "value", "4", "comment", "Fixture score",
                        "data", Map.of("rubric", "complete")), headers), Map.class);
        assertThat(recorded.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map result = (Map) recorded.getBody().get("data");
        assertThat(result.get("value")).isEqualTo("4");
        assertThat(skillResults.findAllByOrganizationId(organization.getId())).singleElement()
                .satisfies(row -> assertThat(row.getComment()).isEqualTo("Fixture score"));

        ResponseEntity<Map> list = http.exchange("/skill-results/?skill_id=" + skillId,
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) list.getBody().get("data")).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("student_id", student.getId())
                        .containsEntry("skill_id", skillId).containsEntry("value", "4"));
    }

    @Test
    void flutterEnquiryAndAdmissionFormConfigurationWritesAreReturnedAndPersisted() {
        user.setPermissions(List.of("VIEW_ENQUIRY", "MANAGE_ENQUIRY", "VIEW_ADMISSION", "MANAGE_ADMISSION"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        List<Map<String, Object>> fields = List.of(
                Map.of("name", "first_name", "label", "Given name", "type", "text", "required", true,
                        "enabled", true, "order", 1),
                Map.of("name", "last_name", "label", "Family name", "type", "text", "required", true,
                        "enabled", true, "order", 2),
                Map.of("name", "phone", "label", "Contact phone", "type", "tel", "required", true,
                        "enabled", true, "order", 3),
                Map.of("name", "fixture_note", "label", "Fixture note", "type", "textarea", "required", false,
                        "enabled", true, "order", 4));
        for (String path : List.of("/enquiries/form-config", "/admissions/form-config")) {
            ResponseEntity<Map> saved = http.exchange(path, HttpMethod.PUT,
                    new HttpEntity<>(Map.of("fields", fields), headers), Map.class);
            assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(((List<Map>) saved.getBody().get("data"))).extracting(row -> row.get("name"))
                    .containsExactly("first_name", "last_name", "phone", "fixture_note");
            ResponseEntity<Map> fetched = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
            assertThat(((List<Map>) fetched.getBody().get("data")).get(3))
                    .containsEntry("name", "fixture_note").containsEntry("enabled", true);
        }
        assertThat(configurations.findByOrganization_IdAndConfigType(organization.getId(), "enquiry_form_config"))
                .isPresent();
        assertThat(configurations.findByOrganization_IdAndConfigType(organization.getId(), "admission_form_config"))
                .isPresent();
    }

    private ResponseEntity<String> corsPreflight(String origin) {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin(origin);
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type");
        return http.exchange(
                "/auth/health",
                HttpMethod.OPTIONS,
                new HttpEntity<>(headers),
                String.class);
    }

    @Test
    void validLoginReturnsJwtAndProtectedProfileWithoutSecrets() {
        ResponseEntity<LoginResponse> response = login(PASSWORD);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        LoginResponse token = response.getBody();
        assertThat(token).isNotNull();
        assertThat(token.accessToken()).isNotBlank();
        assertThat(token.refreshToken()).isNotBlank();
        ResponseEntity<UserProfileResponse> profile = getProfile(token.accessToken(), UserProfileResponse.class);
        assertThat(profile.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(profile.getBody().id()).isEqualTo(user.getId());
        assertThat(profile.getBody().organizationName()).isEqualTo("Example School");
        String raw = getProfile(token.accessToken(), String.class).getBody();
        assertThat(raw).doesNotContain("\"password\"", "fcmToken", "digitalSignature", "publicToken");
        assertThat(users.findById(user.getId()).orElseThrow().getLastLogin()).isNotNull();
    }

    @Test
    void wrongPasswordAndMalformedInputAreRejected() {
        assertThat(login("wrong-password").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(http.postForEntity("/auth/login", new LoginRequest("bad-email", "", null), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void refreshAcceptsFlutterBodyAndKeepsItsRefreshTokenUsable() throws Exception {
        String refreshToken = login(PASSWORD).getBody().refreshToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String bareStringBody = objectMapper.writeValueAsString(refreshToken);

        ResponseEntity<LoginResponse> rawRefresh = http.exchange(
                "/auth/refresh-token", HttpMethod.POST,
                new HttpEntity<>(bareStringBody, headers), LoginResponse.class);
        assertThat(rawRefresh.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rawRefresh.getBody().accessToken()).isNotBlank();
        assertThat(rawRefresh.getBody().refreshToken()).isEqualTo(refreshToken);

        ResponseEntity<LoginResponse> objectRefresh = http.postForEntity(
                "/auth/refresh-token", Map.of("refresh_token", refreshToken), LoginResponse.class);
        assertThat(objectRefresh.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(jwtDecoder.decode(objectRefresh.getBody().accessToken()).getSubject())
                .isEqualTo(user.getId().toString());
        assertThat(refreshTokens.findByTokenAndRevokedFalse(refreshToken)).isPresent();
    }

    @Test
    void mobileAccessAndRefreshTokensBothLastOneYear() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Client-Platform", "mobile");
        ResponseEntity<LoginResponse> response = http.exchange(
                "/auth/login",
                HttpMethod.POST,
                new HttpEntity<>(new LoginRequest(user.getEmail(), PASSWORD, organization.getId()), headers),
                LoginResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        LoginResponse login = response.getBody();
        assertThat(jwtDecoder.decode(login.accessToken()).getExpiresAt())
                .isAfter(java.time.Instant.now().plus(java.time.Duration.ofDays(364)));
        RefreshToken refreshToken = refreshTokens
                .findByTokenAndRevokedFalse(login.refreshToken()).orElseThrow();
        assertThat(refreshToken.getExpiresAt())
                .isAfter(java.time.Instant.now().plus(java.time.Duration.ofDays(364)));
    }

    @Test
    void temporaryPasswordTokenAllowsOnlyPasswordChangeAndFcmRegistration() throws Exception {
        user.setMustChangePassword(true);
        users.saveAndFlush(user);
        LoginResponse login = login(PASSWORD).getBody();
        assertThat(login.user()).containsEntry("must_change_password", true);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login.accessToken());
        ResponseEntity<Map> blocked = http.exchange(
                "/users/me", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(blocked.getBody()).containsEntry("code", "PASSWORD_CHANGE_REQUIRED");

        ResponseEntity<Map> changed = http.exchange(
                "/auth/change-password",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "current_password", PASSWORD,
                        "new_password", "new-example-test-password"), headers),
                Map.class);
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(changed.getBody()).containsEntry("success", true);
        assertThat(users.findById(user.getId()).orElseThrow().isMustChangePassword()).isFalse();
    }

    @Test
    void timetableBulkPreservesFailureDetailsAndDoesNotPersistRejectedUpdates() {
        TimetableFixture fixture = createTimetableFixture();
        Timetable first = saveTimetable(fixture, LocalTime.of(9, 0), LocalTime.of(10, 0),
                TimetablePeriodType.LECTURE);
        saveTimetable(fixture, LocalTime.of(10, 0), LocalTime.of(11, 0),
                TimetablePeriodType.LECTURE);
        String token = login(PASSWORD).getBody().accessToken();

        Map<String, Object> attemptedUpdate = Map.of(
                "id", first.getId(),
                "day_of_week", "MONDAY",
                "start_time", "10:30",
                "end_time", "11:30",
                "type", "LECTURE");
        ResponseEntity<Map> response = postTimetableBulk(
                token, fixture.standard().getId(), List.of(attemptedUpdate));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("success", true).containsEntry("count", 0);
        List<Map<String, Object>> failures = (List<Map<String, Object>>) response.getBody().get("failed");
        assertThat(failures).hasSize(1);
        assertThat(failures.get(0))
                .containsEntry("index", 0)
                .containsEntry("day_of_week", "MONDAY");
        assertThat(timetables.findScoped(first.getId(), organization.getId()).orElseThrow().getStartTime())
                .isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void timetableBreaksDoNotReserveClassTimeInBulkOrSingleEntryChecks() {
        TimetableFixture fixture = createTimetableFixture();
        saveTimetable(fixture, LocalTime.of(9, 0), LocalTime.of(10, 0), TimetablePeriodType.BREAK);
        String token = login(PASSWORD).getBody().accessToken();

        Map<String, Object> lecture = Map.of(
                "standard_id", fixture.standard().getId(),
                "day_of_week", "MONDAY",
                "start_time", "09:30",
                "end_time", "10:30",
                "type", "LECTURE");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<Map> lectureResponse = http.exchange(
                "/timetables/upsert",
                HttpMethod.POST,
                new HttpEntity<>(lecture, headers),
                Map.class);
        assertThat(lectureResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(lectureResponse.getBody()).containsEntry("success", true);

        Map<String, Object> breakEntry = Map.of(
                "day_of_week", "MONDAY",
                "start_time", "09:30",
                "end_time", "10:30",
                "type", "BREAK");
        ResponseEntity<Map> breakResponse = postTimetableBulk(
                token, fixture.standard().getId(), List.of(breakEntry));
        assertThat(breakResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(breakResponse.getBody()).containsEntry("count", 1);
    }

    @Test
    void timetableWritesRejectConfiguredWeekOffDays() {
        TimetableFixture fixture = createTimetableFixture();
        OrganizationConfiguration config = new OrganizationConfiguration();
        config.setOrganization(organization);
        config.setConfigType("weekday_config");
        config.setConfigData(Map.of("week_off_days", List.of("MONDAY")));
        config.setActive(true);
        configurations.saveAndFlush(config);
        String token = login(PASSWORD).getBody().accessToken();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<Map> response = http.exchange(
                "/timetables/upsert",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "standard_id", fixture.standard().getId(),
                        "day_of_week", "MONDAY",
                        "start_time", "09:00",
                        "end_time", "10:00",
                        "type", "LECTURE"), headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("success", false);
        assertThat(timetables.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), fixture.academicYear().getId())).isEmpty();
    }

    @Test
    void cloneAcademicYearAcceptsFlutterLiteralPathAndReturnsCreatedResponse() {
        createTimetableFixture();
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> response = http.exchange(
                "/academic-years/:id/clone-next",
                HttpMethod.POST,
                new HttpEntity<>(headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).containsEntry("success", true);
        Map<String, Object> cloned = (Map<String, Object>) response.getBody().get("data");
        assertThat(cloned)
                .containsEntry("name", "2026-2027")
                .containsEntry("is_current", false);
        assertThat(academicYears.existsByOrganization_IdAndName(
                organization.getId(), "2026-2027")).isTrue();
    }

    @Test
    void homeworkCreateReturnsFlutterHomeworkAliasAndPersistsTheFullResponse() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Mathematics");
        subject = subjects.saveAndFlush(subject);
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> response = http.exchange(
                "/homework/",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "standard_id", fixture.standard().getId(),
                        "subject_id", subject.getId(),
                        "title", "Fractions practice",
                        "description", "Complete the assigned exercises",
                        "due_date", "2026-04-12",
                        "total_marks", 20,
                        "submission_type", "HARD_SUBMISSION"), headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).containsEntry("success", true);
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        Map<String, Object> flutterHomework =
                (Map<String, Object>) response.getBody().get("homework");
        assertThat(data)
                .containsEntry("title", "Fractions practice")
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("subject_id", subject.getId())
                .containsEntry("due_date", "2026-04-12T23:59:00");
        assertThat(flutterHomework).containsAllEntriesOf(data);
        assertThat(homeworks.findByIdAndOrganizationId(
                ((Number) data.get("id")).intValue(), organization.getId())).isPresent();
    }

    @Test
    void homeworkClassScopedCreateRequiresAssignmentAndPersistsWhenAssigned() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Science");
        subject = subjects.saveAndFlush(subject);
        User teacher = createTeacher(List.of(
                "ADD_HOMEWORK_CLASS_SCOPE", "VIEW_STANDARD_STANDARD_LEVEL"));
        String token = login(teacher, PASSWORD).getBody().accessToken();
        Map<String, Object> payload = Map.of(
                "standard_id", fixture.standard().getId(),
                "subject_id", subject.getId(),
                "title", "Scoped assignment",
                "due_date", "2026-05-01",
                "submission_type", "HARD_SUBMISSION");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> denied = http.postForEntity(
                "/homework/", new HttpEntity<>(payload, headers), Map.class);
        assertThat(denied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(homeworks.findAllByOrganizationIdAndAcademicYearId(
                organization.getId(), fixture.academicYear().getId())).isEmpty();

        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(organization);
        assignment.setAcademicYear(fixture.academicYear());
        assignment.setStandard(fixture.standard());
        assignment.setType("CLASS_TEACHER");
        assignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(assignment);

        ResponseEntity<Map> allowed = http.postForEntity(
                "/homework/", new HttpEntity<>(payload, headers), Map.class);
        assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> data = (Map<String, Object>) allowed.getBody().get("data");
        assertThat(data).containsEntry("title", "Scoped assignment")
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("subject_id", subject.getId());
        assertThat(homeworks.findAllByOrganizationIdAndAcademicYearId(
                organization.getId(), fixture.academicYear().getId())).hasSize(1);
    }

    @Test
    void homeworkUpdateConflictsAfterStudentSubmissionAndPreservesStoredDetails() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("History");
        subject = subjects.saveAndFlush(subject);
        Homework homework = new Homework();
        homework.setOrganizationId(organization.getId());
        homework.setAcademicYearId(fixture.academicYear().getId());
        homework.setStandardId(fixture.standard().getId());
        homework.setSubjectId(subject.getId());
        homework.setTeacherId(user.getId());
        homework.setTitle("Original details");
        homework.setDueDate(java.time.LocalDateTime.of(2026, 5, 10, 23, 59));
        homework = homeworks.saveAndFlush(homework);
        Student student = createStudent("Submitted", "submitted@example.com");
        HomeworkSubmission submission = new HomeworkSubmission();
        submission.setHomeworkId(homework.getId());
        submission.setStudentId(student.getId());
        homeworkSubmissions.saveAndFlush(submission);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> response = http.exchange(
                "/homework/" + homework.getId(),
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "Changed details"), headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(homeworks.findByIdAndOrganizationId(homework.getId(), organization.getId()))
                .get().extracting(Homework::getTitle).isEqualTo("Original details");
    }

    @Test
    void admissionFlutterSearchMatchesApplicantNameOrPhone() {
        Admission admission = new Admission();
        admission.setOrganizationId(organization.getId());
        admission.setFirstName("Maya");
        admission.setLastName("Shah");
        admission.setPhone("5551234567");
        admission.setClassApplied("Grade 4");
        admissions.saveAndFlush(admission);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> byName = http.exchange(
                "/admissions?name=Maya&phone=Maya&limit=25&offset=0",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        ResponseEntity<Map> byPhone = http.exchange(
                "/admissions?name=5551234567&phone=5551234567&limit=25&offset=0",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(byName.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(byPhone.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) byName.getBody().get("data")).hasSize(1);
        assertThat((List<?>) byPhone.getBody().get("data")).hasSize(1);
        assertThat(byName.getBody()).containsEntry("total", 1);
        assertThat(byPhone.getBody()).containsEntry("total", 1);

        ResponseEntity<Map> created = http.postForEntity(
                "/admissions",
                new HttpEntity<>(Map.of(
                        "first_name", "Aarav", "last_name", "Patel", "phone", "5557654321"), headers),
                Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> createdData = (Map<String, Object>) created.getBody().get("data");
        assertThat(createdData).containsEntry("first_name", "Aarav")
                .containsEntry("last_name", "Patel").containsEntry("phone", "5557654321");
        assertThat(admissions.findByIdAndOrganizationId(
                ((Number) createdData.get("id")).intValue(), organization.getId())).isPresent();
    }

    @Test
    void syllabusMappingRetirementRequiresFlutterConfirmationWhenLessonPlansReferenceIt() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("English");
        subject = subjects.saveAndFlush(subject);
        Syllabus syllabus = new Syllabus();
        syllabus.setOrganizationId(organization.getId());
        syllabus.setTitle("English syllabus");
        syllabus.setClassName("Grade 2");
        syllabus.setSubjectName("English");
        syllabus = syllabi.saveAndFlush(syllabus);
        SyllabusMapping mapping = new SyllabusMapping();
        mapping.setOrganizationId(organization.getId());
        mapping.setSyllabusId(syllabus.getId());
        mapping.setAcademicYearId(fixture.academicYear().getId());
        mapping.setStandardId(fixture.standard().getId());
        mapping.setSubjectId(subject.getId());
        mapping = syllabusMappings.saveAndFlush(mapping);
        SyllabusContentReference reference = new SyllabusContentReference();
        reference.setOrganizationId(organization.getId());
        reference.setMappingId(mapping.getId());
        reference.setReferrerType("LESSON_PLAN_ITEM");
        reference.setReferrerId(77);
        reference.setHistorical(false);
        syllabusReferences.saveAndFlush(reference);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> confirmationRequired = http.exchange(
                "/syllabi/mappings/" + mapping.getId() + "/retire",
                HttpMethod.POST, new HttpEntity<>(headers), Map.class);

        assertThat(confirmationRequired.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(confirmationRequired.getBody()).containsEntry("code", "CONFIRMATION_REQUIRED");
        assertThat((Map<String, Object>) confirmationRequired.getBody().get("data"))
                .containsEntry("reference_count", 1);
        assertThat(syllabusMappings.findById(mapping.getId()).orElseThrow().getStatus())
                .isEqualTo("ACTIVE");

        ResponseEntity<Map> retired = http.exchange(
                "/syllabi/mappings/" + mapping.getId() + "/retire?confirm=true",
                HttpMethod.POST, new HttpEntity<>(headers), Map.class);

        assertThat(retired.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> data = (Map<String, Object>) retired.getBody().get("data");
        assertThat(data).containsEntry("status", "RETIRED").containsEntry("reference_count", 1);
        assertThat(syllabusMappings.findById(mapping.getId()).orElseThrow().getStatus())
                .isEqualTo("RETIRED");
    }

    @Test
    void syllabusItemUpdateReturnsFlutterShapeAndRejectsStaleConcurrencyStamp() {
        Syllabus syllabus = new Syllabus();
        syllabus.setOrganizationId(organization.getId());
        syllabus.setTitle("Science syllabus");
        syllabus = syllabi.saveAndFlush(syllabus);
        SyllabusItem item = new SyllabusItem();
        item.setOrganizationId(organization.getId());
        item.setSyllabusId(syllabus.getId());
        item.setItemType("CHAPTER");
        item.setTitle("First version");
        item.setSortOrder(0);
        item = syllabusItems.saveAndFlush(item);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> updated = http.exchange(
                "/syllabi/" + syllabus.getId() + "/items/" + item.getId(),
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "Latest version", "concurrency_stamp", 0), headers),
                Map.class);

        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> updateData = (Map<String, Object>) updated.getBody().get("data");
        assertThat(updateData).containsEntry("strategy", "IN_PLACE").containsEntry("isolated", false);
        assertThat((Map<String, Object>) updateData.get("item"))
                .containsEntry("title", "Latest version").containsEntry("concurrency_stamp", 1);

        ResponseEntity<Map> stale = http.exchange(
                "/syllabi/" + syllabus.getId() + "/items/" + item.getId(),
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "Stale overwrite", "concurrency_stamp", 0), headers),
                Map.class);

        assertThat(stale.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(stale.getBody()).containsEntry("code", "STALE");
        assertThat(syllabusItems.findById(item.getId()).orElseThrow().getTitle())
                .isEqualTo("Latest version");
    }

    @Test
    void syllabusMappingEditCopiesTheItemForOneClassWithoutChangingLibraryOrOtherMappings() {
        TimetableFixture fixture = createTimetableFixture();
        Standard otherStandard = new Standard();
        otherStandard.setOrganization(organization);
        otherStandard.setAcademicYear(fixture.academicYear());
        otherStandard.setClassName("Other");
        otherStandard.setSection("B");
        otherStandard = standards.saveAndFlush(otherStandard);
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Fixture subject");
        subject = subjects.saveAndFlush(subject);
        Syllabus syllabus = new Syllabus();
        syllabus.setOrganizationId(organization.getId());
        syllabus.setTitle("Shared syllabus");
        syllabus = syllabi.saveAndFlush(syllabus);
        SyllabusItem item = new SyllabusItem();
        item.setOrganizationId(organization.getId());
        item.setSyllabusId(syllabus.getId());
        item.setItemType("CHAPTER");
        item.setTitle("Shared chapter");
        item.setSortOrder(0);
        item = syllabusItems.saveAndFlush(item);
        SyllabusMapping first = new SyllabusMapping();
        first.setOrganizationId(organization.getId());
        first.setSyllabusId(syllabus.getId());
        first.setAcademicYearId(fixture.academicYear().getId());
        first.setStandardId(fixture.standard().getId());
        first.setSubjectId(subject.getId());
        first = syllabusMappings.saveAndFlush(first);
        SyllabusMapping second = new SyllabusMapping();
        second.setOrganizationId(organization.getId());
        second.setSyllabusId(syllabus.getId());
        second.setAcademicYearId(fixture.academicYear().getId());
        second.setStandardId(otherStandard.getId());
        second.setSubjectId(subject.getId());
        second = syllabusMappings.saveAndFlush(second);
        user.setRole("ADMIN");
        user.setPermissions(List.of("VIEW_SYLLABUS", "EDIT_SYLLABUS"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> updated = http.exchange(
                "/syllabi/" + syllabus.getId() + "/items/" + item.getId(), HttpMethod.PUT,
                new HttpEntity<>(Map.of("mapping_id", first.getId(), "title", "Class-only chapter",
                        "concurrency_stamp", 0), headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> updateData = (Map<String, Object>) updated.getBody().get("data");
        assertThat(updateData).containsEntry("strategy", "MAPPING_COPY").containsEntry("isolated", true);
        Map<String, Object> copiedItem = (Map<String, Object>) updateData.get("item");
        Integer copiedId = ((Number) copiedItem.get("id")).intValue();
        assertThat(copiedItem).containsEntry("title", "Class-only chapter").containsEntry("concurrency_stamp", 0);
        assertThat(copiedId).isNotEqualTo(item.getId());
        assertThat(syllabusItems.findById(item.getId()).orElseThrow().getTitle()).isEqualTo("Shared chapter");

        ResponseEntity<Map> mappedTree = http.exchange(
                "/syllabi/" + syllabus.getId() + "/tree?mapping_id=" + first.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        List<Map<String, Object>> mappedItems = (List<Map<String, Object>>)
                ((Map<String, Object>) mappedTree.getBody().get("data")).get("items");
        assertThat(mappedItems).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("id", copiedId).containsEntry("title", "Class-only chapter"));

        ResponseEntity<Map> otherTree = http.exchange(
                "/syllabi/" + syllabus.getId() + "/tree?mapping_id=" + second.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        List<Map<String, Object>> otherItems = (List<Map<String, Object>>)
                ((Map<String, Object>) otherTree.getBody().get("data")).get("items");
        Integer sharedItemId = item.getId();
        assertThat(otherItems).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("id", sharedItemId).containsEntry("title", "Shared chapter"));
    }

    @Test
    void syllabusListHonorsFlutterSearchClassAndPaginationContract() {
        user.setPermissions(List.of("VIEW_SYLLABUS"));
        users.saveAndFlush(user);
        Syllabus first = new Syllabus();
        first.setOrganizationId(organization.getId());
        first.setTitle("Science foundations");
        first.setClassName("Grade 4");
        first.setSubjectName("Science");
        syllabi.saveAndFlush(first);
        Syllabus second = new Syllabus();
        second.setOrganizationId(organization.getId());
        second.setTitle("Science experiments");
        second.setClassName("Grade 5");
        second.setSubjectName("Science");
        syllabi.saveAndFlush(second);
        Syllabus unrelated = new Syllabus();
        unrelated.setOrganizationId(organization.getId());
        unrelated.setTitle("Reading overview");
        unrelated.setClassName("Grade 4");
        unrelated.setSubjectName("English");
        syllabi.saveAndFlush(unrelated);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> unfiltered = http.exchange(
                "/syllabi", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(unfiltered.getBody()).as("Unfiltered syllabus list: %s", unfiltered.getBody())
                .containsKey("pagination");

        ResponseEntity<Map> page = http.exchange(
                "/syllabi?search=foundations&class_name=Grade 4&page=1&limit=1",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).as("Flutter syllabus list response: %s", page.getBody())
                .containsEntry("success", true);
        assertThat((Map<String, Object>) page.getBody().get("pagination"))
                .containsEntry("page", 1).containsEntry("limit", 1).containsEntry("total", 1)
                .containsEntry("total_pages", 1);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) page.getBody().get("data");
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0)).containsEntry("title", "Science foundations")
                .containsEntry("class_name", "Grade 4").containsEntry("subject_name", "Science");
    }

    @Test
    void firstRunClassSetupLoadsNodeCatalogueAndCreatesClassesIdempotently() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_STANDARD"));
        users.saveAndFlush(user);
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> catalogue = http.exchange(
                "/standards/setup-templates", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(catalogue.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> templateData = (Map<String, Object>) catalogue.getBody().get("data");
        assertThat(templateData.get("boards")).asList().isNotEmpty();

        Map<String, Object> classEntry = Map.of(
                "class_name", "Setup Fixture Class",
                "section", "A",
                "subjects", List.of(Map.of("name", "Fixture Mathematics", "code", "FXM", "is_elective", true)));
        Map<String, Object> requestBody = Map.of("board_id", "fixture", "classes", List.of(classEntry));
        ResponseEntity<Map> created = http.exchange(
                "/standards/setup", HttpMethod.POST, new HttpEntity<>(requestBody, headers), Map.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> result = (Map<String, Object>) created.getBody().get("data");
        assertThat(result).containsEntry("standards_created", 1).containsEntry("subjects_created", 1)
                .containsEntry("standards_skipped", 0).containsEntry("subjects_skipped", 0);
        Standard savedStandard = standards.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), fixture.academicYear().getId()).stream()
                .filter(s -> "Setup Fixture Class".equals(s.getClassName())).findFirst().orElseThrow();
        assertThat(subjects.findAllByOrganization_IdAndStandard_Id(organization.getId(), savedStandard.getId()))
                .singleElement().satisfies(subject -> assertThat(subject.getName()).isEqualTo("Fixture Mathematics"));

        ResponseEntity<Map> repeated = http.exchange(
                "/standards/setup", HttpMethod.POST, new HttpEntity<>(requestBody, headers), Map.class);
        Map<String, Object> repeatedResult = (Map<String, Object>) repeated.getBody().get("data");
        assertThat(repeated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(repeatedResult).containsEntry("standards_created", 0).containsEntry("subjects_created", 0)
                .containsEntry("standards_skipped", 1).containsEntry("subjects_skipped", 1);
        assertThat(standards.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), fixture.academicYear().getId())).filteredOn(s ->
                        "Setup Fixture Class".equals(s.getClassName())).hasSize(1);
    }

    @Test
    void feeStructureAndStudentAssignmentMatchFlutterResponsesAndPersist() {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Fee Fixture", "fees@example.com");
        user.setRole("ADMIN");
        user.setPermissions(List.of("CREATE_FEE", "ASSIGN_FEE", "VIEW_FEE"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> createdStructure = http.exchange(
                "/fee/structure", HttpMethod.POST,
                new HttpEntity<>(Map.of("fee_name", "Fixture tuition", "amount", 1250, "is_active", true), headers),
                Map.class);
        assertThat(createdStructure.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> structureData = (Map<String, Object>) createdStructure.getBody().get("data");
        assertThat(structureData).containsEntry("fee_name", "Fixture tuition").containsEntry("is_active", true);
        Integer feeStructureId = ((Number) structureData.get("id")).intValue();
        assertThat(feeStructures.findByIdAndOrganization_Id(feeStructureId, organization.getId())).isPresent();

        ResponseEntity<Map> assigned = http.exchange(
                "/fee/assign/student/" + student.getId(), HttpMethod.POST,
                new HttpEntity<>(Map.of("academic_year_id", fixture.academicYear().getId(),
                        "fee_structure_id", feeStructureId, "amount", 1400, "installment_name", "Term 1"), headers),
                Map.class);
        assertThat(assigned.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> assignmentData = (Map<String, Object>) assigned.getBody().get("data");
        assertThat(assignmentData).containsEntry("student_id", student.getId())
                .containsEntry("fee_structure_id", feeStructureId).containsEntry("total_amount", "1400")
                .containsEntry("balance_amount", "1400").containsEntry("status", "pending");
        Integer studentFeeId = ((Number) assignmentData.get("id")).intValue();

        ResponseEntity<Map> paid = http.exchange(
                "/fee/payment", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_fee_id", studentFeeId, "amount", 400,
                        "payment_date", "2026-01-20", "payment_mode", "cash",
                        "transaction_reference", "fixture-ref"), headers),
                Map.class);
        assertThat(paid.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> paymentData = (Map<String, Object>) paid.getBody().get("data");
        assertThat(paymentData).containsEntry("student_fee_id", studentFeeId)
                .containsEntry("student_id", student.getId()).containsEntry("amount", "400")
                .containsEntry("payment_mode", "cash").containsEntry("transaction_reference", "fixture-ref");
        assertThat(paymentData.get("receipt_number")).isNotNull();
        Integer paymentId = ((Number) paymentData.get("id")).intValue();
        assertThat(feePayments.findByIdAndOrganization_Id(paymentId, organization.getId())).isPresent();

        ResponseEntity<Map> listed = http.exchange(
                "/fee/student/" + student.getId() + "?academic_year_id=" + fixture.academicYear().getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) listed.getBody().get("data");
        assertThat(rows).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("fee_name", "Fixture tuition").containsEntry("installment_name", "Term 1")
                .containsEntry("total_amount", "1400.00").containsEntry("paid_amount", "400.00")
                .containsEntry("balance_amount", "1000.00").containsEntry("status", "partial"));
        assertThat(studentFees.findAllByOrganization_IdAndStudent_IdAndAcademicYear_Id(
                organization.getId(), student.getId(), fixture.academicYear().getId())).hasSize(1);
        ResponseEntity<Map> history = http.exchange(
                "/fee/payment-history/" + studentFeeId, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) history.getBody().get("data")).hasSize(1);
    }

    @Test
    void examCreateListAndDetailMatchFlutterContractAndPersist() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Fixture Mathematics");
        subject = subjects.saveAndFlush(subject);
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_EXAM", "EDIT_EXAM", "DELETE_EXAM"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> request = Map.of(
                "academic_year_id", fixture.academicYear().getId(),
                "standard_id", fixture.standard().getId(),
                "subject_id", subject.getId(),
                "title", "Fixture unit test",
                "exam_code", "FX-UT-1",
                "exam_type", "UNIT_TEST",
                "max_marks", 50,
                "start_date", "2026-01-12",
                "end_date", "2026-01-12",
                "status", "ACTIVE");

        ResponseEntity<Map> created = http.exchange(
                "/exams", HttpMethod.POST, new HttpEntity<>(request, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> examData = (Map<String, Object>) created.getBody().get("data");
        assertThat(examData).containsEntry("title", "Fixture unit test")
                .containsEntry("exam_code", "FX-UT-1").containsEntry("exam_type", "UNIT_TEST")
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("subject_id", subject.getId());
        Integer examId = ((Number) examData.get("id")).intValue();
        assertThat(exams.findByIdAndOrganizationId(examId, organization.getId())).isPresent();

        ResponseEntity<Map> listed = http.exchange(
                "/exams?academic_year_id=" + fixture.academicYear().getId()
                        + "&standard_id=" + fixture.standard().getId()
                        + "&subject_id=" + subject.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) listed.getBody().get("data");
        assertThat(rows).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("id", examId).containsEntry("title", "Fixture unit test"));
        ResponseEntity<Map> detail = http.exchange(
                "/exams/" + examId, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> detailData = (Map<String, Object>) detail.getBody().get("data");
        assertThat(detailData).containsEntry("exam_code", "FX-UT-1");
        assertThat(((Number) detailData.get("max_marks")).doubleValue()).isEqualTo(50.0);
    }

    @Test
    void onlineTestFlutterCreateListDetailUpdateStatusAndDeletePersistCorrectly() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Fixture Science");
        subject = subjects.saveAndFlush(subject);
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_ONLINE_TEST", "VIEW_ONLINE_TEST", "EDIT_ONLINE_TEST", "DELETE_ONLINE_TEST"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> question = Map.of(
                "question_text", "Which planet is closest to the Sun?",
                "marks", 2,
                "explanation", "Mercury is the closest planet.",
                "options", List.of(
                        Map.of("option_text", "Mercury", "is_correct", true),
                        Map.of("option_text", "Venus", "is_correct", false)));
        Map<String, Object> request = Map.of(
                "standard_id", fixture.standard().getId(),
                "subject_id", subject.getId(),
                "title", "Fixture science quiz",
                "instructions", "Answer every question",
                "duration_minutes", 20,
                "questions", List.of(question));

        ResponseEntity<Map> created = http.exchange(
                "/online-tests", HttpMethod.POST, new HttpEntity<>(request, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> createdData = (Map<String, Object>) created.getBody().get("data");
        assertThat(createdData).containsEntry("title", "Fixture science quiz")
                .containsEntry("instructions", "Answer every question")
                .containsEntry("duration_minutes", 20).containsEntry("total_marks", 2)
                .containsEntry("status", "DRAFT");
        Integer testId = ((Number) createdData.get("id")).intValue();
        assertThat(onlineTests.findByIdAndOrganizationId(testId, organization.getId())).isPresent();
        var persistedQuestions = onlineTestQuestions.findAllByTestIdOrderByOrderIndex(testId);
        assertThat(persistedQuestions).singleElement().satisfies(savedQuestion -> {
            assertThat(savedQuestion.getQuestionText()).isEqualTo("Which planet is closest to the Sun?");
            assertThat(savedQuestion.getMarks()).isEqualTo(2);
            var persistedOptions = onlineTestOptions.findAllByQuestionIdOrderByOrderIndex(savedQuestion.getId());
            assertThat(persistedOptions).hasSize(2);
            assertThat(persistedOptions).anySatisfy(option -> {
                assertThat(option.getOptionText()).isEqualTo("Mercury");
                assertThat(option.isCorrect()).isTrue();
            });
        });

        ResponseEntity<Map> listed = http.exchange(
                "/online-tests?standard_id=" + fixture.standard().getId() + "&subject_id=" + subject.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> listData = (List<Map<String, Object>>) listed.getBody().get("data");
        assertThat(listData).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("id", testId).containsEntry("question_count", 1));

        ResponseEntity<Map> detail = http.exchange(
                "/online-tests/" + testId, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> detailQuestions = (List<Map<String, Object>>) ((Map<String, Object>) detail.getBody().get("data")).get("OnlineTestQuestions");
        assertThat(detailQuestions).singleElement().satisfies(savedQuestion -> {
            assertThat(savedQuestion).containsEntry("question_text", "Which planet is closest to the Sun?")
                    .containsEntry("marks", 2).containsEntry("explanation", "Mercury is the closest planet.");
            assertThat((List<?>) savedQuestion.get("OnlineTestOptions")).hasSize(2);
        });

        ResponseEntity<Map> updated = http.exchange(
                "/online-tests/" + testId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "Fixture science quiz revised", "duration_minutes", 25), headers),
                Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) updated.getBody().get("data")))
                .containsEntry("title", "Fixture science quiz revised").containsEntry("duration_minutes", 25);

        ResponseEntity<Map> status = http.exchange(
                "/online-tests/" + testId + "/status", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("status", "ACTIVE"), headers), Map.class);
        assertThat(status.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) status.getBody().get("data"))).containsEntry("status", "ACTIVE");
        assertThat(onlineTests.findByIdAndOrganizationId(testId, organization.getId()))
                .get().extracting(test -> test.getStatus().name()).isEqualTo("ACTIVE");

        ResponseEntity<Map> deleted = http.exchange(
                "/online-tests/" + testId, HttpMethod.DELETE, new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(onlineTests.findByIdAndOrganizationId(testId, organization.getId())).isEmpty();
    }

    @Test
    void teacherLeaveFlutterApplyFilterReviewCancelAndDeleteContractsPersistCorrectly() {
        TimetableFixture fixture = createTimetableFixture();
        User teacher = createTeacher(List.of("APPLY_TEACHER_LEAVE", "VIEW_TEACHER_LEAVE"));
        user.setRole("ADMIN");
        user.setPermissions(List.of(
                "APPLY_TEACHER_LEAVE", "VIEW_TEACHER_LEAVE", "APPROVE_TEACHER_LEAVE", "MANAGE_TEACHER_LEAVE"));
        users.saveAndFlush(user);
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(login(PASSWORD).getBody().accessToken());
        HttpHeaders teacherHeaders = new HttpHeaders();
        teacherHeaders.setBearerAuth(login(teacher, PASSWORD).getBody().accessToken());
        Map<String, Object> leaveRequest = Map.of(
                "teacher_id", teacher.getId(),
                "academic_year_id", fixture.academicYear().getId(),
                "leave_type", "CASUAL",
                "start_date", "2026-01-10",
                "end_date", "2026-01-11",
                "half_day", false,
                "reason", "Fixture family event");

        ResponseEntity<Map> applied = http.exchange(
                "/teacher-leaves", HttpMethod.POST, new HttpEntity<>(leaveRequest, adminHeaders), Map.class);
        assertThat(applied.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> appliedData = (Map<String, Object>) applied.getBody().get("data");
        assertThat(appliedData).containsEntry("teacher_id", teacher.getId())
                .containsEntry("academic_year_id", fixture.academicYear().getId())
                .containsEntry("leave_type", "CASUAL").containsEntry("status", "PENDING")
                .containsEntry("reason", "Fixture family event");
        Integer leaveId = ((Number) appliedData.get("id")).intValue();
        assertThat(teacherLeaves.findByIdAndOrganization_Id(leaveId, organization.getId())).isPresent();

        ResponseEntity<Map> listed = http.exchange(
                "/teacher-leaves?teacher_id=" + teacher.getId() + "&academic_year_id="
                        + fixture.academicYear().getId() + "&search=family&page=1&limit=10",
                HttpMethod.GET, new HttpEntity<>(adminHeaders), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) listed.getBody().get("data")).hasSize(1);
        assertThat((Map<String, Object>) listed.getBody().get("pagination"))
                .containsEntry("page", 1).containsEntry("limit", 10).containsEntry("total", 1);

        ResponseEntity<Map> summary = http.exchange(
                "/teacher-leaves/summary?teacher_id=" + teacher.getId() + "&academic_year_id="
                        + fixture.academicYear().getId(),
                HttpMethod.GET, new HttpEntity<>(adminHeaders), Map.class);
        assertThat(summary.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> summaryData = (Map<String, Object>) summary.getBody().get("data");
        assertThat(summaryData).containsEntry("total", 1).containsEntry("pending", 1)
                .containsEntry("approved", 0).containsEntry("totalApprovedDays", 0.0);

        ResponseEntity<Map> detail = http.exchange(
                "/teacher-leaves/" + leaveId, HttpMethod.GET, new HttpEntity<>(adminHeaders), Map.class);
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) detail.getBody().get("data")))
                .containsEntry("reason", "Fixture family event").containsEntry("teacher_id", teacher.getId());

        ResponseEntity<Map> approved = http.exchange(
                "/teacher-leaves/" + leaveId + "/status", HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "APPROVED"), adminHeaders), Map.class);
        assertThat(approved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) approved.getBody().get("data")))
                .containsEntry("status", "APPROVED").containsEntry("action_by", user.getId());
        ResponseEntity<Map> approvedSummary = http.exchange(
                "/teacher-leaves/summary?teacher_id=" + teacher.getId() + "&academic_year_id="
                        + fixture.academicYear().getId(),
                HttpMethod.GET, new HttpEntity<>(adminHeaders), Map.class);
        assertThat(((Map<String, Object>) approvedSummary.getBody().get("data")))
                .containsEntry("approved", 1).containsEntry("totalApprovedDays", 2.0);

        Map<String, Object> secondRequest = Map.of(
                "academic_year_id", fixture.academicYear().getId(),
                "leave_type", "SICK",
                "start_date", "2026-01-20",
                "end_date", "2026-01-20",
                "half_day", true,
                "half_day_period", "FIRST_HALF",
                "reason", "Fixture appointment");
        ResponseEntity<Map> secondApplied = http.exchange(
                "/teacher-leaves", HttpMethod.POST, new HttpEntity<>(secondRequest, teacherHeaders), Map.class);
        assertThat(secondApplied.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Integer secondId = ((Number) ((Map<String, Object>) secondApplied.getBody().get("data")).get("id")).intValue();
        ResponseEntity<Map> cancelled = http.exchange(
                "/teacher-leaves/" + secondId + "/cancel", HttpMethod.PUT,
                new HttpEntity<>(teacherHeaders), Map.class);
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) cancelled.getBody().get("data")))
                .containsEntry("status", "CANCELLED").containsEntry("half_day", true)
                .containsEntry("half_day_period", "FIRST_HALF");
        ResponseEntity<Map> deleted = http.exchange(
                "/teacher-leaves/" + secondId, HttpMethod.DELETE, new HttpEntity<>(teacherHeaders), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(teacherLeaves.findByIdAndOrganization_Id(secondId, organization.getId())).isEmpty();
    }

    @Test
    void transportVehicleAndRouteFlutterRequestsSearchAndPersistStops() {
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_TRANSPORT", "VIEW_TRANSPORT", "EDIT_TRANSPORT", "DELETE_TRANSPORT"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        Map<String, Object> vehicleRequest = Map.of(
                "vehicle_number", "FX-1001", "name", "Fixture bus",
                "vehicle_type", "BUS", "capacity", 40, "helper_name", "Fixture helper",
                "helper_phone", "5550001001", "is_active", true);
        ResponseEntity<Map> createdVehicle = http.exchange(
                "/transport/vehicles", HttpMethod.POST, new HttpEntity<>(vehicleRequest, headers), Map.class);
        assertThat(createdVehicle.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> vehicleData = (Map<String, Object>) createdVehicle.getBody().get("data");
        assertThat(vehicleData).containsEntry("vehicle_number", "FX-1001")
                .containsEntry("name", "Fixture bus").containsEntry("capacity", 40)
                .containsEntry("is_active", true);
        Integer vehicleId = ((Number) vehicleData.get("id")).intValue();
        assertThat(transportVehicles.findByIdAndOrganizationId(vehicleId, organization.getId())).isPresent();

        List<Map<String, Object>> stops = List.of(
                Map.of("name", "Fixture pickup", "landmark", "North gate", "latitude", 18.5204,
                        "longitude", 73.8567, "sequence", 0, "is_school", false,
                        "pickup_time", "07:30", "radius_m", 100),
                Map.of("name", "Fixture school", "latitude", 18.5300,
                        "longitude", 73.8600, "sequence", 1, "is_school", true,
                        "drop_time", "08:00", "radius_m", 120));
        Map<String, Object> routeRequest = Map.of(
                "name", "Fixture north route", "code", "FX-N", "vehicle_id", vehicleId,
                "is_active", true, "stops", stops);
        ResponseEntity<Map> createdRoute = http.exchange(
                "/transport/routes", HttpMethod.POST, new HttpEntity<>(routeRequest, headers), Map.class);
        assertThat(createdRoute.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> routeData = (Map<String, Object>) createdRoute.getBody().get("data");
        assertThat(routeData).containsEntry("name", "Fixture north route")
                .containsEntry("code", "FX-N").containsEntry("vehicle_id", vehicleId)
                .containsEntry("is_active", true);
        List<Map<String, Object>> returnedStops = (List<Map<String, Object>>) routeData.get("stops");
        assertThat(returnedStops).hasSize(2);
        assertThat(returnedStops.get(0)).containsEntry("name", "Fixture pickup")
                .containsEntry("sequence", 0).containsEntry("pickup_time", "07:30");
        Integer routeId = ((Number) routeData.get("id")).intValue();
        assertThat(transportRoutes.findByIdAndOrganizationId(routeId, organization.getId())).isPresent();
        assertThat(routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(
                organization.getId(), routeId)).hasSize(2);

        ResponseEntity<Map> searched = http.exchange(
                "/transport/routes?search=north&is_active=true", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(searched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map<String, Object>>) searched.getBody().get("data"))
                .singleElement().satisfies(row -> assertThat(row)
                        .containsEntry("id", routeId).containsEntry("name", "Fixture north route"));
        ResponseEntity<Map> vehicleSearch = http.exchange(
                "/transport/vehicles?search=FX-1001&is_active=true", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((List<Map<String, Object>>) vehicleSearch.getBody().get("data"))
                .singleElement().satisfies(row -> assertThat(row).containsEntry("id", vehicleId));

        Map<String, Object> updatedVehicleRequest = new java.util.LinkedHashMap<>(vehicleRequest);
        updatedVehicleRequest.put("capacity", 42);
        ResponseEntity<Map> updatedVehicle = http.exchange(
                "/transport/vehicles/" + vehicleId, HttpMethod.PUT,
                new HttpEntity<>(updatedVehicleRequest, headers), Map.class);
        assertThat(updatedVehicle.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) updatedVehicle.getBody().get("data")))
                .containsEntry("capacity", 42);
        assertThat(transportVehicles.findByIdAndOrganizationId(vehicleId, organization.getId()))
                .get().extracting(com.ellifo.backend.entity.Vehicle::getCapacity).isEqualTo(42);

        Student student = createStudent("Fixture Rider", "rider@example.com");
        Integer stopId = ((Number) returnedStops.get(0).get("id")).intValue();
        ResponseEntity<Map> assigned = http.exchange(
                "/transport/assignments", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_ids", List.of(student.getId()),
                        "route_id", routeId, "stop_id", stopId, "trip_type", "BOTH"), headers), Map.class);
        assertThat(assigned.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(assigned.getBody()).containsEntry("message", "Students assigned");
        var assignment = transportAssignments.findAllByOrganizationIdAndStudentIdIn(
                organization.getId(), List.of(student.getId())).stream().findFirst().orElseThrow();
        assertThat(assignment.getRouteId()).isEqualTo(routeId);
        assertThat(assignment.getStopId()).isEqualTo(stopId);

        ResponseEntity<Map> assignmentList = http.exchange(
                "/transport/assignments?route_id=" + routeId + "&search=Fixture&page=1&limit=10",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(assignmentList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map<String, Object>>) assignmentList.getBody().get("data"))
                .singleElement().satisfies(row -> assertThat(row)
                        .containsEntry("student_id", student.getId()).containsEntry("route_id", routeId)
                        .containsEntry("stop_id", stopId));
        assertThat((Map<String, Object>) assignmentList.getBody().get("pagination"))
                .containsEntry("total", 1).containsEntry("page", 1).containsEntry("limit", 10);

        ResponseEntity<Map> removed = http.exchange(
                "/transport/assignments/" + assignment.getId(), HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(removed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(transportAssignments.findAllByOrganizationIdAndStudentIdIn(
                organization.getId(), List.of(student.getId())))
                .singleElement().satisfies(inactive -> assertThat(inactive.isActive()).isFalse());
    }

    @Test
    void classAttendanceFlutterBulkMarkRangeUpdateMatrixAndDeletePersistCorrectly() {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Fixture Attendance", "attendance@example.com");
        addStudentToStandard(student, fixture);
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_ATTENDANCE", "VIEW_ATTENDANCE", "EDIT_ATTENDANCE", "DELETE_ATTENDANCE"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        Map<String, Object> request = Map.of(
                "standard_id", fixture.standard().getId(),
                "attendanceDate", "2026-01-15",
                "attendanceRecords", List.of(Map.of(
                        "student_id", student.getId(), "is_present", false, "reason", "Fixture absence")));
        ResponseEntity<Map> marked = http.exchange(
                "/attendance/bulk-mark", HttpMethod.POST, new HttpEntity<>(request, headers), Map.class);
        assertThat(marked.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> markData = (Map<String, Object>) marked.getBody().get("data");
        assertThat(markData).containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("attendance_date", "2026-01-15").containsEntry("saved_count", 1);
        Integer attendanceId = ((Number) ((Map<String, Object>) ((List<?>) markData.get("attendance_records")).get(0))
                .get("id")).intValue();
        assertThat(attendanceRows.findById(attendanceId)).get().satisfies(row -> {
            assertThat(row.isPresent()).isFalse();
            assertThat(row.getReason()).isEqualTo("Fixture absence");
            assertThat(row.getAcademicYear().getId()).isEqualTo(fixture.academicYear().getId());
        });

        ResponseEntity<Map> range = http.exchange(
                "/attendance/getAttendanceByClassIdandDate", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(),
                        "startDate", "2026-01-01", "endDate", "2026-01-31"), headers), Map.class);
        assertThat(range.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map<String, Object>>) range.getBody().get("data"))
                .singleElement().satisfies(row -> assertThat(row)
                        .containsEntry("id", attendanceId).containsEntry("student_id", student.getId())
                        .containsEntry("is_present", false).containsEntry("reason", "Fixture absence"));

        ResponseEntity<Map> updated = http.exchange(
                "/attendance/" + attendanceId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("is_present", true, "reason", "Fixture corrected"), headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) updated.getBody().get("data")))
                .containsEntry("id", attendanceId).containsEntry("is_present", true)
                .containsEntry("reason", "Fixture corrected");

        ResponseEntity<Map> matrix = http.exchange(
                "/attendance/monthly-matrix?standard_id=" + fixture.standard().getId() + "&month=1&year=2026",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(matrix.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> matrixStudents = (List<Map<String, Object>>)
                ((Map<String, Object>) matrix.getBody().get("data")).get("students");
        assertThat(matrixStudents).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("student_id", student.getId()).containsEntry("present_count", 1);
            assertThat((Map<String, Object>) row.get("days")).containsEntry("15", "P");
        });

        ResponseEntity<Map> deleted = http.exchange(
                "/attendance/delete-by-class-date", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "date", "2026-01-15"), headers),
                Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) deleted.getBody().get("data"))).containsEntry("deleted_count", 1);
        assertThat(attendanceRows.findById(attendanceId)).isEmpty();
    }

    @Test
    void reportsAllowOptionalStandardFilterAndReturnFlutterDownloadHeadersAndWorkbook() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Report Fixture", "report@example.com");
        StudentStandard enrollment = new StudentStandard();
        enrollment.setStudent(student);
        enrollment.setStandard(fixture.standard());
        enrollment.setAcademicYear(fixture.academicYear());
        enrollment.setOrganization(organization);
        studentStandards.saveAndFlush(enrollment);
        user.setRole("ADMIN");
        user.setPermissions(List.of("VIEW_REPORTS"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> registry = http.exchange(
                "/reports/list", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(registry.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> registryData = (Map<String, Object>) registry.getBody().get("data");
        assertThat((List<?>) registryData.get("reports")).isNotEmpty();
        assertThat((List<?>) registryData.get("categories")).isNotEmpty();

        ResponseEntity<byte[]> download = http.exchange(
                "/reports/download/student_master_list?academic_year_id=" + fixture.academicYear().getId(),
                HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
        assertThat(download.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(download.getHeaders().getContentType().toString())
                .contains("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(download.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("student_master_list_");
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(download.getBody()))) {
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(1).getStringCellValue())
                    .isEqualTo("Report Fixture Student");
        }
    }

    @Test
    void flutterSingleReportFromExcelMultipartIsRoutedAndValidatedAsMultipart() throws Exception {
        byte[] workbookBytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            workbook.createSheet("Marks");
            workbook.write(output);
            workbookBytes = output.toByteArray();
        }
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        fileHeaders.setContentDispositionFormData("file", "filled-marks.xlsx");
        multipart.add("file", new HttpEntity<>(workbookBytes, fileHeaders));
        multipart.add("templateId", "999999");
        multipart.add("templateType", "REPORT_CARD");
        multipart.add("standardId", "1");
        multipart.add("studentId", "1");
        multipart.add("staff", "{}");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<Map> response = http.exchange(
                "/pdf-generation/generate-single-server", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).containsEntry("message", "Template not found");
    }

    @Test
    void timetableClassScopedWritesRequireAClassAssignment() {
        TimetableFixture fixture = createTimetableFixture();
        User teacher = createTeacher(List.of(
                "ADD_TIMETABLE_CLASS_SCOPE", "VIEW_STANDARD_STANDARD_LEVEL"));
        String token = login(teacher, PASSWORD).getBody().accessToken();

        ResponseEntity<Map> denied = postTimetable(
                token, Map.of(
                        "standard_id", fixture.standard().getId(),
                        "day_of_week", "MONDAY",
                        "start_time", "09:00",
                        "end_time", "10:00",
                        "type", "LECTURE"));
        assertThat(denied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(timetables.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), fixture.academicYear().getId())).isEmpty();

        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(organization);
        assignment.setAcademicYear(fixture.academicYear());
        assignment.setStandard(fixture.standard());
        assignment.setType("CLASS_TEACHER");
        assignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(assignment);

        ResponseEntity<Map> allowed = postTimetable(
                token, Map.of(
                        "standard_id", fixture.standard().getId(),
                        "day_of_week", "MONDAY",
                        "start_time", "09:00",
                        "end_time", "10:00",
                        "type", "LECTURE"));
        assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(allowed.getBody()).containsEntry("success", true);
    }

    @Test
    void timetableEditGrantDoesNotAuthorizeAddingAnEntry() {
        TimetableFixture fixture = createTimetableFixture();
        User teacher = createTeacher(List.of(
                "EDIT_TIMETABLE_CLASS_SCOPE", "VIEW_STANDARD_STANDARD_LEVEL"));
        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(organization);
        assignment.setAcademicYear(fixture.academicYear());
        assignment.setStandard(fixture.standard());
        assignment.setType("CLASS_TEACHER");
        assignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(assignment);

        ResponseEntity<Map> response = postTimetable(
                login(teacher, PASSWORD).getBody().accessToken(),
                Map.of(
                        "standard_id", fixture.standard().getId(),
                        "day_of_week", "MONDAY",
                        "start_time", "09:00",
                        "end_time", "10:00",
                        "type", "LECTURE"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(timetables.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), fixture.academicYear().getId())).isEmpty();
    }

    @Test
    void timetableDeleteScopeRequiresTheClassAssignment() {
        TimetableFixture fixture = createTimetableFixture();
        Timetable row = saveTimetable(
                fixture, LocalTime.of(9, 0), LocalTime.of(10, 0), TimetablePeriodType.LECTURE);
        User teacher = createTeacher(List.of(
                "DELETE_TIMETABLE_CLASS_SCOPE", "VIEW_STANDARD_STANDARD_LEVEL"));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(teacher, PASSWORD).getBody().accessToken());

        ResponseEntity<Map> response = http.exchange(
                "/timetables/" + row.getId(),
                HttpMethod.DELETE,
                new HttpEntity<>(headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(timetables.findScoped(row.getId(), organization.getId())).isPresent();
    }

    @Test
    void studentDirectoryPaginatesAndRestrictsFamilyAndScopedStaffAccess() {
        TimetableFixture fixture = createTimetableFixture();
        Standard otherStandard = new Standard();
        otherStandard.setOrganization(organization);
        otherStandard.setAcademicYear(fixture.academicYear());
        otherStandard.setClassName("Other");
        otherStandard.setSection("B");
        otherStandard = standards.saveAndFlush(otherStandard);

        Student ownStudent = createStudent("Own", UUID.randomUUID() + "@example.com");
        Student classmate = createStudent("Classmate", UUID.randomUUID() + "@example.com");
        Student outsideStudent = createStudent("Outside", UUID.randomUUID() + "@example.com");
        ownStudent.setRollNumber("ROLL-001");
        ownStudent = students.saveAndFlush(ownStudent);
        Integer ownStudentId = ownStudent.getId();
        addStudentToStandard(ownStudent, fixture);
        addStudentToStandard(classmate, fixture);
        addStudentToStandard(outsideStudent, new TimetableFixture(fixture.academicYear(), otherStandard));

        User studentUser = createTeacher(List.of());
        studentUser.setRole("STUDENT");
        studentUser.setEmail(ownStudent.getEmail());
        studentUser = users.saveAndFlush(studentUser);

        ResponseEntity<Map> familyList = getStudentList(login(studentUser, PASSWORD).getBody().accessToken());
        assertThat(familyList.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> familyRows = (List<Map<String, Object>>) familyList.getBody().get("data");
        assertThat(familyRows).extracting(row -> row.get("id"))
                .containsExactly(ownStudentId, classmate.getId());
        assertThat(familyList.getBody()).containsEntry("count", 2);

        HttpHeaders familyHeaders = new HttpHeaders();
        familyHeaders.setBearerAuth(login(studentUser, PASSWORD).getBody().accessToken());
        ResponseEntity<String> outsideLookup = http.exchange(
                "/students/" + outsideStudent.getId(),
                HttpMethod.GET,
                new HttpEntity<>(familyHeaders),
                String.class);
        assertThat(outsideLookup.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        User teacher = createTeacher(List.of(
                "VIEW_STUDENT_CLASS_SCOPE", "VIEW_STANDARD_STANDARD_LEVEL"));
        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(organization);
        assignment.setAcademicYear(fixture.academicYear());
        assignment.setStandard(fixture.standard());
        assignment.setType("CLASS_TEACHER");
        assignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(assignment);

        ResponseEntity<Map> staffList = getStudentList(login(teacher, PASSWORD).getBody().accessToken());
        assertThat(staffList.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> staffRows = (List<Map<String, Object>>) staffList.getBody().get("data");
        assertThat(staffRows).extracting(row -> row.get("id"))
                .containsExactlyInAnyOrder(ownStudentId, classmate.getId());

        String adminToken = login(PASSWORD).getBody().accessToken();
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(adminToken);
        ResponseEntity<Map> classPage = http.exchange(
                "/students/getStudentByClassid",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "standard_id", fixture.standard().getId(),
                        "academic_year_id", fixture.academicYear().getId(),
                        "page", 1,
                        "limit", 1,
                        "search", "Classmate",
                        "sortBy", "firstName",
                        "sortOrder", "asc"), adminHeaders),
                Map.class);
        assertThat(classPage.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> classRows = (List<Map<String, Object>>) classPage.getBody().get("data");
        assertThat(classRows).extracting(row -> row.get("id")).containsExactly(classmate.getId());
        Map<String, Object> classPagination =
                (Map<String, Object>) classPage.getBody().get("pagination");
        assertThat(classPagination)
                .containsEntry("page", 1)
                .containsEntry("limit", 1)
                .containsEntry("total", 1)
                .containsEntry("totalPages", 1);

        ResponseEntity<Map> rollNumberLookup = http.exchange(
                "/students/rollNumber/ROLL-001",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders),
                Map.class);
        assertThat(rollNumberLookup.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) rollNumberLookup.getBody().get("data"))
                .containsEntry("id", ownStudentId);

        ResponseEntity<Map> paginatedAdminList =
                getStudentList(adminToken, 1, 1);
        assertThat(paginatedAdminList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(paginatedAdminList.getBody()).containsEntry("count", 1);
        Map<String, Object> pagination = (Map<String, Object>) paginatedAdminList.getBody().get("pagination");
        assertThat(pagination)
                .containsEntry("page", 1)
                .containsEntry("limit", 1)
                .containsEntry("total", 3)
                .containsEntry("totalPages", 3);
    }

    @Test
    void flutterStaffDashboardReturnsCurrentDayTimetableAndPublishedCalendarEntries() {
        TimetableFixture fixture = createTimetableFixture();
        Timetable timetable = new Timetable();
        timetable.setOrganization(organization); timetable.setAcademicYear(fixture.academicYear());
        timetable.setStandard(fixture.standard());
        timetable.setUser(user); timetable.setSpecificDate(LocalDate.now());
        timetable.setDayOfWeek(TimetableDay.valueOf(LocalDate.now().getDayOfWeek().name()));
        timetable.setStartTime(LocalTime.of(9, 0)); timetable.setEndTime(LocalTime.of(9, 45));
        timetable.setPeriodName("Dashboard fixture period");
        timetable.setActive(true);
        timetables.saveAndFlush(timetable);

        AcademicPlanner planner = new AcademicPlanner();
        planner.setOrganization(organization); planner.setAcademicYear(fixture.academicYear());
        planner.setCreator(user); planner.setType(AcademicPlannerType.Event);
        planner.setTitle("Dashboard fixture event"); planner.setStatus(AcademicPlannerStatus.Published);
        planner.setStartDate(Instant.now().minusSeconds(60)); planner.setEndDate(Instant.now().plusSeconds(3600));
        academicPlanners.saveAndFlush(planner);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange("/dashboard", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        assertThat((List<Map>) data.get("todays_timetable")).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", timetable.getId())
                        .containsEntry("period_name", "Dashboard fixture period"));
        Map<String, Object> calendar = (Map<String, Object>) data.get("todays_calendar");
        assertThat(calendar).containsEntry("date", LocalDate.now().toString());
        assertThat((List<Map>) calendar.get("events")).as("dashboard calendar: %s", calendar).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", planner.getId()).containsEntry("title", "Dashboard fixture event"));
    }

    @Test
    void flutterMigrationCopiesStandardsWithPreviewResponseAndIdempotentPersistence() {
        TimetableFixture source = createTimetableFixture();
        AcademicYear targetYear = new AcademicYear();
        targetYear.setOrganization(organization);
        targetYear.setName("2026-2027");
        targetYear.setStartDate(LocalDate.of(2026, 7, 1));
        targetYear.setEndDate(LocalDate.of(2027, 6, 30));
        targetYear.setCurrent(false);
        targetYear = academicYears.saveAndFlush(targetYear);
        Integer targetYearId = targetYear.getId();
        user.setPermissions(List.of("EXECUTE_SUBJECT_MIGRATION", "VIEW_MIGRATION_HISTORY"));
        user = users.saveAndFlush(user);
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        Map<String, Object> request = Map.of(
                "source_academic_year_id", source.academicYear().getId(),
                "target_academic_year_id", targetYearId);

        ResponseEntity<Map> preview = http.exchange("/migration/standards/dry-run", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(preview.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> previewData = (Map<String, Object>) preview.getBody().get("data");
        assertThat(previewData).containsEntry("source_count", 1).containsEntry("target_count", 0);
        assertThat((Map<String, Object>) previewData.get("summary")).containsEntry("created", 1);
        assertThat(previewData.get("classes_to_create")).isEqualTo(List.of("Test A"));

        ResponseEntity<Map> migrated = http.exchange("/migration/standards", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(migrated.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> migrationData = (Map<String, Object>) migrated.getBody().get("data");
        Map<String, Object> summary = (Map<String, Object>) migrationData.get("summary");
        assertThat(summary).containsEntry("created", 1).containsEntry("existing", 0);
        assertThat(standards.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), targetYearId)).singleElement().satisfies(row ->
                assertThat(row).extracting(Standard::getClassName, Standard::getSection)
                        .containsExactly("Test", "A"));

        ResponseEntity<Map> repeated = http.exchange("/migration/standards", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(repeated.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat((Map<String, Object>) ((Map<String, Object>) repeated.getBody().get("data")).get("summary"))
                .containsEntry("created", 0).containsEntry("existing", 1);
        assertThat(standards.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), targetYearId)).hasSize(1);
    }

    @Test
    void flutterFamilyDashboardAndAttendanceReportsResolveGuardianContactAndCurrentYear() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("PARENT");
        user.setEmail("family-contact@example.com");
        user.setPhone("+1 (555) 888-1212");
        users.saveAndFlush(user);
        Student child = createStudent("Dashboard Child", UUID.randomUUID() + "@example.com");
        child.setFatherEmail(user.getEmail());
        child.setFatherPhone("5558881212");
        students.saveAndFlush(child);
        addStudentToStandard(child, fixture);

        Attendance attendance = new Attendance();
        attendance.setOrganization(organization);
        attendance.setStudent(child);
        attendance.setStandard(fixture.standard());
        attendance.setAcademicYear(fixture.academicYear());
        attendance.setAttendanceDate(LocalDate.now());
        attendance.setPresent(false);
        attendance.setReason("Fixture absent");
        attendanceRows.saveAndFlush(attendance);

        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Dashboard Subject");
        subject = subjects.saveAndFlush(subject);
        SubjectAttendance current = new SubjectAttendance();
        current.setOrganization(organization); current.setStudent(child); current.setStandard(fixture.standard());
        current.setSubject(subject); current.setAcademicYear(fixture.academicYear());
        current.setAttendanceDate(LocalDate.now()); current.setPresent(true);
        subjectAttendanceRows.saveAndFlush(current);
        AcademicYear previousYear = new AcademicYear();
        previousYear.setOrganization(organization); previousYear.setName("2024-2025");
        previousYear.setStartDate(LocalDate.now().minusYears(2));
        previousYear.setEndDate(LocalDate.now().minusYears(1));
        previousYear.setCurrent(false); previousYear.setActive(true);
        previousYear = academicYears.saveAndFlush(previousYear);
        SubjectAttendance old = new SubjectAttendance();
        old.setOrganization(organization); old.setStudent(child); old.setStandard(fixture.standard());
        old.setSubject(subject); old.setAcademicYear(previousYear);
        old.setAttendanceDate(LocalDate.now().minusYears(1)); old.setPresent(false);
        subjectAttendanceRows.saveAndFlush(old);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> dashboard = http.exchange("/dashboard", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> children = (List<Map>) ((Map<String, Object>) dashboard.getBody().get("data")).get("children");
        assertThat(children).singleElement().satisfies(row -> {
            assertThat((Map<String, Object>) row.get("student")).containsEntry("id", child.getId())
                    .containsEntry("name", "Dashboard Child Student");
            assertThat((Map<String, Object>) row.get("todays_attendance"))
                    .containsEntry("marked", true).containsEntry("status", "ABSENT")
                    .containsEntry("reason", "Fixture absent");
        });

        ResponseEntity<Map> report = http.exchange("/attendance/report/student/" + child.getId(), HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(report.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) report.getBody().get("data"))
                .containsEntry("student_id", child.getId()).containsEntry("total_days", 1);
        ResponseEntity<Map> subjectReport = http.exchange("/subject-attendance/student/" + child.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(subjectReport.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> subjectRecords = (List<Map>) subjectReport.getBody().get("data");
        assertThat(subjectRecords).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", current.getId()).containsEntry("academic_year_id", fixture.academicYear().getId()));

        ResponseEntity<Map> outside = http.exchange("/attendance/report/student/" + createStudent(
                "Outside Child", UUID.randomUUID() + "@example.com").getId(), HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(outside.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void flutterSubjectAttendanceBulkMarkRangeAndDeleteRoundTripPersistByYear() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Attendance Fixture Subject");
        subject = subjects.saveAndFlush(subject);
        Integer subjectId = subject.getId();
        Student student = createStudent("Subject Attendance Fixture", UUID.randomUUID() + "@example.com");
        addStudentToStandard(student, fixture);
        user.setRole("ADMIN");
        user.setPermissions(List.of("VIEW_ATTENDANCE", "ADD_ATTENDANCE", "DELETE_ATTENDANCE"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        String date = "2026-01-13";

        ResponseEntity<Map> marked = http.exchange("/subject-attendance/bulk-mark", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "subject_id", subjectId,
                        "attendanceDate", date, "attendanceRecords", List.of(Map.of(
                                "student_id", student.getId(), "is_present", false, "reason", "Fixture"))), headers),
                Map.class);
        assertThat(marked.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> markedData = (Map<String, Object>) marked.getBody().get("data");
        assertThat(markedData).containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("subject_id", subjectId).containsEntry("attendance_date", date)
                .containsEntry("saved_count", 1);
        List<Map> rows = (List<Map>) markedData.get("attendance_records");
        assertThat(rows).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("student_id", student.getId()).containsEntry("subject_id", subjectId)
                .containsEntry("is_present", false).containsEntry("reason", "Fixture"));
        Integer attendanceId = ((Number) rows.get(0).get("id")).intValue();
        assertThat(jdbc.queryForObject("select count(*) from subject_attendance where id=? and organization_id=? and academic_year_id=?",
                Integer.class, attendanceId, organization.getId(), fixture.academicYear().getId())).isEqualTo(1);

        ResponseEntity<Map> listed = http.exchange("/subject-attendance/getAttendanceByClassSubjectAndDate", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "subject_id", subjectId,
                        "startDate", date, "endDate", date), headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) listed.getBody().get("data")).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("id", attendanceId));

        ResponseEntity<Map> deleted = http.exchange("/subject-attendance/delete-by-class-subject-date", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "subject_id", subjectId,
                        "date", date), headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) deleted.getBody().get("data"))
                .containsEntry("standard_id", fixture.standard().getId()).containsEntry("subject_id", subjectId)
                .containsEntry("date", date).containsEntry("deleted_count", 1);
        assertThat(jdbc.queryForObject("select count(*) from subject_attendance where id=?", Integer.class, attendanceId)).isZero();
    }

    @Test
    void flutterClassAttendanceBulkMarkRangeAndDeleteRoundTripPersistByYear() {
        TimetableFixture fixture = createTimetableFixture();
        Student first = createStudent("Attendance One", UUID.randomUUID() + "@example.com");
        Student second = createStudent("Attendance Two", UUID.randomUUID() + "@example.com");
        addStudentToStandard(first, fixture);
        addStudentToStandard(second, fixture);
        user.setRole("ADMIN");
        user.setPermissions(List.of("VIEW_ATTENDANCE", "ADD_ATTENDANCE", "DELETE_ATTENDANCE"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        String date = "2026-01-12";

        ResponseEntity<Map> marked = http.exchange("/attendance/bulk-mark", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "attendanceDate", date,
                        "attendanceRecords", List.of(
                                Map.of("student_id", first.getId(), "is_present", true, "reason", ""),
                                Map.of("student_id", second.getId(), "is_present", false, "reason", "Sick"))), headers),
                Map.class);
        assertThat(marked.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> markedData = (Map<String, Object>) marked.getBody().get("data");
        assertThat(markedData).containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("attendance_date", date).containsEntry("saved_count", 2);
        List<Map> marks = (List<Map>) markedData.get("attendance_records");
        assertThat(marks).extracting(row -> row.get("student_id")).containsExactlyInAnyOrder(first.getId(), second.getId());
        assertThat(marks).anySatisfy(row -> assertThat(row).containsEntry("student_id", second.getId())
                .containsEntry("is_present", false).containsEntry("reason", "Sick"));
        assertThat(jdbc.queryForObject("select count(*) from attendance where organization_id=? and standard_id=? and attendance_date=?",
                Integer.class, organization.getId(), fixture.standard().getId(), java.sql.Date.valueOf(date))).isEqualTo(2);

        ResponseEntity<Map> listed = http.exchange("/attendance/getAttendanceByClassIdandDate", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "startDate", date, "endDate", date), headers),
                Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) listed.getBody().get("data")).hasSize(2);

        ResponseEntity<Map> deleted = http.exchange("/attendance/delete-by-class-date", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(), "date", date), headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) deleted.getBody().get("data"))
                .containsEntry("standard_id", fixture.standard().getId()).containsEntry("date", date)
                .containsEntry("deleted_count", 2);
        assertThat(jdbc.queryForObject("select count(*) from attendance where organization_id=? and standard_id=? and attendance_date=?",
                Integer.class, organization.getId(), fixture.standard().getId(), java.sql.Date.valueOf(date))).isZero();
    }

    @Test
    void flutterAccessControlSavesAndReloadsStructuredUserPermissions() {
        User teacher = createTeacher(List.of("VIEW_STUDENT"));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> initial = http.exchange("/users/" + teacher.getId() + "/permissions",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(initial.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> initialEntities = (List<Map>) initial.getBody().get("data");
        Map entity = initialEntities.stream().filter(row -> !((List) row.get("permissions")).isEmpty())
                .findFirst().orElseThrow();
        String action = (String) ((List) entity.get("permissions")).get(0);

        HttpEntity<Map<String, Object>> save = new HttpEntity<>(Map.of(
                "id", teacher.getId(),
                "permissions", List.of(Map.of("entity", entity.get("entity"), "userpermission", List.of(action)))),
                headers);
        ResponseEntity<Map> saved = http.exchange("/users/permissions", HttpMethod.PUT, save, Map.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(teacher.getId()).isEqualTo(users.findById(teacher.getId()).orElseThrow().getId());
        assertThat(users.findById(teacher.getId()).orElseThrow().getPermissions()).hasSize(1);

        ResponseEntity<Map> reloaded = http.exchange("/users/" + teacher.getId() + "/permissions",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        List<Map> entities = (List<Map>) reloaded.getBody().get("data");
        assertThat(entities).anySatisfy(row -> assertThat(row)
                .containsEntry("entity", entity.get("entity"))
                .containsEntry("userpermission", List.of(action)));
    }

    @Test
    void familyChildrenDeduplicateRepeatedGuardianAndStayWithinParentContactScope() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("PARENT");
        user.setPhone("+1 (555) 222-3333");
        user = users.saveAndFlush(user);
        Student student = createStudent("Family Fixture", UUID.randomUUID() + "@example.com");
        student.setFatherName("Fixture Parent");
        student.setFatherPhone("5552223333");
        student.setFatherEmail(user.getEmail());
        student.setFatherOccupation("Teacher");
        student.setParentName("Fixture Parent");
        student.setParentPhone("+1 555-222-3333");
        student.setParentEmail(user.getEmail().toUpperCase(java.util.Locale.ROOT));
        student.setParentOccupation("Teacher");
        students.saveAndFlush(student);
        addStudentToStandard(student, fixture);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange(
                "/family/children", HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> children = (List<Map>) response.getBody().get("data");
        assertThat(children).singleElement().satisfies(child -> {
            assertThat(child).containsEntry("standard_id", fixture.standard().getId())
                    .containsEntry("class_name", "Test");
            assertThat((List<Map>) child.get("guardians")).singleElement()
                    .satisfies(guardian -> assertThat(guardian).containsEntry("relation", "Father")
                            .containsEntry("name", "Fixture Parent")
                            .containsEntry("occupation", "Teacher"));
        });

        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPhone("5559990000");
        users.saveAndFlush(user);
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> unrelatedParent = http.exchange(
                "/family/children", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<?>) unrelatedParent.getBody().get("data")).isEmpty();
    }

    @Test
    void flutterFamilyDocumentListAndDownloadRespectStudentOwnershipAndLockState() throws Exception {
        user.setRole("STUDENT");
        user = users.saveAndFlush(user);
        Student student = createStudent("Document Fixture", user.getEmail());
        byte[] content = "%PDF-family-fixture".getBytes(StandardCharsets.US_ASCII);
        Path root = Path.of("target/test-uploads/family").toAbsolutePath().normalize();
        Files.createDirectories(root);
        Files.write(root.resolve("family-fixture.pdf"), content);
        GeneratedDocument available = familyDocument(student.getId(), "available", false);
        GeneratedDocument locked = familyDocument(student.getId(), "locked", true);
        locked.setFilename("locked.pdf");
        locked.setFilePath("/uploads/locked.pdf");
        locked.setPublicUrl("/uploads/locked.pdf");
        generatedDocuments.saveAllAndFlush(List.of(available, locked));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> listed = http.exchange(
                "/family/documents?student_id=" + student.getId(), HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> docs = (List<Map>) listed.getBody().get("data");
        assertThat(docs).singleElement().satisfies(doc -> assertThat(doc)
                .containsEntry("id", available.getId())
                .containsEntry("type", "REPORT_CARD")
                .containsEntry("label", "Report Card")
                .containsEntry("filename", "family-fixture.pdf"));

        ResponseEntity<byte[]> downloaded = http.exchange(
                "/family/documents/" + available.getId() + "/download", HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(downloaded.getBody()).containsExactly(content);
        assertThat(downloaded.getHeaders().getFirst("fileName")).isEqualTo("family-fixture.pdf");

        ResponseEntity<String> lockedDownload = http.exchange(
                "/family/documents/" + locked.getId() + "/download", HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(lockedDownload.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private GeneratedDocument familyDocument(Integer studentId, String suffix, boolean locked) {
        GeneratedDocument document = new GeneratedDocument();
        document.setOrganizationId(organization.getId());
        document.setTemplateType("REPORT_CARD");
        document.setFilename("family-fixture.pdf");
        document.setFilePath("/uploads/family-fixture.pdf");
        document.setPublicUrl("/uploads/family-fixture.pdf");
        document.setStatus(GeneratedDocumentStatus.COMPLETED);
        document.setLocked(locked);
        document.setPublished(false);
        document.setReferenceId(studentId);
        document.setCreatedAt(Instant.now());
        document.setUpdatedAt(Instant.now());
        document.setBulkRequestId(suffix);
        return document;
    }

    @Test
    void flutterMappedStudentImportBindsJsonRowsPersistsEnrollmentAndExportsWorkbook() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_STUDENT", "VIEW_STUDENT"));
        user = users.saveAndFlush(user);
        String email = UUID.randomUUID() + "@example.com";
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> request = Map.of(
                "standard_id", fixture.standard().getId(),
                "rows", List.of(Map.of(
                        "first_name", "Mapped",
                        "last_name", "Fixture",
                        "phone", "5551239876",
                        "email", email,
                        "gender", "FEMALE")));

        ResponseEntity<Map> imported = http.exchange(
                "/student-import-export/import-mapped", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);

        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map data = (Map) imported.getBody().get("data");
        assertThat(data).containsEntry("total_rows", 1)
                .containsEntry("created_count", 1)
                .containsEntry("error_count", 0)
                .containsEntry("duplicate_count", 0);
        Student persisted = students.findAllByOrganization_Id(organization.getId()).stream()
                .filter(row -> email.equals(row.getEmail())).findFirst().orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Mapped");
        assertThat(studentStandards.findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
                List.of(persisted.getId()), organization.getId(), fixture.academicYear().getId()))
                .singleElement().satisfies(row ->
                        assertThat(row.getStandard().getId()).isEqualTo(fixture.standard().getId()));

        ResponseEntity<byte[]> exported = http.exchange(
                "/student-import-export/export/" + fixture.standard().getId(), HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exported.getHeaders().getContentType().toString())
                .isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(exported.getBody()).startsWith((byte) 'P', (byte) 'K');
    }

    @Test
    void flutterStudentExcelPreviewAndBulkImportUseMultipartFileContract() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_STUDENT", "VIEW_STUDENT"));
        user = users.saveAndFlush(user);
        String email = UUID.randomUUID() + "@example.com";
        byte[] workbookBytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Students");
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("first_name");
            header.createCell(1).setCellValue("last_name");
            header.createCell(2).setCellValue("phone");
            header.createCell(3).setCellValue("email");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Upload");
            row.createCell(1).setCellValue("Fixture");
            row.createCell(2).setCellValue("5551234567");
            row.createCell(3).setCellValue(email);
            workbook.write(output);
            workbookBytes = output.toByteArray();
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        fileHeaders.setContentDispositionFormData("file", "student-fixture.xlsx");
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        multipart.add("file", new HttpEntity<>(workbookBytes, fileHeaders));
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<Map> preview = http.exchange(
                "/student-import-export/preview", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);
        assertThat(preview.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map previewData = (Map) preview.getBody().get("data");
        assertThat(previewData).containsEntry("sheet", "Students")
                .containsEntry("total_rows", 1)
                .containsEntry("truncated", false)
                .containsEntry("required_fields", List.of("first_name", "last_name", "phone"));
        assertThat((List<String>) previewData.get("headers"))
                .containsExactly("first_name", "last_name", "phone", "email");

        ResponseEntity<Map> imported = http.exchange(
                "/students/uploadStudentExcel", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);
        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map importedData = (Map) imported.getBody().get("data");
        assertThat(importedData).containsEntry("total_rows", 1)
                .containsEntry("created_count", 1)
                .containsEntry("error_count", 0);
        Student persisted = students.findAllByOrganization_Id(organization.getId()).stream()
                .filter(row -> email.equals(row.getEmail())).findFirst().orElseThrow();
        assertThat(studentStandards.findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
                List.of(persisted.getId()), organization.getId(), fixture.academicYear().getId()))
                .hasSize(1);
    }

    @Test
    void flutterTeacherImportTemplateAndExportPersistUsersAndReturnExcelFiles() throws Exception {
        user.setRole("ADMIN");
        user = users.saveAndFlush(user);
        String email = UUID.randomUUID() + "@example.com";
        byte[] workbookBytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Teachers");
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("first_name");
            header.createCell(1).setCellValue("last_name");
            header.createCell(2).setCellValue("email");
            header.createCell(3).setCellValue("phone");
            header.createCell(4).setCellValue("role");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Imported");
            row.createCell(1).setCellValue("Teacher");
            row.createCell(2).setCellValue(email);
            row.createCell(3).setCellValue("5557771212");
            row.createCell(4).setCellValue("TEACHER");
            workbook.write(output);
            workbookBytes = output.toByteArray();
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        fileHeaders.setContentDispositionFormData("file", "teachers-fixture.xlsx");
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        multipart.add("file", new HttpEntity<>(workbookBytes, fileHeaders));
        HttpHeaders templateHeaders = new HttpHeaders();
        templateHeaders.setBearerAuth(headers.getFirst(HttpHeaders.AUTHORIZATION).substring("Bearer ".length()));
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<byte[]> template = http.exchange(
                "/teacher-import-export/template", HttpMethod.GET,
                new HttpEntity<>(templateHeaders), byte[].class);
        assertThat(template.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(template.getHeaders().getContentType().toString())
                .isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(template.getBody()).startsWith((byte) 'P', (byte) 'K');

        ResponseEntity<Map> imported = http.exchange(
                "/teacher-import-export/import", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);
        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map data = (Map) imported.getBody().get("data");
        assertThat(data).containsEntry("total_rows", 1)
                .containsEntry("created_count", 1)
                .containsEntry("error_count", 0);
        User persisted = users.findAllByOrganization_Id(organization.getId()).stream()
                .filter(row -> email.equals(row.getEmail())).findFirst().orElseThrow();
        assertThat(persisted.getRole()).isEqualTo("TEACHER");

        ResponseEntity<byte[]> exported = http.exchange(
                "/teacher-import-export/export", HttpMethod.GET,
                new HttpEntity<>(templateHeaders), byte[].class);
        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exported.getBody()).startsWith((byte) 'P', (byte) 'K');
    }

    @Test
    void flutterTeacherListProfileUpdateExitAndRejoinMatchNodeLifecycle() {
        user.setRole("ADMIN");
        user.setPermissions(List.of("VIEW_TEACHER", "EDIT_TEACHER", "DELETE_TEACHER"));
        user = users.saveAndFlush(user);
        User teacher = createTeacher(List.of("DELETE_TEACHER"));
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> listed = http.exchange(
                "/teachers", HttpMethod.GET, new HttpEntity<>(adminHeaders), Map.class);
        List<Map> listedTeachers = (List<Map>) listed.getBody().get("data");
        Map listedTeacher = listedTeachers.stream()
                .filter(row -> ((Number) row.get("id")).intValue() == teacher.getId())
                .findFirst().orElseThrow();
        assertThat(listedTeacher).containsEntry("email", teacher.getEmail())
                .containsEntry("teacher_profile", null);

        ResponseEntity<Map> detail = http.exchange(
                "/teachers/" + teacher.getId(), HttpMethod.GET,
                new HttpEntity<>(adminHeaders), Map.class);
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(detail.getBody().get("data")).isEqualTo(listedTeacher);

        Map<String, Object> profile = Map.of(
                "gender", "FEMALE",
                "date_of_birth", "1990-04-05",
                "address", "Fixture address",
                "joining_date", "2025-08-01",
                "is_active", true);
        ResponseEntity<Map> updated = http.exchange(
                "/teachers/" + teacher.getId(), HttpMethod.PUT,
                new HttpEntity<>(profile, adminHeaders), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map updatedData = (Map) updated.getBody().get("data");
        assertThat((Map) updatedData.get("teacher_profile"))
                .containsEntry("gender", "FEMALE")
                .containsEntry("date_of_birth", "1990-04-05")
                .containsEntry("address", "Fixture address")
                .containsEntry("joining_date", "2025-08-01");
        assertThat(teacherProfiles.findByUser_IdAndOrganization_Id(teacher.getId(), organization.getId()))
                .isPresent().get().satisfies(row -> {
                    assertThat(row.getGender()).isEqualTo("FEMALE");
                    assertThat(row.getAddress()).isEqualTo("Fixture address");
                });

        LoginResponse teacherLogin = login(teacher, PASSWORD).getBody();
        assertThat(refreshTokens.findByTokenAndRevokedFalse(teacherLogin.refreshToken())).isPresent();
        HttpHeaders teacherHeaders = new HttpHeaders();
        teacherHeaders.setBearerAuth(teacherLogin.accessToken());
        ResponseEntity<Map> selfExit = http.exchange(
                "/teachers/" + teacher.getId() + "/exit", HttpMethod.POST,
                new HttpEntity<>(Map.of("exit_date", "2026-12-01"), teacherHeaders), Map.class);
        assertThat(selfExit.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(selfExit.getBody().get("message")).isEqualTo("You cannot exit yourself");

        ResponseEntity<Map> exited = http.exchange(
                "/teachers/" + teacher.getId() + "/exit", HttpMethod.POST,
                new HttpEntity<>(Map.of("exit_date", "2026-12-01", "reason", "Fixture exit"), adminHeaders), Map.class);
        assertThat(exited.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(users.findById(teacher.getId()).orElseThrow().isActive()).isFalse();
        assertThat((Map) exited.getBody().get("data")).containsEntry("pending", Map.of());
        assertThat(teacherProfiles.findByUser_IdAndOrganization_Id(teacher.getId(), organization.getId()))
                .get().satisfies(row -> assertThat(row.getExitReason()).isEqualTo("Fixture exit"));
        assertThat(refreshTokens.findByTokenAndRevokedFalse(teacherLogin.refreshToken())).isEmpty();

        ResponseEntity<Map> rejoined = http.exchange(
                "/teachers/" + teacher.getId() + "/rejoin", HttpMethod.POST,
                new HttpEntity<>(adminHeaders), Map.class);
        assertThat(rejoined.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rejoined.getBody()).containsEntry("message", "Teacher rejoined");
        assertThat(users.findById(teacher.getId()).orElseThrow().isActive()).isTrue();
        assertThat(teacherProfiles.findByUser_IdAndOrganization_Id(teacher.getId(), organization.getId()))
                .get().satisfies(row -> {
                    assertThat(row.isActive()).isTrue();
                    assertThat(row.getExitDate()).isNull();
                });
    }

    @Test
    void teacherExitMergesDuplicateAssignmentsForReplacementLikeNode() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("DELETE_TEACHER"));
        user = users.saveAndFlush(user);
        User exiting = createTeacher(List.of());
        User replacement = createTeacher(List.of());
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Teacher handoff subject");
        subject = subjects.saveAndFlush(subject);
        TeacherStandardSubject oldAssignment = new TeacherStandardSubject();
        oldAssignment.setUser(exiting);
        oldAssignment.setOrganization(organization);
        oldAssignment.setAcademicYear(fixture.academicYear());
        oldAssignment.setStandard(fixture.standard());
        oldAssignment.setSubject(subject);
        oldAssignment.setType("SUBJECT");
        oldAssignment.setClassTeacher(false);
        teacherAssignments.saveAndFlush(oldAssignment);
        TeacherStandardSubject replacementAssignment = new TeacherStandardSubject();
        replacementAssignment.setUser(replacement);
        replacementAssignment.setOrganization(organization);
        replacementAssignment.setAcademicYear(fixture.academicYear());
        replacementAssignment.setStandard(fixture.standard());
        replacementAssignment.setSubject(subject);
        replacementAssignment.setType("SUBJECT");
        replacementAssignment.setClassTeacher(false);
        teacherAssignments.saveAndFlush(replacementAssignment);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> exited = http.exchange(
                "/teachers/" + exiting.getId() + "/exit", HttpMethod.POST,
                new HttpEntity<>(Map.of("replacement_user_id", replacement.getId()), headers), Map.class);

        assertThat(exited.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map data = (Map) exited.getBody().get("data");
        assertThat(data).containsEntry("assignments_moved", 0)
                .containsEntry("assignments_merged", 1);
        assertThat(teacherAssignments.findForUser(exiting.getId(), organization.getId())).isEmpty();
        assertThat(teacherAssignments.findForUser(replacement.getId(), organization.getId()))
                .singleElement().satisfies(row -> assertThat(row.getId()).isEqualTo(replacementAssignment.getId()));
    }

    @Test
    void flutterDeleteUserProtectsSelfAdminAndStaffHistoryAndDeletesCleanAccount() {
        user.setRole("ADMIN");
        user.setPermissions(List.of("DELETE_USER"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> self = http.exchange(
                "/users/delete?id=" + user.getId(), HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(self.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(self.getBody().get("message")).isEqualTo("You cannot delete yourself");

        User otherAdmin = createTeacher(List.of());
        otherAdmin.setRole("ADMIN");
        users.saveAndFlush(otherAdmin);
        ResponseEntity<Map> admin = http.exchange(
                "/users/delete?id=" + otherAdmin.getId(), HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(admin.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(admin.getBody().get("message")).isEqualTo("An admin cannot be deleted");

        User withHistory = createTeacher(List.of());
        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(withHistory);
        assignment.setOrganization(organization);
        assignment.setType("SUBJECT");
        assignment.setClassTeacher(false);
        teacherAssignments.saveAndFlush(assignment);
        ResponseEntity<Map> blocked = http.exchange(
                "/users/delete?id=" + withHistory.getId(), HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(blocked.getBody()).containsEntry("code", "HAS_HISTORY");
        assertThat((List<Map>) ((Map) blocked.getBody().get("data")).get("blockers"))
                .containsExactly(Map.of("label", "class/subject assignments", "count", 1));
        assertThat(users.findById(withHistory.getId())).isPresent();

        User clean = createTeacher(List.of());
        ResponseEntity<Map> deleted = http.exchange(
                "/users/delete?id=" + clean.getId(), HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(deleted.getBody()).containsEntry("success", true);
        assertThat(users.findById(clean.getId())).isEmpty();
    }

    @Test
    void timetableCancellationAllowsTheExitedTeacherOnTheWeeklySource() {
        TimetableFixture fixture = createTimetableFixture();
        User exitedTeacher = new User();
        exitedTeacher.setFirstName("Exited");
        exitedTeacher.setLastName("Teacher");
        exitedTeacher.setEmail(UUID.randomUUID() + "@example.com");
        exitedTeacher.setPassword(encoder.encode(PASSWORD));
        exitedTeacher.setOrganization(organization);
        exitedTeacher.setRole("TEACHER");
        exitedTeacher.setActive(false);
        exitedTeacher = users.saveAndFlush(exitedTeacher);
        Timetable weekly = saveTimetable(
                fixture, LocalTime.of(9, 0), LocalTime.of(10, 0), TimetablePeriodType.LECTURE);
        weekly.setUser(exitedTeacher);
        timetables.saveAndFlush(weekly);

        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<Map> response = http.exchange(
                "/timetables/upsert",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "standard_id", fixture.standard().getId(),
                        "user_id", exitedTeacher.getId(),
                        "specific_date", "2025-09-01",
                        "day_of_week", "MONDAY",
                        "start_time", "09:00",
                        "end_time", "10:00",
                        "type", "LECTURE",
                        "override_of_id", weekly.getId(),
                        "override_date", "2025-09-01",
                        "is_cancelled", true), headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> saved = (Map<String, Object>) response.getBody().get("data");
        assertThat(saved).containsEntry("is_cancelled", true);
    }

    @Test
    void rejectsTamperedExpiredAndWrongAudienceTokens() {
        String token = login(PASSWORD).getBody().accessToken();
        int signatureStart = token.lastIndexOf('.') + 1;
        char original = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart) + (original == 'A' ? 'B' : 'A') + token.substring(signatureStart + 1);
        assertThat(getProfile(tampered, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(getProfile(signedToken("test-api", Instant.now().minusSeconds(120)), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(getProfile(signedToken("wrong-api", Instant.now().plusSeconds(300)), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void deactivatedUserCannotLoginOrReuseTokenForProfile() {
        String token = login(PASSWORD).getBody().accessToken();
        user.setActive(false);
        users.saveAndFlush(user);
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(getProfile(token, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void jsonDefaultsPersistAndOrganizationDeletionIsSoft() {
        Organization saved = organizations.findById(organization.getId()).orElseThrow();
        assertThat(saved.getFeatures()).containsEntry("study_material", false);
        assertThat(saved.getExtraData()).containsEntry("custom", 42);
        assertThat(saved.getSubscriptionStatus()).isEqualTo(SubscriptionStatus.TRIAL);
        assertThat(saved.getPublicToken()).isNotBlank();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getTrial()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        User savedUser = users.findById(user.getId()).orElseThrow();
        assertThat(savedUser.getPermissions()).containsExactly("STUDY_MATERIAL_READ");
        assertThat(savedUser.getNotificationPreferences()).containsEntry("push_enabled", true);
        organization.setDeletedAt(java.time.Instant.now());
        organization.setActive(false);
        organizations.saveAndFlush(organization);
        assertThat(organizations.findById(organization.getId())).isPresent();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM organizations WHERE id = ? AND deleted_at IS NOT NULL",
                Integer.class, organization.getId())).isEqualTo(1);
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void emailUsesDynamicRecipientAndEscapedTemplateData() throws Exception {
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
        emailComponent.send("recipient@example.com", "Welcome", "mail/welcome",
                Map.of("name", "<Demo>", "organizationName", "Example School"));
        verify(mailSender).send(message);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("recipient@example.com");
        assertThat(message.getSubject()).isEqualTo("Welcome");
        assertThat(message.getContent().toString()).contains("&lt;Demo&gt;", "Example School");
    }

    @Test
    void pdfTemplateRendererSubstitutesEscapedData() {
        String html = pdfComponent.renderHtml("<p th:text=\"${name}\">Placeholder</p>",
                Map.of("name", "<School>"));
        assertThat(html).contains("&lt;School&gt;").doesNotContain("Placeholder");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "RUN_PDF_TEST", matches = "true")
    void playwrightGeneratesActualPdf() {
        byte[] pdf = pdfComponent.generate("<html><body><h1 th:text=\"${name}\">Name</h1></body></html>",
                Map.of("name", "Example School"));
        assertThat(pdf.length).isGreaterThan(1000);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private String signedToken(String audience, Instant expiry) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("test-issuer").audience(List.of(audience))
                .subject(user.getId().toString()).issuedAt(expiry.minusSeconds(600)).expiresAt(expiry).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private ResponseEntity<LoginResponse> login(String password) {
        return login(user, password);
    }

    private ResponseEntity<LoginResponse> login(User loginUser, String password) {
        return http.postForEntity(
                "/auth/login",
                new LoginRequest(loginUser.getEmail(), password, organization.getId()),
                LoginResponse.class);
    }

    private User createTeacher(List<Object> permissions) {
        User teacher = new User();
        teacher.setFirstName("Scoped");
        teacher.setLastName("Teacher");
        teacher.setEmail(UUID.randomUUID() + "@example.com");
        teacher.setPassword(encoder.encode(PASSWORD));
        teacher.setOrganization(organization);
        teacher.setRole("TEACHER");
        teacher.setPermissions(permissions);
        return users.saveAndFlush(teacher);
    }

    private Student createStudent(String name, String email) {
        Student student = new Student();
        student.setOrganization(organization);
        student.setFirstName(name);
        student.setLastName("Student");
        student.setEmail(email);
        student.setPhone("5551234567");
        student.setAdmissionDate(LocalDate.now());
        student.setStatus("ACTIVE");
        student.setActive(true);
        return students.saveAndFlush(student);
    }

    private void addStudentToStandard(Student student, TimetableFixture fixture) {
        StudentStandard mapping = new StudentStandard();
        mapping.setStudent(student);
        mapping.setStandard(fixture.standard());
        mapping.setAcademicYear(fixture.academicYear());
        mapping.setOrganization(organization);
        studentStandards.saveAndFlush(mapping);
    }

    private ResponseEntity<Map> getStudentList(String token) {
        return getStudentList(token, null, null);
    }

    private ResponseEntity<Map> getStudentList(String token, Integer page, Integer limit) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        String path = "/students";
        if (page != null && limit != null) path += "?page=" + page + "&limit=" + limit;
        return http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
    }

    private ResponseEntity<Map> postTimetable(String token, Map<String, Object> entry) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(
                "/timetables/upsert",
                HttpMethod.POST,
                new HttpEntity<>(entry, headers),
                Map.class);
    }

    private TimetableFixture createTimetableFixture() {
        AcademicYear year = new AcademicYear();
        year.setOrganization(organization);
        year.setName("2025-2026");
        year.setStartDate(LocalDate.of(2025, 7, 1));
        year.setEndDate(LocalDate.of(2026, 6, 30));
        year.setCurrent(true);
        year = academicYears.saveAndFlush(year);
        organization.setCurrentAcademicYear(year);
        organizations.saveAndFlush(organization);

        Standard standard = new Standard();
        standard.setOrganization(organization);
        standard.setAcademicYear(year);
        standard.setClassName("Test");
        standard.setSection("A");
        standard = standards.saveAndFlush(standard);
        return new TimetableFixture(year, standard);
    }

    private Timetable saveTimetable(
            TimetableFixture fixture, LocalTime start, LocalTime end, TimetablePeriodType type) {
        Timetable timetable = new Timetable();
        timetable.setOrganization(organization);
        timetable.setAcademicYear(fixture.academicYear());
        timetable.setStandard(fixture.standard());
        timetable.setDayOfWeek(TimetableDay.MONDAY);
        timetable.setStartTime(start);
        timetable.setEndTime(end);
        timetable.setType(type);
        timetable.setActive(true);
        return timetables.saveAndFlush(timetable);
    }

    private ResponseEntity<Map> postTimetableBulk(
            String token, Integer standardId, List<Map<String, Object>> entries) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(
                "/timetables/bulk-upsert",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "standard_id", standardId,
                        "entries", entries,
                        "continue_on_error", true), headers),
                Map.class);
    }

    private record TimetableFixture(AcademicYear academicYear, Standard standard) {}

    private <T> ResponseEntity<T> getProfile(String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange("/users/me", HttpMethod.GET, new HttpEntity<>(headers), type);
    }
}
