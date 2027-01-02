package com.ellifo.backend;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.entity.DocTemplate;
import com.ellifo.backend.entity.GeneratedDocument;
import com.ellifo.backend.constants.GeneratedDocumentStatus;
import com.ellifo.backend.entity.RefreshToken;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.AcademicYearStatus;
import com.ellifo.backend.entity.AcademicPlanner;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Timetable;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.OnlineTest;
import com.ellifo.backend.entity.OnlineTestQuestion;
import com.ellifo.backend.entity.OnlineTestOption;
import com.ellifo.backend.entity.Attendance;
import com.ellifo.backend.entity.SubjectAttendance;
import com.ellifo.backend.entity.Homework;
import com.ellifo.backend.entity.HomeworkSubmission;
import com.ellifo.backend.entity.Exam;
import com.ellifo.backend.entity.Enquiry;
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
import com.ellifo.backend.constants.ExamType;
import com.ellifo.backend.constants.ExamStatus;
import com.ellifo.backend.constants.HomeworkStatus;
import com.ellifo.backend.constants.HomeworkSubmissionType;
import com.ellifo.backend.constants.EnquirySource;
import com.ellifo.backend.constants.EnquiryStatus;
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
import com.ellifo.backend.repository.EnquiryRepository;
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
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
                "app.family-upload-dir=target/test-uploads/family",
                "app.academic-planner-upload-dir=target/test-uploads/planner",
                "app.storage.organization-assets-dir=target/test-organization-assets",
                "app.storage.signature-dir=target/test-signatures"})
@ActiveProfiles("test")
class ApplicationIntegrationTest {
    @Autowired TestRestTemplate http;
    @LocalServerPort int localPort;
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
    @Autowired com.ellifo.backend.repository.StudentSubjectRepository studentSubjectRows;
    @Autowired HomeworkRepository homeworks;
    @Autowired HomeworkSubmissionRepository homeworkSubmissions;
    @Autowired AdmissionRepository admissions;
    @Autowired EnquiryRepository enquiries;
    @Autowired com.ellifo.backend.service.OrganizationAssetStorageService organizationAssets;
    @Autowired com.ellifo.backend.repository.ContactEnquiryRepository contactEnquiries;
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
    @Autowired com.ellifo.backend.repository.StudyMaterialRepository studyMaterials;
    @Autowired com.ellifo.backend.repository.ReportCardConfigurationRepository reportCardConfigurations;
    @Autowired com.ellifo.backend.repository.DocTemplateRepository docTemplates;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired com.ellifo.backend.repository.OtpRepository otps;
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
        organization.setSlug("example-school");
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
        assertThat(http.getForEntity("/api/users/me", String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginSchoolDropdownListsActiveSchoolsAndRegistrationRendersThreeSteps() {
        Organization active = new Organization(); active.setName("North Hill School"); active.setActive(true);
        active = organizations.saveAndFlush(active);
        Organization inactive = new Organization(); inactive.setName("Inactive school fixture"); inactive.setActive(false);
        organizations.saveAndFlush(inactive);
        Organization deleted = new Organization(); deleted.setName("Deleted school fixture"); deleted.setActive(true);
        deleted.setDeletedAt(java.time.Instant.now()); organizations.saveAndFlush(deleted);
        var login = http.getForEntity("/login", String.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login.getBody()).contains("name=\"organizationId\"", "North Hill School", "value=\"" + active.getId() + "\"")
                .doesNotContain("Inactive school fixture", "Deleted school fixture", "Organization ID");
        var registration = http.getForEntity("/register", String.class);
        assertThat(registration.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(registration.getBody()).contains("data-registration-step=\"0\"", "data-registration-step=\"1\"",
                "data-registration-step=\"2\"", "registration-story", "data-registration-next", "data-registration-back", "data-register-verify-otp");
    }

    @Test
    void productLoginAndRegistrationPagesRenderWithSameAppApiRoutes() throws Exception {
        ResponseEntity<String> login = http.getForEntity("/product/login", String.class);
        ResponseEntity<String> registration = http.getForEntity("/product/register", String.class);
        ResponseEntity<String> directLogin = http.getForEntity("/login", String.class);
        ResponseEntity<String> directRegistration = http.getForEntity("/register", String.class);
        HttpHeaders browserHeaders = new HttpHeaders();
        browserHeaders.setAccept(List.of(MediaType.TEXT_HTML));
        ResponseEntity<String> dashboard = http.exchange("/dashboard", HttpMethod.GET,
                new HttpEntity<>(browserHeaders), String.class);
        ResponseEntity<String> legacyDashboard = http.exchange("/product/dashboard", HttpMethod.GET,
                new HttpEntity<>(browserHeaders), String.class);
        ResponseEntity<String> assets = http.getForEntity("/product/assets/shared/product.css", String.class);
        ResponseEntity<String> controls = http.getForEntity("/product/assets/shared/product-controls.css", String.class);
        ResponseEntity<byte[]> authBackground = http.getForEntity("/product/assets/auth/flutter-auth-background.png", byte[].class);
        ResponseEntity<byte[]> googleLogo = http.getForEntity("/product/assets/auth/google.png", byte[].class);
        ResponseEntity<String> moduleScript = http.getForEntity(
                "/product/page-assets/shared/product-page-runtime.js", String.class);
        ResponseEntity<String> bootstrapIcons = http.getForEntity(
                "/_static/bootstrap-icons/1.13.2/font/bootstrap-icons.min.css", String.class);
        ResponseEntity<String> apiHealth = http.getForEntity("/api/auth/health", String.class);
        ResponseEntity<String> publicCountries = http.getForEntity("/api/public/locations/countries", String.class);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login.getBody())
                .contains("Sign in to Ellifo", "data-api-url=\"/api/auth/login\"", "data-password-toggle", "data-google-signin", "Real-Time Campus Pulse", "/product/assets/auth/google.png");
        assertThat(registration.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(registration.getBody())
                .contains("digital campus", "data-api-url=\"/api/auth/register\"", "enrollmentTier", "udiseCode", "data-register-send-otp", "Master Administrator Credentials", "product-controls.css", "auth.css", "auth.js", "data-country-select", "data-state-select", "data-phone-code-select", "value=\"SCHOOL\"", "value=\"VOCATIONAL\"", "value=\"DISTRICT\"", "value=\"tier-1\"", "value=\"tier-2\"", "Estimated Student Enrollment", "registration-testimonial", "Privacy Policy");
        assertThat(directLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(directLogin.getBody()).contains("Sign in to Ellifo");
        assertThat(directRegistration.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(directRegistration.getBody()).contains("digital campus");
        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(dashboard.getBody()).contains("Sign in to Ellifo");
        assertThat(legacyDashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(legacyDashboard.getBody()).contains("Sign in to Ellifo");
        assertThat(assets.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(assets.getBody()).contains("--teal", "/product/assets/auth/flutter-auth-background.png");
        assertThat(controls.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(controls.getBody()).contains("appearance: none", "border-radius: 12px", "background-position: right 14px center", "#0b8177", "/webjars/bootstrap/5.3.8/css/bootstrap.min.css");
        assertThat(authBackground.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(authBackground.getBody()).isNotEmpty();
        assertThat(googleLogo.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(googleLogo.getBody()).isNotEmpty();
        assertThat(moduleScript.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(bootstrapIcons.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(bootstrapIcons.getBody()).contains(".bi-house");
        assertThat(publicCountries.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(publicCountries.getBody()).contains("India", "iso2");
        assertThat(apiHealth.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(apiHealth.getBody()).contains("UP");
        assertThat(http.getForEntity("/api/users/me", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

    }

    @Test
    void productLoginSessionOpensDashboardAtUnprefixedUrl() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        Timetable timetable = new Timetable();
        timetable.setOrganization(organization);
        timetable.setAcademicYear(fixture.academicYear());
        timetable.setStandard(fixture.standard());
        timetable.setUser(user);
        timetable.setSpecificDate(LocalDate.now());
        timetable.setDayOfWeek(TimetableDay.valueOf(LocalDate.now().getDayOfWeek().name()));
        timetable.setStartTime(LocalTime.of(9, 0));
        timetable.setEndTime(LocalTime.of(9, 45));
        timetable.setPeriodName("Dashboard HTML fixture period");
        timetable.setActive(true);
        timetables.saveAndFlush(timetable);

        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient browser = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        URI base = URI.create("http://localhost:" + localPort);
        HttpResponse<String> loginPage = browser.send(
                HttpRequest.newBuilder(base.resolve("/login")).header("Accept", "text/html").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(loginPage.statusCode()).isEqualTo(200);
        assertThat(loginPage.body()).contains("data-api-url=\"/api/auth/login\"");

        ResponseEntity<LoginResponse> authenticated = login(PASSWORD);
        assertThat(authenticated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(authenticated.getBody()).isNotNull();
        String sessionJson = objectMapper.writeValueAsString(
                Map.of("token", authenticated.getBody().accessToken(), "remember_me", false));
        HttpResponse<String> session = browser.send(
                HttpRequest.newBuilder(base.resolve("/session"))
                        .header("Accept", "application/json")
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(sessionJson)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(session.statusCode()).isEqualTo(200);
        assertThat(session.body()).contains("\"redirect\":\"/dashboard\"");
        String sessionCookie = cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> "JSESSIONID".equals(cookie.getName())).map(java.net.HttpCookie::getValue)
                .findFirst().orElseThrow();
        HttpResponse<String> dashboard = browser.send(
                HttpRequest.newBuilder(base.resolve("/dashboard")).header("Accept", "text/html")
                        .header("Cookie", "JSESSIONID=" + sessionCookie).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(dashboard.statusCode())
                .as("redirect=%s cookieNames=%s",
                        dashboard.headers().firstValue("location").orElse("none"),
                        cookies.getCookieStore().getCookies().stream().map(java.net.HttpCookie::getName).toList())
                .isEqualTo(200);
        assertThat(dashboard.body()).contains("Dashboard", "Your school at a glance", "product-shell.css",
                "dashboard.css", "dashboard.js", "dashboard-view", "data-dashboard-metrics",
                "data-dashboard-activity", "Classes", "Subjects", "Teacher Leave", "Students",
                "Class Attendance", "Timetable", "Study Material", "Syllabus Library", "Lesson Plans",
                "Assessments", "Events &amp; Announcements", "Fee Management", "Transport", "Documents",
                "Access Control", "data-sidebar-toggle", "nav-group-toggle");
        assertThat(dashboard.body()).contains("href=\"/classes\"", "href=\"/subjects/manage\"")
                .contains("class=\"profile-menu\"", "Account details", user.getEmail(), "Log out")
                .doesNotContain("sidebar-account");
        Subject classPageSubject = new Subject();
        classPageSubject.setOrganization(organization);
        classPageSubject.setAcademicYear(fixture.academicYear());
        classPageSubject.setStandard(fixture.standard());
        classPageSubject.setName("Fixture Math");
        subjects.saveAndFlush(classPageSubject);
        TeacherStandardSubject classTeacherAssignment = new TeacherStandardSubject();
        classTeacherAssignment.setUser(user);
        classTeacherAssignment.setOrganization(organization);
        classTeacherAssignment.setAcademicYear(fixture.academicYear());
        classTeacherAssignment.setStandard(fixture.standard());
        classTeacherAssignment.setType("CLASS_TEACHER");
        classTeacherAssignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(classTeacherAssignment);
        TeacherStandardSubject subjectTeacherAssignment = new TeacherStandardSubject();
        subjectTeacherAssignment.setUser(user);
        subjectTeacherAssignment.setOrganization(organization);
        subjectTeacherAssignment.setAcademicYear(fixture.academicYear());
        subjectTeacherAssignment.setStandard(fixture.standard());
        subjectTeacherAssignment.setSubject(classPageSubject);
        subjectTeacherAssignment.setType("SUBJECT_TEACHER");
        subjectTeacherAssignment.setClassTeacher(false);
        teacherAssignments.saveAndFlush(subjectTeacherAssignment);
        HttpResponse<String> classesPage = browser.send(
                HttpRequest.newBuilder(base.resolve("/classes")).header("Accept", "text/html")
                        .header("Cookie", "JSESSIONID=" + sessionCookie).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(classesPage.statusCode()).as("class page response: %s", classesPage.body()).isEqualTo(200);
        assertThat(classesPage.body()).contains("Class and subject setup", "data-class-grid",
                "expanded", "Fixture Math", "data-class-tab=\"teachers\"",
                "Search class, section or stream...", "Manage subjects", "Class teacher")
                .doesNotContain("No subjects assigned", "Â·", "â†", "Ã—");
        HttpResponse<String> subjectsPage = browser.send(
                HttpRequest.newBuilder(base.resolve("/subjects/manage")).header("Accept", "text/html")
                        .header("Cookie", "JSESSIONID=" + sessionCookie).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(subjectsPage.statusCode()).isEqualTo(200);
        assertThat(subjectsPage.body()).contains("Subjects", "data-subject-rows", "Add Subject",
                "Fixture Math", user.getFirstName() + " " + user.getLastName());
        assertThat(subjectsPage.body()).contains("href=\"/subjects/manage\"");

        ResponseEntity<String> productShellCss = http.getForEntity("/product/assets/shared/product-shell.css", String.class);
        assertThat(productShellCss.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(productShellCss.getBody()).contains("font-family: Inter", "sidebar.collapsed", "@media (max-width: 1023px)", ".profile-popover", ".profile-logout");

        String csrfToken = "test-token";

        HttpResponse<String> logout = browser.send(
                HttpRequest.newBuilder(base.resolve("/logout"))
                        .header("Accept", "text/html")
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("X-CSRF-TOKEN", csrfToken)
                        .header("Cookie", "JSESSIONID=" + sessionCookie)
                        .POST(HttpRequest.BodyPublishers.ofString("_csrf=" + csrfToken))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(logout.statusCode()).isEqualTo(302);
        assertThat(logout.headers().firstValue("location"))
                .hasValueSatisfying(location -> assertThat(location).endsWith("/login?logout"));
        HttpResponse<String> afterLogout = browser.send(
                HttpRequest.newBuilder(base.resolve("/dashboard")).header("Accept", "text/html")
                        .header("Cookie", "JSESSIONID=" + sessionCookie).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(afterLogout.statusCode()).isEqualTo(302);
        assertThat(afterLogout.headers().firstValue("location"))
                .hasValueSatisfying(location -> assertThat(location).endsWith("/login"));
    }

    @Test
    void classDetailsShowsOnlyTheSelectedClassAndRejectsUnknownClasses() {
        TimetableFixture fixture = createTimetableFixture();
        Subject elective = new Subject();
        elective.setOrganization(organization);
        elective.setAcademicYear(fixture.academicYear());
        elective.setStandard(fixture.standard());
        elective.setName("Class Optional Art");
        elective.setElective(true);
        elective = subjects.saveAndFlush(elective);
        User secondTeacher = createTeacher(List.of());
        for (User assignedTeacher : List.of(user, secondTeacher)) {
            TeacherStandardSubject assignment = new TeacherStandardSubject();
            assignment.setUser(assignedTeacher);
            assignment.setOrganization(organization);
            assignment.setAcademicYear(fixture.academicYear());
            assignment.setStandard(fixture.standard());
            assignment.setSubject(elective);
            assignment.setType("SUBJECT_TEACHER");
            teacherAssignments.saveAndFlush(assignment);
        }
        Student classStudent = createStudent("ClassDetailStudent", "class-detail@example.com");
        addStudentToStandard(classStudent, fixture);
        createStudent("UnassignedStudent", "unassigned-detail@example.com");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        ResponseEntity<String> classesPage = http.exchange("/classes", HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(classesPage.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(classesPage.getBody()).contains("href=\"/classes/" + fixture.standard().getId() + "\"");
        ResponseEntity<String> details = http.exchange("/classes/" + fixture.standard().getId(),
                HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertThat(details.getStatusCode()).as("class details: %s", details.getBody()).isEqualTo(HttpStatus.OK);
        if (Boolean.getBoolean("ellifo.class.preview")) {
            try {
                java.nio.file.Path preview = java.nio.file.Path.of("target/class-workspace-preview.html");
                java.nio.file.Files.writeString(preview, details.getBody());
            } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
        }
        assertThat(details.getBody()).contains("class-detail-page", "ClassDetailStudent", "data-class-switcher",
                "data-class-tab=\"students\"", "data-class-tab=\"import-export\"",
                "data-class-tab=\"add-student\"", "data-class-tab=\"optional-subjects\"", "Class Optional Art",
                "data-student-record-form", "data-class-elective-list", "class-electives.js", "student-record.js", "class-details.css", "class-page-sidebar", "class-page-menu",
                "data-success-url=\"/classes/" + fixture.standard().getId() + "?tab=students&amp;saved=1\"",
                "href=\"/students/" + classStudent.getId() + "/view\"")
                .doesNotContain("UnassignedStudent", "data-class-search", "class-back-link", "class-detail-navigation", "class-detail-quick-add", ">Manage subjects</a>", "data-class-side-tab", "Current class sections");
        assertThat(details.getBody()).contains("data-open-subject-form", "data-subject-dialog", "subject-dialog.js", "subject-dialog.css",
                "data-default-class-id=\"" + fixture.standard().getId() + "\"");
        assertThat(details.getBody()).containsPattern("<option[^>]*value=\"" + fixture.standard().getId()
                + "\"[^>]*selected=\"selected\"");
        assertThat(details.getBody()).contains("href=\"/templates/id-cards?classId=" + fixture.standard().getId() + "\"", "ID Card Generation");
        assertThat(details.getBody().indexOf("data-id-card-generation"))
                .isLessThan(details.getBody().indexOf("data-class-tab=\"details\""));
        assertThat(details.getBody()).contains("teacher-chips.css", "teacher-chip-avatar", "Scoped Teacher", "Demo Admin")
                .doesNotContain("CLASS WORKSPACE", "class-detail-eyebrow");
        assertThat(details.getBody().split("class=\"teacher-chip\"", -1)).hasSize(3);
        ResponseEntity<String> subjectDirectory = http.exchange("/subjects/manage", HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(subjectDirectory.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(subjectDirectory.getBody()).contains("teacher-chips.css", "teacher-chip-avatar", "Scoped Teacher", "Demo Admin");
        ResponseEntity<String> missing = http.exchange("/classes/2147483647", HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        Organization otherSchool = new Organization();
        otherSchool.setName("Other school");
        otherSchool = organizations.saveAndFlush(otherSchool);
        Standard foreignClass = new Standard();
        foreignClass.setOrganization(otherSchool);
        foreignClass.setClassName("Foreign class");
        foreignClass.setSection("A");
        foreignClass = standards.saveAndFlush(foreignClass);
        ResponseEntity<String> inaccessible = http.exchange("/classes/" + foreignClass.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertThat(inaccessible.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void reportCardPagesBelongToAssessmentsNavigation() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        for (String path : List.of("/templates/report-cards", "/templates/report-cards/lms-generation")) {
            ResponseEntity<String> response = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(response.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            String html = response.getBody();
            int assessments = html.indexOf(">Assessments</span");
            int reportCards = html.indexOf("href=\"/templates/report-cards\"");
            int documents = html.indexOf(">Documents</span");
            assertThat(assessments).isGreaterThan(0);
            assertThat(reportCards).isBetween(assessments, documents);
            assertThat(html.substring(0, assessments)).endsWith("<span class=\"nav-label\"");
            assertThat(html.substring(html.lastIndexOf("<div", assessments), assessments))
                    .contains("aria-expanded=\"true\"");
            assertThat(html.split("href=\"/templates/report-cards\"", -1)).hasSize(2);
        }
    }

    @Test
    void publicEnrollmentFormsShowBrandingAndAcceptUnauthenticatedSubmissions() throws Exception {
        String token = UUID.randomUUID().toString();
        TimetableFixture classFixture = createTimetableFixture();
        Organization otherSchool = new Organization();
        otherSchool.setName("Other school");
        organizations.saveAndFlush(otherSchool);
        Standard foreignClass = new Standard();
        foreignClass.setOrganization(otherSchool);
        foreignClass.setClassName("Foreign class");
        standards.saveAndFlush(foreignClass);
        Standard oldClass = new Standard();
        oldClass.setOrganization(organization);
        oldClass.setClassName("Old class");
        standards.saveAndFlush(oldClass);
        byte[] logo = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3};
        String filename = organizationAssets.store(organization.getId(), "logo",
                new org.springframework.mock.web.MockMultipartFile("file", "school.png", "image/png", logo));
        try {
            organization.setPublicToken(token);
            organization.setLogoUrl("/api/organizations/assets/logo/" + filename);
            organizations.saveAndFlush(organization);
            for (String kind : List.of("enquiry", "admission")) {
                ResponseEntity<String> page = http.getForEntity("/public/" + kind + "/" + token + "/form", String.class);
                assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(page.getBody()).contains("id=\"school-logo\"", "id=\"school-name\"", "student-record-form",
                        "/product/page-assets/enrollment/public-form.css", "/product/page-assets/enrollment/public-form.js");
                ResponseEntity<Map> data = http.getForEntity("/public/" + kind + "/" + token, Map.class);
                assertThat(data.getStatusCode()).isEqualTo(HttpStatus.OK);
                Map<String, Object> form = (Map<String, Object>) data.getBody().get("data");
                assertThat((Map<String, Object>) form.get("organization"))
                        .containsEntry("name", organization.getName()).containsEntry("logo_url", organization.getLogoUrl());
                if ("admission".equals(kind)) {
                    List<Map<String, Object>> fields = (List<Map<String, Object>>) form.get("fields");
                    Map<String, Object> applied = fields.stream()
                            .filter(field -> "class_applied".equals(field.get("name"))).findFirst().orElseThrow();
                    assertThat(applied).containsEntry("type", "select");
                    assertThat((List<String>) applied.get("options"))
                            .containsExactly(classFixture.standard().getDisplayLabel());
                }
            }
            ResponseEntity<byte[]> image = http.getForEntity("/public/school/" + token + "/logo", byte[].class);
            assertThat(image.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(image.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
            assertThat(image.getBody()).isEqualTo(logo);
            assertThat(http.getForEntity("/public/school/missing-token/logo", String.class).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            for (String asset : List.of("/product/page-assets/enrollment/public-form.css", "/product/page-assets/enrollment/public-form.js",
                    "/product/page-assets/students/student-form.css")) {
                ResponseEntity<String> resource = http.getForEntity(asset, String.class);
                assertThat(resource.getStatusCode()).as(asset).isEqualTo(HttpStatus.OK);
                assertThat(resource.getBody()).as(asset).isNotBlank();
                if (asset.endsWith("public-form.js")) {
                    assertThat(resource.getHeaders().getContentType().toString()).contains("javascript");
                    assertThat(resource.getBody()).contains("renderFields", "brandSchool");
                } else if (asset.endsWith("public-form.css")) {
                    assertThat(resource.getHeaders().getContentType().toString()).contains("text/css");
                    assertThat(resource.getBody()).contains(".public-enrollment-page", "[hidden]");
                }
            }
            ResponseEntity<Map> submitted = http.postForEntity("/public/enquiry/" + token,
                    Map.of("first_name", "Public", "last_name", "Family", "phone", "9876543210"), Map.class);
            assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(enquiries.findAllByOrganizationId(organization.getId()))
                    .anySatisfy(saved -> assertThat(saved.getFirstName()).isEqualTo("Public"));
            ResponseEntity<Map> admission = http.postForEntity("/public/admission/" + token,
                    Map.of("first_name", "Applicant", "last_name", "Family", "phone", "9876543210",
                            "date_of_birth", "2020-01-01", "gender", "FEMALE", "class_applied", "Class 1",
                            "parent_name", "Guardian", "parent_phone", "9876543211"), Map.class);
            assertThat(admission.getStatusCode()).isEqualTo(HttpStatus.OK);
        } finally {
            java.nio.file.Files.deleteIfExists(organizationAssets.load(organization.getId(), "logo", filename).getFile().toPath());
        }
    }

    @Test
    void feeAssignmentUsesPageHeadingInsteadOfGenericListToolbar() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        ResponseEntity<String> page = http.exchange("/fee/assign", HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).contains("fee-assignment-heading", "<h1>Assign fees</h1>",
                "data-module-refresh", "data-fee-student-search", "data-module-dialog-save")
                .doesNotContain("ui-list-toolbar", "data-module-export", "data-module-add", "Search records...");
    }

    @Test
    void apiPrefixedTeacherLeaveRequestWithoutBearerTokenReturnsUnauthorized() {
        ResponseEntity<String> response = http.getForEntity(
                "/api/teacher-leaves?page=1&limit=10", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void deletingClassWithTimetableReturnsConflictAndPreservesBothRows() {
        TimetableFixture fixture = createTimetableFixture();
        Timetable timetable = saveTimetable(
                fixture, LocalTime.of(9, 0), LocalTime.of(9, 45), TimetablePeriodType.LECTURE);
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> response = http.exchange(
                "/standards/" + fixture.standard().getId(),
                HttpMethod.DELETE,
                new HttpEntity<>(headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody())
                .containsEntry("success", false)
                .containsEntry(
                        "message",
                        "Class cannot be deleted while timetable or attendance records are linked to it");
        assertThat(standards.findById(fixture.standard().getId())).isPresent();
        assertThat(timetables.findById(timetable.getId())).isPresent();
    }

    @Test
    void deletingUnusedClassReturnsResponseAndRemovesClassRow() {
        TimetableFixture fixture = createTimetableFixture();
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> response = http.exchange(
                "/standards/" + fixture.standard().getId(),
                HttpMethod.DELETE,
                new HttpEntity<>(headers),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("success", true);
        assertThat((Map<String, Object>) response.getBody().get("data"))
                .containsEntry("subjects_deleted", 0);
        assertThat(standards.findById(fixture.standard().getId())).isEmpty();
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

        for (String restrictedRole : List.of("STUDENT", "PARENT")) {
            user.setRole(restrictedRole);
            user.setPermissions(List.of("VIEW_LESSON_PLAN"));
            users.saveAndFlush(user);
            HttpHeaders restrictedHeaders = new HttpHeaders();
            restrictedHeaders.setBearerAuth(login(user, PASSWORD).getBody().accessToken());

            ResponseEntity<Map> deniedCreate = http.exchange("/lesson-plans", HttpMethod.POST,
                    new HttpEntity<>(createBody, restrictedHeaders), Map.class);
            ResponseEntity<Map> deniedUpdate = http.exchange("/lesson-plans/" + planId, HttpMethod.PUT,
                    new HttpEntity<>(Map.of("title", "Unauthorized fixture update"), restrictedHeaders), Map.class);
            ResponseEntity<Map> deniedDelete = http.exchange("/lesson-plans/" + planId, HttpMethod.DELETE,
                    new HttpEntity<>(restrictedHeaders), Map.class);

            assertThat(deniedCreate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(deniedUpdate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(deniedDelete.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(lessonPlans.findById(planId)).get()
                    .satisfies(row -> assertThat(row.getTitle()).isEqualTo("Updated Flutter lesson fixture"));
        }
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

        ResponseEntity<Map> studentResults = http.exchange("/skill-results/student/" + student.getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(studentResults.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) studentResults.getBody().get("data")).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("student_id", student.getId())
                        .containsEntry("skill_id", skillId).containsEntry("comment", "Fixture score"));

        ResponseEntity<Map> bulk = http.exchange("/skill-results/bulk-record", HttpMethod.POST,
                new HttpEntity<>(Map.of("results", List.of(Map.of("student_id", student.getId(),
                        "skill_id", skillId, "term", "Term 2", "value", "5",
                        "comment", "Bulk fixture score", "data", Map.of("rubric", "excellent")))), headers), Map.class);
        assertThat(bulk.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) bulk.getBody().get("count")).intValue()).isEqualTo(1);
        assertThat((List<Map>) bulk.getBody().get("data")).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("student_id", student.getId())
                        .containsEntry("skill_id", skillId).containsEntry("term", "Term 2")
                        .containsEntry("value", "5").containsEntry("comment", "Bulk fixture score"));
        assertThat(skillResults.findAllByOrganizationId(organization.getId())).hasSize(2);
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
    void flutterPasswordResetOtpRequestVerifyAndResetPersistContract() throws Exception {
        var message = new jakarta.mail.internet.MimeMessage((jakarta.mail.Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);
        ResponseEntity<Map> sent = http.exchange("/auth/send-otp", HttpMethod.POST,
                new HttpEntity<>(Map.of("email", user.getEmail(), "type", "PASSWORD_RESET"), new HttpHeaders()), Map.class);
        assertThat(sent.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(sent.getBody()).containsEntry("success", true).containsEntry("message", "OTP sent to your email.");
        com.ellifo.backend.entity.Otp otp = otps.findAll().stream()
                .filter(row -> row.getEmail().equalsIgnoreCase(user.getEmail()))
                .max(java.util.Comparator.comparing(com.ellifo.backend.entity.Otp::getCreatedAt)).orElseThrow();
        assertThat(otp.getOtpType()).isEqualTo("PASSWORD_RESET");
        assertThat(otp.isUsed()).isFalse();

        ResponseEntity<Map> verified = http.exchange("/auth/verify-otp", HttpMethod.POST,
                new HttpEntity<>(Map.of("email", user.getEmail(), "otp", otp.getCode()), new HttpHeaders()), Map.class);
        assertThat(verified.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(verified.getBody()).containsEntry("success", true);

        ResponseEntity<Map> reset = http.exchange("/auth/reset-password", HttpMethod.POST,
                new HttpEntity<>(Map.of("email", user.getEmail(), "otp", otp.getCode(),
                        "newPassword", "fixture-reset-password"), new HttpHeaders()), Map.class);
        assertThat(reset.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reset.getBody()).containsEntry("success", true);
        assertThat(users.findById(user.getId())).isPresent().get().satisfies(row ->
                assertThat(encoder.matches("fixture-reset-password", row.getPassword())).isTrue());
        assertThat(otps.findById(otp.getId())).isPresent().get().satisfies(row -> assertThat(row.isUsed()).isTrue());
    }

    @Test
    void passwordResetTargetsSelectedSchoolWhenEmailIsShared() throws Exception {
        Organization otherSchool = new Organization();
        otherSchool.setName("Other School");
        otherSchool.setSlug("reset-" + UUID.randomUUID());
        otherSchool = organizations.saveAndFlush(otherSchool);
        User other = new User();
        other.setFirstName("Other");
        other.setLastName("Admin");
        other.setEmail(user.getEmail());
        other.setPassword(encoder.encode(PASSWORD));
        other.setOrganization(otherSchool);
        other = users.saveAndFlush(other);
        when(mailSender.createMimeMessage()).thenReturn(
                new jakarta.mail.internet.MimeMessage((jakarta.mail.Session) null));

        Map ambiguous = http.postForObject("/auth/send-otp",
                Map.of("email", user.getEmail()), Map.class);
        assertThat(ambiguous).containsEntry("success", false);
        Map sent = http.postForObject("/auth/send-otp", Map.of("email", user.getEmail(),
                "organization_id", otherSchool.getId()), Map.class);
        assertThat(sent).containsEntry("success", true);
        var otp = otps.findAll().stream().filter(row -> row.getEmail().equals(user.getEmail()))
                .findFirst().orElseThrow();
        Map wrongSchool = http.postForObject("/auth/reset-password", Map.of("email", user.getEmail(),
                "otp", otp.getCode(), "newPassword", "new-school-password",
                "organization_id", organization.getId()), Map.class);
        assertThat(wrongSchool).containsEntry("success", false);
        Map reset = http.postForObject("/auth/reset-password", Map.of("email", user.getEmail(),
                "otp", otp.getCode(), "newPassword", "new-school-password",
                "organization_id", otherSchool.getId()), Map.class);
        assertThat(reset).containsEntry("success", true);
        assertThat(login(PASSWORD).getBody().success()).isTrue();
        assertThat(http.postForObject("/auth/login", new LoginRequest(user.getEmail(),
                "new-school-password", otherSchool.getId()), LoginResponse.class).success()).isTrue();
        assertThat(encoder.matches(PASSWORD, users.findById(user.getId()).orElseThrow().getPassword())).isTrue();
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
    void draftHomeworkCanBePublishedWithStatusOnly() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Mathematics");
        subject = subjects.saveAndFlush(subject);
        Homework homework = new Homework();
        homework.setOrganizationId(organization.getId());
        homework.setAcademicYearId(fixture.academicYear().getId());
        homework.setStandardId(fixture.standard().getId());
        homework.setSubjectId(subject.getId());
        homework.setTeacherId(user.getId());
        homework.setTitle("Draft assignment");
        homework.setStatus(com.ellifo.backend.constants.HomeworkStatus.DRAFT);
        homework.setDueDate(java.time.LocalDateTime.of(2027, 5, 10, 23, 59));
        homework = homeworks.saveAndFlush(homework);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> response = http.exchange(
                "/homework/" + homework.getId(), HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "PUBLISHED"), headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(homeworks.findByIdAndOrganizationId(homework.getId(), organization.getId()))
                .get().satisfies(saved -> {
                    assertThat(saved.getStatus()).isEqualTo(com.ellifo.backend.constants.HomeworkStatus.PUBLISHED);
                    assertThat(saved.getTitle()).isEqualTo("Draft assignment");
                });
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
        ResponseEntity<Map> byEmail = http.exchange(
                "/students/email/fees@example.com", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(byEmail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) byEmail.getBody().get("data"))
                .containsEntry("id", student.getId()).containsEntry("email", "fees@example.com");
        ResponseEntity<Map> studentHistory = http.exchange(
                "/fee/student-payment-history/" + student.getId(), HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((List<?>) studentHistory.getBody().get("data")).hasSize(1);
    }

    @Test
    void flutterFeeBulkSplitWaiveReportsAndDeleteRoundTripPersist() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        Student first = createStudent("Fee Bulk One", "fee-bulk-one@example.com");
        Student second = createStudent("Fee Bulk Two", "fee-bulk-two@example.com");
        user.setRole("ADMIN");
        user.setPermissions(List.of("CREATE_FEE", "ASSIGN_FEE", "VIEW_FEE", "EDIT_FEE", "DELETE_FEE", "COLLECT_FEE"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> structure = http.exchange("/fee/structure", HttpMethod.POST,
                new HttpEntity<>(Map.of("fee_name", "Bulk fixture fee", "amount", 800, "is_active", true), headers), Map.class);
        Integer structureId = ((Number) ((Map<String, Object>) structure.getBody().get("data")).get("id")).intValue();
        ResponseEntity<byte[]> feeTemplate = http.exchange("/fee/template", HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        assertThat(feeTemplate.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(feeTemplate.getHeaders().getContentType().toString())
                .contains("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(feeTemplate.getBody()).startsWith((byte) 'P', (byte) 'K');
        try (var workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
                var bytes = new java.io.ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Fee Structures");
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("fee_name");
            header.createCell(1).setCellValue("amount");
            header.createCell(2).setCellValue("rule");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Imported fixture fee");
            row.createCell(1).setCellValue(375);
            row.createCell(2).setCellValue("One time");
            workbook.write(bytes);
            LinkedMultiValueMap<String, Object> feeImport = new LinkedMultiValueMap<>();
            HttpHeaders importedFileHeaders = new HttpHeaders();
            importedFileHeaders.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            importedFileHeaders.setContentDispositionFormData("file", "fee-fixture.xlsx");
            feeImport.add("file", new HttpEntity<>(bytes.toByteArray(), importedFileHeaders));
            HttpHeaders importHeaders = new HttpHeaders();
            importHeaders.setBearerAuth(headers.getFirst(HttpHeaders.AUTHORIZATION).substring(7));
            importHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
            ResponseEntity<Map> imported = http.exchange("/fee/import", HttpMethod.POST,
                    new HttpEntity<>(feeImport, importHeaders), Map.class);
            assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat((List<Map<String, Object>>) imported.getBody().get("data"))
                    .singleElement().satisfies(rowData -> assertThat(rowData)
                            .containsEntry("fee_name", "Imported fixture fee").containsEntry("rule", "One time"));
        }
        ResponseEntity<byte[]> feeExport = http.exchange("/fee/export", HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        assertThat(feeExport.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(feeExport.getBody()).startsWith((byte) 'P', (byte) 'K');
        ResponseEntity<Map> bulk = http.exchange("/fee/assign/bulk", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_ids", List.of(first.getId(), second.getId()),
                        "academic_year_id", fixture.academicYear().getId(), "fee_structure_id", structureId,
                        "amount", 800, "due_date", "2026-01-01", "installment_name", "Fixture installment"), headers), Map.class);
        assertThat(bulk.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        List<Map<String, Object>> bulkRows = (List<Map<String, Object>>) bulk.getBody().get("data");
        assertThat(bulkRows).hasSize(2);
        Integer feeId = ((Number) bulkRows.get(0).get("id")).intValue();
        assertThat(bulkRows.get(0)).containsEntry("academic_year_id", fixture.academicYear().getId())
                .containsEntry("total_amount", "800").containsEntry("installment_name", "Fixture installment");
        assertThat(studentFees.findAllByOrganization_IdAndAcademicYear_Id(organization.getId(), fixture.academicYear().getId()))
                .hasSize(2);

        ResponseEntity<Map> detail = http.exchange("/fee/student-fee/" + feeId, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) detail.getBody().get("data")).containsEntry("id", feeId)
                .containsEntry("student_id", bulkRows.get(0).get("student_id"));
        ResponseEntity<Map> updated = http.exchange("/fee/student-fee/" + feeId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("amount", 900, "due_date", "2026-01-02", "remarks", "fixture adjustment"), headers), Map.class);
        assertThat((Map<String, Object>) updated.getBody().get("data"))
                .containsEntry("total_amount", "900").containsEntry("remarks", "fixture adjustment");
        assertThat(studentFees.findById(feeId)).isPresent().get().satisfies(row ->
                assertThat(row.getTotalAmount()).isEqualByComparingTo("900"));

        ResponseEntity<Map> pending = http.exchange("/fee/pending", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((List<?>) pending.getBody().get("data")).hasSize(2);
        ResponseEntity<Map> overdue = http.exchange("/fee/overdue", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((List<Map<String, Object>>) overdue.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", feeId));
        ResponseEntity<Map> summary = http.exchange("/fee/summary", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) summary.getBody().get("data"))
                .containsEntry("total_records", 2).containsKeys("total_amount", "paid_amount", "balance_amount");
        ResponseEntity<Map> stats = http.exchange("/fee/stats", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) stats.getBody().get("data"))
                .containsKeys("overview", "by_status", "students", "collection");

        ResponseEntity<Map> split = http.exchange("/fee/student-fee/" + feeId + "/split", HttpMethod.POST,
                new HttpEntity<>(Map.of("splits", List.of(
                        Map.of("name", "Fixture A", "amount", 450, "due_date", "2026-01-10"),
                        Map.of("name", "Fixture B", "amount", 450, "due_date", "2026-02-10"))), headers), Map.class);
        List<Map<String, Object>> splitRows = (List<Map<String, Object>>) split.getBody().get("data");
        assertThat(splitRows).hasSize(2);
        assertThat(splitRows.get(0)).containsEntry("total_amount", "450").containsEntry("installment_name", "Fixture A");
        Integer secondSplitId = ((Number) splitRows.get(1).get("id")).intValue();
        ResponseEntity<Map> waived = http.exchange("/fee/waive-off", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_fee_id", feeId, "amount", 50, "reason", "fixture waiver"), headers), Map.class);
        assertThat((Map<String, Object>) waived.getBody().get("data"))
                .containsEntry("balance_amount", "400.00").containsEntry("status", "partial");
        ResponseEntity<Map> deleted = http.exchange("/fee/student-fee/" + secondSplitId, HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(studentFees.findById(secondSplitId)).isEmpty();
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

        ResponseEntity<Map> flutterListed = http.exchange(
                "/api/teacher-leaves?teacher_id=" + teacher.getId() + "&academic_year_id="
                        + fixture.academicYear().getId() + "&search=family&page=1&limit=10",
                HttpMethod.GET, new HttpEntity<>(adminHeaders), Map.class);
        assertThat(flutterListed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(flutterListed.getBody()).containsEntry("success", true);
        assertThat((List<?>) flutterListed.getBody().get("data")).hasSize(1);
        assertThat((Map<String, Object>) flutterListed.getBody().get("pagination"))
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

        ResponseEntity<Map> startedTrip = http.exchange("/transport/trips/start", HttpMethod.POST,
                new HttpEntity<>(Map.of("route_id", routeId, "trip_type", "PICKUP"), headers), Map.class);
        assertThat(startedTrip.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> tripData = (Map<String, Object>) startedTrip.getBody().get("data");
        assertThat(tripData).containsEntry("route_id", routeId).containsEntry("trip_type", "PICKUP")
                .containsEntry("status", "IN_PROGRESS");
        Integer tripId = ((Number) tripData.get("id")).intValue();

        ResponseEntity<Map> activeTrips = http.exchange("/transport/trips/active", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(activeTrips.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map<String, Object>>) activeTrips.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", tripId)
                        .containsEntry("route_id", routeId).containsEntry("status", "IN_PROGRESS"));
        ResponseEntity<Map> tripDetail = http.exchange("/transport/trips/" + tripId + "?trail=true",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(tripDetail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) tripDetail.getBody().get("data"))
                .containsEntry("id", tripId).containsEntry("route_id", routeId)
                .containsEntry("status", "IN_PROGRESS");
        ResponseEntity<Map> tripLive = http.exchange("/transport/trips/" + tripId + "/live?path=false",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(tripLive.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) tripLive.getBody().get("data"))
                .containsEntry("id", tripId).containsEntry("route_id", routeId);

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
    void subjectCreateHonorsFlutterClassScopeAndPersistsOnlyAfterAssignment() {
        TimetableFixture fixture = createTimetableFixture();
        User teacher = createTeacher(List.of(
                "ADD_SUBJECT_CLASS_SCOPE", "VIEW_STANDARD_STANDARD_LEVEL"));
        String token = login(teacher, PASSWORD).getBody().accessToken();
        Map<String, Object> body = Map.of(
                "name", "Fixture Scoped Science",
                "code", "FSS",
                "standard_id", fixture.standard().getId(),
                "is_active", true,
                "is_elective", false);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<Map> denied = http.exchange(
                "/subjects", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);

        assertThat(denied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(subjects.findAllByOrganization_IdAndStandard_Id(
                organization.getId(), fixture.standard().getId())).isEmpty();

        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(organization);
        assignment.setAcademicYear(fixture.academicYear());
        assignment.setStandard(fixture.standard());
        assignment.setType("CLASS_TEACHER");
        assignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(assignment);

        ResponseEntity<Map> created = http.exchange(
                "/subjects", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> saved = (Map<String, Object>) created.getBody().get("data");
        assertThat(saved).containsEntry("name", "Fixture Scoped Science")
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("academic_year_id", fixture.academicYear().getId())
                .containsEntry("is_active", true)
                .containsEntry("is_elective", false);
        assertThat(subjects.findAllByOrganization_IdAndStandard_Id(
                organization.getId(), fixture.standard().getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getName()).isEqualTo("Fixture Scoped Science"));

        Standard outside = new Standard();
        outside.setOrganization(organization);
        outside.setAcademicYear(fixture.academicYear());
        outside.setClassName("Outside");
        outside.setSection("B");
        outside = standards.saveAndFlush(outside);
        Subject outsideSubject = new Subject();
        outsideSubject.setOrganization(organization);
        outsideSubject.setAcademicYear(fixture.academicYear());
        outsideSubject.setStandard(outside);
        outsideSubject.setName("Outside Fixture Subject");
        subjects.saveAndFlush(outsideSubject);

        ResponseEntity<Map> visible = http.exchange(
                "/subjects", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        List<Map<String, Object>> visibleRows = (List<Map<String, Object>>) visible.getBody().get("data");
        assertThat(visibleRows).extracting(row -> row.get("name"))
                .containsExactly("Fixture Scoped Science");
    }

    @Test
    void flutterOrganizationConfigurationCreateReadUpsertAndActivationPersistContract() {
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> payload = Map.of(
                "config_type", "fixture_preferences",
                "config_data", Map.of("theme", "blue", "week_off_days", List.of("SUNDAY")),
                "description", "Fixture config");

        ResponseEntity<Map> created = http.exchange(
                "/configs", HttpMethod.POST, new HttpEntity<>(payload, headers), Map.class);
        assertThat(created.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
        Map<String, Object> createdData = (Map<String, Object>) created.getBody().get("data");
        Integer configId = ((Number) createdData.get("id")).intValue();
        assertThat(createdData).containsEntry("organization_id", organization.getId())
                .containsEntry("config_type", "fixture_preferences")
                .containsEntry("description", "Fixture config")
                .containsEntry("is_active", true);
        assertThat((Map<String, Object>) createdData.get("config_data"))
                .containsEntry("theme", "blue")
                .containsEntry("week_off_days", List.of("SUNDAY"));

        ResponseEntity<Map> listed = http.exchange(
                "/configs", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) listed.getBody().get("data");
        assertThat(rows).anySatisfy(row -> assertThat(row).containsEntry("id", configId)
                .containsEntry("config_type", "fixture_preferences"));

        ResponseEntity<Map> deactivated = http.exchange(
                "/configs/deactivate", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("id", configId), headers), Map.class);
        assertThat(deactivated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) deactivated.getBody().get("data")))
                .containsEntry("is_active", false);

        ResponseEntity<Map> activated = http.exchange(
                "/configs/activate", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("id", configId), headers), Map.class);
        assertThat(activated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) activated.getBody().get("data")).containsEntry("is_active", true);
        http.exchange("/configs/deactivate", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("id", configId), headers), Map.class);

        ResponseEntity<Map> upserted = http.exchange(
                "/configs/type/fixture_preferences", HttpMethod.POST,
                new HttpEntity<>(Map.of("config_data", Map.of("theme", "green"),
                        "description", "Updated fixture config"), headers), Map.class);
        assertThat(upserted.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> saved = (Map<String, Object>) upserted.getBody().get("data");
        assertThat(saved).containsEntry("id", configId)
                .containsEntry("is_active", false)
                .containsEntry("description", "Updated fixture config");
        assertThat((Map<String, Object>) saved.get("config_data")).containsEntry("theme", "green");
        assertThat(configurations.findByOrganization_IdAndConfigType(
                organization.getId(), "fixture_preferences"))
                .get().satisfies(row -> {
                    assertThat(row.isActive()).isFalse();
                    assertThat(objectMapper.convertValue(row.getRawConfigData(), Map.class))
                            .isEqualTo(Map.of("theme", "green"));
                });

        http.exchange("/configs", HttpMethod.POST,
                new HttpEntity<>(Map.of("config_type", "weekday_config",
                        "config_data", Map.of("week_off_days", List.of("SUNDAY"))), headers), Map.class);
        ResponseEntity<Map> weekday = http.exchange("/configs/type/weekday_config", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) weekday.getBody().get("data"))
                .containsEntry("config_type", "weekday_config")
                .containsEntry("config_data", Map.of("week_off_days", List.of("SUNDAY")));
    }

    @Test
    void flutterTeacherAssignmentCreateAndListUseCurrentYearWithoutExtraViewGrant() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Assignment Fixture Subject");
        subject = subjects.saveAndFlush(subject);
        Integer subjectId = subject.getId();
        User targetTeacher = createTeacher(List.of());
        String adminToken = login(PASSWORD).getBody().accessToken();
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(adminToken);
        Map<String, Object> request = Map.of(
                "user_id", targetTeacher.getId(),
                "type", "SUBJECT_TEACHER",
                "standard_id", fixture.standard().getId(),
                "subject_id", subjectId,
                "class_teacher", false);

        ResponseEntity<Map> created = http.exchange(
                "/teacher-standard-subjects", HttpMethod.POST,
                new HttpEntity<>(request, adminHeaders), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> createdData = (Map<String, Object>) created.getBody().get("data");
        Integer assignmentId = ((Number) createdData.get("id")).intValue();
        assertThat(createdData).containsEntry("user_id", targetTeacher.getId())
                .containsEntry("organization_id", organization.getId())
                .containsEntry("type", "SUBJECT_TEACHER")
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("subject_id", subjectId)
                .containsEntry("academic_year_id", fixture.academicYear().getId())
                .containsEntry("class_teacher", false);

        AcademicYear oldYear = new AcademicYear();
        oldYear.setOrganization(organization);
        oldYear.setName("2024-2025");
        oldYear.setStartDate(LocalDate.of(2024, 7, 1));
        oldYear.setEndDate(LocalDate.of(2025, 6, 30));
        oldYear.setCurrent(false);
        oldYear = academicYears.saveAndFlush(oldYear);
        TeacherStandardSubject oldAssignment = new TeacherStandardSubject();
        oldAssignment.setUser(targetTeacher);
        oldAssignment.setOrganization(organization);
        oldAssignment.setAcademicYear(oldYear);
        oldAssignment.setStandard(fixture.standard());
        oldAssignment.setType("CLASS_TEACHER");
        oldAssignment.setClassTeacher(true);
        teacherAssignments.saveAndFlush(oldAssignment);

        User viewer = createTeacher(List.of());
        HttpHeaders viewerHeaders = new HttpHeaders();
        viewerHeaders.setBearerAuth(login(viewer, PASSWORD).getBody().accessToken());
        ResponseEntity<Map> listed = http.exchange(
                "/teacher-standard-subjects", HttpMethod.GET,
                new HttpEntity<>(viewerHeaders), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) listed.getBody().get("data");
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("id", assignmentId)
                    .containsEntry("user_id", targetTeacher.getId())
                    .containsEntry("type", "SUBJECT_TEACHER")
                    .containsEntry("academic_year_id", fixture.academicYear().getId())
                    .containsEntry("teacher_name", targetTeacher.getFirstName() + " " + targetTeacher.getLastName())
                    .containsEntry("teacher_email", targetTeacher.getEmail());
            assertThat((Map<String, Object>) row.get("Standard"))
                    .containsEntry("id", fixture.standard().getId());
            assertThat((Map<String, Object>) row.get("Subject"))
                    .containsEntry("id", subjectId)
                    .containsEntry("name", "Assignment Fixture Subject");
        });
        assertThat(teacherAssignments.findById(assignmentId)).get()
                .satisfies(row -> assertThat(row.getAcademicYear().getId())
                        .isEqualTo(fixture.academicYear().getId()));

        HttpHeaders targetHeaders = new HttpHeaders();
        targetHeaders.setBearerAuth(login(targetTeacher, PASSWORD).getBody().accessToken());
        ResponseEntity<Map> mine = http.exchange("/teacher-standard-subjects/me", HttpMethod.GET,
                new HttpEntity<>(targetHeaders), Map.class);
        assertThat((List<Map<String, Object>>) mine.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", assignmentId)
                        .containsEntry("academic_year_id", fixture.academicYear().getId())
                        .containsEntry("subject_id", subjectId));
    }

    @Test
    void flutterElectiveRosterReadAndSaveStayInsideTheCurrentClass() {
        TimetableFixture fixture = createTimetableFixture();
        Subject elective = new Subject();
        elective.setOrganization(organization);
        elective.setAcademicYear(fixture.academicYear());
        elective.setStandard(fixture.standard());
        elective.setName("Fixture Elective");
        elective.setElective(true);
        elective = subjects.saveAndFlush(elective);
        Integer electiveId = elective.getId();

        Student enrolled = createStudent("Elective", UUID.randomUUID() + "@example.com");
        Student classmate = createStudent("Classmate", UUID.randomUUID() + "@example.com");
        Student outside = createStudent("Outside", UUID.randomUUID() + "@example.com");
        addStudentToStandard(enrolled, fixture);
        addStudentToStandard(classmate, fixture);
        Standard otherStandard = new Standard();
        otherStandard.setOrganization(organization);
        otherStandard.setAcademicYear(fixture.academicYear());
        otherStandard.setClassName("Other");
        otherStandard.setSection("B");
        otherStandard = standards.saveAndFlush(otherStandard);
        addStudentToStandard(outside, new TimetableFixture(fixture.academicYear(), otherStandard));

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> roster = http.exchange(
                "/subjects/" + electiveId + "/students", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(roster.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> rosterData = (Map<String, Object>) roster.getBody().get("data");
        List<Map<String, Object>> rosterRows = (List<Map<String, Object>>) rosterData.get("students");
        assertThat(rosterRows).extracting(row -> row.get("id"))
                .containsExactlyInAnyOrder(enrolled.getId(), classmate.getId());
        assertThat(rosterRows).allSatisfy(row -> assertThat(row).containsEntry("enrolled", false));

        ResponseEntity<Map> saved = http.exchange(
                "/subjects/" + electiveId + "/students", HttpMethod.PUT,
                new HttpEntity<>(Map.of("student_ids", List.of(enrolled.getId())), headers), Map.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saved.getBody()).containsEntry("success", true);
        assertThat(studentSubjectRows.findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
                organization.getId(), electiveId, fixture.academicYear().getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getStudent().getId()).isEqualTo(enrolled.getId()));

        ResponseEntity<Map> rejected = http.exchange(
                "/subjects/" + electiveId + "/students", HttpMethod.PUT,
                new HttpEntity<>(Map.of("student_ids", List.of(outside.getId())), headers), Map.class);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(studentSubjectRows.findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
                organization.getId(), electiveId, fixture.academicYear().getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getStudent().getId()).isEqualTo(enrolled.getId()));
    }

    @Test
    void flutterStudentCreatePreservesCamelAliasesAndCreatesCurrentYearClassEnrollment() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> request = Map.ofEntries(
                Map.entry("first_name", "Flutter"),
                Map.entry("middle_name", "Fixture"),
                Map.entry("last_name", "Student"),
                Map.entry("email", UUID.randomUUID() + "@example.com"),
                Map.entry("phone", "5551234567"),
                Map.entry("alternatePhone", "5557654321"),
                Map.entry("aadhar_number", "FIXTURE-1234"),
                Map.entry("fatherName", "Fixture Father"),
                Map.entry("mother_name", "Fixture Mother"),
                Map.entry("standard_id", fixture.standard().getId()),
                Map.entry("roll_number", "FL-001"),
                Map.entry("admission_date", LocalDate.now().toString()),
                Map.entry("isActive", true));

        ResponseEntity<Map> response = http.exchange(
                "/students", HttpMethod.POST, new HttpEntity<>(request, headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> saved = (Map<String, Object>) response.getBody().get("data");
        Integer studentId = ((Number) saved.get("id")).intValue();
        assertThat(saved).containsEntry("first_name", "Flutter")
                .containsEntry("middle_name", "Fixture")
                .containsEntry("last_name", "Student")
                .containsEntry("alternate_phone", "5557654321")
                .containsEntry("aadhar_number", "FIXTURE-1234")
                .containsEntry("father_name", "Fixture Father")
                .containsEntry("mother_name", "Fixture Mother")
                .containsEntry("is_active", true)
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("organization_id", organization.getId());
        assertThat(studentStandards.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                studentId, organization.getId(), fixture.academicYear().getId()))
                .get()
                .satisfies(mapping -> assertThat(mapping.getStandard().getId())
                        .isEqualTo(fixture.standard().getId()));
    }

    @Test
    void classQuickAddUsesExistingSubjectControllerAndPersistsClassSubject() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_SUBJECT"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> response = http.exchange(
                "/subjects", HttpMethod.POST,
                new HttpEntity<>(Map.of("name", "Quick Add Fixture Subject",
                        "standard_id", fixture.standard().getId()), headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"success\":true", "Quick Add Fixture Subject");
        assertThat(subjects.findAllByOrganization_Id(organization.getId()))
                .anySatisfy(saved -> {
                    assertThat(saved.getName()).isEqualTo("Quick Add Fixture Subject");
                    assertThat(saved.getStandard().getId()).isEqualTo(fixture.standard().getId());
                });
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

        HttpHeaders scopedHeaders = new HttpHeaders();
        scopedHeaders.setBearerAuth(login(teacher, PASSWORD).getBody().accessToken());
        ResponseEntity<String> outOfScopeProfile = http.exchange(
                "/students/" + outsideStudent.getId(), HttpMethod.GET,
                new HttpEntity<>(scopedHeaders), String.class);
        assertThat(outOfScopeProfile.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ResponseEntity<String> outOfScopeClassRoster = http.exchange(
                "/students/getStudentByClassid", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", otherStandard.getId(),
                        "academic_year_id", fixture.academicYear().getId()), scopedHeaders), String.class);
        assertThat(outOfScopeClassRoster.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        String adminToken = login(PASSWORD).getBody().accessToken();
        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(adminToken);
        HttpHeaders htmlHeaders = new HttpHeaders();
        htmlHeaders.setBearerAuth(adminToken);
        htmlHeaders.setAccept(List.of(MediaType.TEXT_HTML));
        ResponseEntity<String> studentWorkspace = http.exchange(
                "/students", HttpMethod.GET, new HttpEntity<>(htmlHeaders), String.class);
        assertThat(studentWorkspace.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(studentWorkspace.getBody()).contains("Student dashboard", "data-student-rows");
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
    void flutterStudentClassMoveAndSubjectCopyPersistCurrentYearMappings() {
        TimetableFixture fixture = createTimetableFixture();
        Standard target = new Standard();
        target.setOrganization(organization);
        target.setAcademicYear(fixture.academicYear());
        target.setClassName("Move Target");
        target.setSection("B");
        target = standards.saveAndFlush(target);
        final Integer targetId = target.getId();
        Student first = createStudent("Move Fixture One", "move-one@example.com");
        Student second = createStudent("Move Fixture Two", "move-two@example.com");
        addStudentToStandard(first, fixture);
        addStudentToStandard(second, fixture);
        user.setRole("ADMIN");
        user.setPermissions(List.of("EDIT_STUDENT"));
        users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> moved = http.exchange("/students/move-class", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_id", first.getId(), "new_standard_id", targetId), headers), Map.class);
        assertThat(moved.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> movedData = (Map<String, Object>) moved.getBody().get("data");
        assertThat(movedData).containsEntry("student_id", first.getId())
                .containsEntry("academic_year_id", fixture.academicYear().getId());
        assertThat((Map<String, Object>) movedData.get("new_standard"))
                .containsEntry("id", targetId).containsEntry("class_name", "Move Target").containsEntry("section", "B");
        assertThat(studentStandards.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                first.getId(), organization.getId(), fixture.academicYear().getId())).isPresent()
                .get().extracting(mapping -> mapping.getStandard().getId()).isEqualTo(targetId);

        ResponseEntity<Map> bulk = http.exchange("/students/move-class-bulk", HttpMethod.POST,
                new HttpEntity<>(Map.of("student_ids", List.of(second.getId(), 999999),
                        "new_standard_id", targetId), headers), Map.class);
        assertThat(bulk.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> bulkData = (Map<String, Object>) bulk.getBody().get("data");
        assertThat(bulkData).containsEntry("moved_count", 1).containsEntry("failed_count", 1);
        assertThat((List<Map<String, Object>>) bulkData.get("moved"))
                .singleElement().satisfies(row -> assertThat(row).containsEntry("student_id", second.getId())
                        .containsEntry("academic_year_id", fixture.academicYear().getId()));
        assertThat(studentStandards.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                second.getId(), organization.getId(), fixture.academicYear().getId())).isPresent()
                .get().extracting(mapping -> mapping.getStandard().getId()).isEqualTo(targetId);

        Subject source = new Subject();
        source.setOrganization(organization);
        source.setAcademicYear(fixture.academicYear());
        source.setStandard(fixture.standard());
        source.setName("Copied Fixture Subject");
        source.setCode("COPY-1");
        source.setActive(true);
        subjects.saveAndFlush(source);
        ResponseEntity<Map> copied = http.exchange("/subjects/copy", HttpMethod.POST,
                new HttpEntity<>(Map.of("from_standard_id", fixture.standard().getId(),
                        "to_standard_id", targetId), headers), Map.class);
        assertThat(copied.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) copied.getBody().get("data"))
                .containsEntry("created_count", 1).containsEntry("skipped_count", 0);
        assertThat(subjects.findAllByOrganization_IdAndAcademicYear_Id(organization.getId(), fixture.academicYear().getId()))
                .filteredOn(row -> targetId.equals(row.getStandard().getId()))
                .singleElement().satisfies(row -> assertThat(row.getName()).isEqualTo("Copied Fixture Subject"));
        ResponseEntity<Map> copiedAgain = http.exchange("/subjects/copy", HttpMethod.POST,
                new HttpEntity<>(Map.of("from_standard_id", fixture.standard().getId(),
                        "to_standard_id", targetId), headers), Map.class);
        assertThat((Map<String, Object>) copiedAgain.getBody().get("data"))
                .containsEntry("created_count", 0).containsEntry("skipped_count", 1);
    }

    @Test
    void flutterStaffDashboardReturnsCurrentDayTimetableAndPublishedCalendarEntries() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization); subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard()); subject.setName("Dashboard API fixture subject");
        subject.setCode("DASH-API"); subject.setActive(true);
        subject = subjects.saveAndFlush(subject);

        Exam exam = new Exam();
        exam.setOrganizationId(organization.getId()); exam.setAcademicYearId(fixture.academicYear().getId());
        exam.setStandardId(fixture.standard().getId()); exam.setSubjectId(subject.getId());
        exam.setTitle("Dashboard API fixture exam"); exam.setExamType(ExamType.UNIT_TEST);
        exam.setMaxMarks(new java.math.BigDecimal("25")); exam.setStartDate(LocalDate.now());
        exam.setEndDate(LocalDate.now()); exam.setStatus(ExamStatus.ACTIVE);
        exam = exams.saveAndFlush(exam);

        Homework homework = new Homework();
        homework.setOrganizationId(organization.getId()); homework.setAcademicYearId(fixture.academicYear().getId());
        homework.setStandardId(fixture.standard().getId()); homework.setSubjectId(subject.getId());
        homework.setTeacherId(user.getId()); homework.setTitle("Dashboard API fixture homework");
        homework.setDueDate(LocalDate.now().atTime(12, 0)); homework.setTotalMarks(10);
        homework.setSubmissionType(HomeworkSubmissionType.HARD_SUBMISSION); homework.setStatus(HomeworkStatus.PUBLISHED);
        homework = homeworks.saveAndFlush(homework);

        Enquiry enquiry = new Enquiry();
        enquiry.setOrganizationId(organization.getId()); enquiry.setFirstName("Dashboard");
        enquiry.setLastName("Enquiry"); enquiry.setPhone("9000000000");
        enquiry.setSource(EnquirySource.ONLINE); enquiry.setStatus(EnquiryStatus.NEW);
        enquiry.setSubmittedAt(Instant.now()); enquiries.saveAndFlush(enquiry);

        Admission admission = new Admission();
        admission.setOrganizationId(organization.getId()); admission.setAcademicYearId(fixture.academicYear().getId());
        admission.setFirstName("Dashboard"); admission.setLastName("Admission");
        admission.setPhone("9000000001"); admission.setStatus(com.ellifo.backend.constants.AdmissionStatus.PENDING);
        admission.setSubmittedAt(Instant.now()); admissions.saveAndFlush(admission);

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
        HttpHeaders pageHeaders = new HttpHeaders();
        pageHeaders.setBearerAuth(login(PASSWORD).getBody().accessToken());
        pageHeaders.setAccept(List.of(MediaType.TEXT_HTML));
        ResponseEntity<String> page = http.exchange("/dashboard", HttpMethod.GET,
                new HttpEntity<>(pageHeaders), String.class);
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).contains("dashboard-view", "data-dashboard-metrics", "dashboard.js")
                .doesNotContain("Dashboard API fixture exam", "Dashboard fixture period");
        assertThat((List<Map>) data.get("todays_timetable")).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", timetable.getId())
                        .containsEntry("period_name", "Dashboard fixture period"));
        Map<String, Object> calendar = (Map<String, Object>) data.get("todays_calendar");
        assertThat(calendar).containsEntry("date", LocalDate.now().toString());
        assertThat((List<Map>) calendar.get("events")).as("dashboard calendar: %s", calendar).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", planner.getId()).containsEntry("title", "Dashboard fixture event"));
        Integer expectedExamId = exam.getId();
        assertThat((List<Map>) data.get("todays_exams")).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", expectedExamId).containsEntry("title", "Dashboard API fixture exam"));
        Map<String, Object> homeworkDue = (Map<String, Object>) data.get("homework_due");
        assertThat((Map<String, Object>) homeworkDue.get("today")).containsEntry("total", 1)
                .containsEntry("submitted", 0).containsEntry("pending", 1);
        assertThat(((Number) ((Map<String, Object>) data.get("enquiry_stats")).get("today")).longValue()).isEqualTo(1);
        assertThat(((Number) ((Map<String, Object>) data.get("admission_stats")).get("this_month")).longValue()).isEqualTo(1);
    }

    @Test
    void dashboardOmitsSchoolFinanceAndEnrollmentStatsForUnpermittedTeacher() {
        createTimetableFixture();
        user.setRole("TEACHER");
        user.setPermissions(List.of());
        users.saveAndFlush(user);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange("/dashboard", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        assertThat(data.get("fee_stats")).isNull();
        assertThat(data.get("enquiry_stats")).isNull();
        assertThat(data.get("admission_stats")).isNull();
        assertThat((List<Map>) data.get("todays_exams")).isEmpty();
        assertThat((List<Map>) data.get("assigned_subjects")).isEmpty();
    }

    @Test
    void attendanceAndTimetablePageRoutesRenderWithoutServerLoadedPageData() {
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setAccept(List.of(MediaType.TEXT_HTML));

        for (String path : List.of("/attendance/class", "/attendance/subject", "/attendance/reports", "/timetable/class", "/lecture-timetable")) {
            ResponseEntity<String> page = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(page.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            assertThat(page.getBody()).as(path).contains(path.startsWith("/attendance")
                ? "attendance-workspace" : "data-timetable-root");
        }
        ResponseEntity<UserProfileResponse> profile = getProfile(token, UserProfileResponse.class);
        assertThat(profile.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(profile.getBody().permissions()).contains("STUDY_MATERIAL_READ");
    }

    @Test
    void studentCreateEditAndViewPagesRenderFromProductControllerTemplates() {
        TimetableFixture fixture = createTimetableFixture();
        Student existingStudent = createStudent("Form fixture", "student-form-fixture@example.com");
        addStudentToStandard(existingStudent, fixture);
        String token = login(PASSWORD).getBody().accessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setAccept(List.of(MediaType.TEXT_HTML));

        for (String path : List.of("/students/new", "/students/" + existingStudent.getId() + "/edit", "/students/" + existingStudent.getId() + "/view")) {
            ResponseEntity<String> page = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(page.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            assertThat(page.getBody()).as(path).contains(path.endsWith("/view")
                ? "data-student-profile" : "data-student-record-form");
            assertThat(page.getBody()).as(path).doesNotContain("Whitelabel Error Page");
        }
    }

    @Test
    void studentImportMoveAndElectivePagesRenderTheirFunctionalWorkspaces() {
        TimetableFixture fixture = createTimetableFixture();
        Student existingStudent = createStudent("Tools fixture", "student-tools-fixture@example.com");
        addStudentToStandard(existingStudent, fixture);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        Map<String, String> routes = Map.of(
                "/students/import-export", "import-export",
                "/students/move-shift", "move-shift",
                "/students/electives", "electives");
        routes.forEach((path, mode) -> {
            ResponseEntity<String> page = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(page.getBody()).contains("data-tool-mode=\"" + mode + "\"", "student-tools.js", "product-shell.css", "workspace-tabs.css");
        });
        assertThat(http.getForEntity("/product/page-assets/students/student-tools.js", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        for (String path : List.of("/students/form", "/students/form?id=" + existingStudent.getId(), "/students/detail/" + existingStudent.getId(),
                "/students/detail?id=" + existingStudent.getId())) {
            ResponseEntity<String> page = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(page.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            assertThat(page.getBody()).as(path).contains(path.contains("/form")
                    ? "student-record.js" : "student-details.js");
        }
    }

    @Test
    void syllabusPlannerFeeAndOrganizationRoutesRenderTheirPageTemplates() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        for (String path : List.of("/syllabus-library/assignments", "/my-syllabus", "/academic-planner/list",
                "/academic-planner/form", "/academic-planner/detail", "/fee", "/organization", "/profile",
                "/settings", "/access-control", "/transport/my-bus", "/transport/routes/form",
                "/transport/routes/detail", "/transport/trips/detail", "/templates/report-cards")) {
            ResponseEntity<String> page = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(page.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            assertThat(page.getBody()).as(path).contains("data-page-path=\"" + path + "\"", "/product/page-assets/")
                    .doesNotContain("product-page-runtime.js");
        }
        assertThat(http.getForEntity("/product/page-assets/shared/product-page-runtime.js", String.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void flutterAcademicPlannerCreateUpdatePublishAndDeleteMatchExpectedStatusAndPersist() {
        TimetableFixture fixture = createTimetableFixture();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> request = new java.util.LinkedHashMap<>();
        request.put("type", "Event");
        request.put("title", "Flutter planner fixture");
        request.put("body", "Planner integration fixture");
        request.put("start_date", "2026-04-15T10:00:00Z");
        request.put("end_date", "2026-04-15T11:00:00Z");
        request.put("location", "Fixture hall");
        request.put("priority", "High");
        request.put("status", "Draft");
        request.put("is_recurring", false);
        request.put("attachments", List.of());
        request.put("target_audience", List.of(fixture.standard().getId()));
        request.put("color_code", "#4F46E5");

        ResponseEntity<Map> created = http.exchange("/academic-planner/", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> data = (Map<String, Object>) created.getBody().get("data");
        assertThat(data).containsEntry("type", "Event")
                .containsEntry("title", "Flutter planner fixture")
                .containsEntry("location", "Fixture hall")
                .containsEntry("priority", "High")
                .containsEntry("status", "Draft")
                .containsEntry("target_audience", List.of(fixture.standard().getId()));
        Integer id = ((Number) data.get("id")).intValue();
        assertThat(academicPlanners.findById(id)).isPresent().get().satisfies(row -> {
            assertThat(row.getOrganization().getId()).isEqualTo(organization.getId());
            assertThat(row.getTitle()).isEqualTo("Flutter planner fixture");
            assertThat(row.getTargetAudience()).containsExactly(fixture.standard().getId());
        });

        request.put("title", "Updated planner fixture");
        ResponseEntity<Map> updated = http.exchange("/academic-planner/" + id, HttpMethod.PUT,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) updated.getBody().get("data"))
                .containsEntry("title", "Updated planner fixture");

        ResponseEntity<Map> published = http.exchange("/academic-planner/" + id + "/status",
                HttpMethod.PATCH, new HttpEntity<>(Map.of("status", "Published"), headers), Map.class);
        assertThat(published.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(academicPlanners.findById(id)).isPresent().get()
                .satisfies(row -> assertThat(row.getStatus()).isEqualTo(AcademicPlannerStatus.Published));

        ResponseEntity<Map> deleted = http.exchange("/academic-planner/delete?ids=" + id,
                HttpMethod.DELETE, new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(academicPlanners.findById(id)).isEmpty();

        Map<String, Object> holidayBody = Map.of(
                "type", "Holiday", "title", "Fixture holiday", "body", "Holiday fixture",
                "start_date", "2026-04-20T00:00:00Z", "end_date", "2026-04-20T23:59:00Z",
                "status", "Published", "is_recurring", false, "attachments", List.of(), "target_audience", List.of());
        ResponseEntity<Map> holidayCreated = http.exchange("/academic-planner", HttpMethod.POST,
                new HttpEntity<>(holidayBody, headers), Map.class);
        assertThat(holidayCreated.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ResponseEntity<Map> holidays = http.exchange("/academic-planner/holidays/list?year=2026&month=4",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<Map<String, Object>>) holidays.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("title", "Fixture holiday")
                        .containsEntry("type", "Holiday"));
    }

    @Test
    void flutterAcademicPlannerMultipartAttachmentReturnsExpectedMetadataAndStoresFixtureBytes() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        byte[] fixtureBytes = "academic planner attachment fixture".getBytes(StandardCharsets.UTF_8);
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.TEXT_PLAIN);
        fileHeaders.setContentDispositionFormData("files", "planner-fixture.txt");
        multipart.add("files", new HttpEntity<>(fixtureBytes, fileHeaders));
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<Map> uploaded = http.exchange("/academic-planner/attachments/upload",
                HttpMethod.POST, new HttpEntity<>(multipart, headers), Map.class);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> data = (List<Map<String, Object>>) uploaded.getBody().get("data");
        assertThat(data).singleElement().satisfies(file -> {
            assertThat(file).containsEntry("original_name", "planner-fixture.txt")
                    .containsEntry("url", "/uploads/planner/" + organization.getId() + "/" + file.get("filename"))
                    .containsEntry("size", fixtureBytes.length)
                    .containsEntry("mimetype", "text/plain");
            Path stored = Path.of("target/test-uploads/planner", organization.getId().toString(),
                    file.get("filename").toString()).toAbsolutePath().normalize();
            assertThat(Files.readAllBytes(stored)).containsExactly(fixtureBytes);
        });
    }

    @Test
    void flutterAcademicYearCreateReturnsCreatedAndPersistsFlutterRequestFields() {
        createTimetableFixture();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> request = Map.of(
                "name", "2027-2028",
                "start_date", "2027-04-01",
                "end_date", "2028-03-31",
                "is_current", false,
                "extra_data", Map.of("fixture", true));

        ResponseEntity<Map> created = http.exchange("/academic-years/", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> data = (Map<String, Object>) created.getBody().get("data");
        assertThat(data).containsEntry("name", "2027-2028")
                .containsEntry("is_current", false)
                .containsEntry("start_date", "2027-04-01")
                .containsEntry("end_date", "2028-03-31");
        Integer id = ((Number) data.get("id")).intValue();
        assertThat(academicYears.findById(id)).isPresent().get().satisfies(row -> {
            assertThat(row.getOrganization().getId()).isEqualTo(organization.getId());
            assertThat(row.getName()).isEqualTo("2027-2028");
            assertThat(row.isCurrent()).isFalse();
        });
    }

    @Test
    void flutterAcademicYearReadUpdateStatsAndLifecycleEndpointsMatchResponseModel() {
        TimetableFixture fixture = createTimetableFixture();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> createRequest = Map.of(
                "name", "2027-2028", "start_date", "2027-04-01", "end_date", "2028-03-31",
                "is_current", false, "extra_data", Map.of("fixture", true));
        ResponseEntity<Map> created = http.exchange("/academic-years/", HttpMethod.POST,
                new HttpEntity<>(createRequest, headers), Map.class);
        Integer id = ((Number) ((Map<String, Object>) created.getBody().get("data")).get("id")).intValue();

        assertThat(((Map<String, Object>) created.getBody().get("data")))
                .containsEntry("status", "Upcoming");
        ResponseEntity<Map> list = http.exchange("/academic-years?status=Upcoming&start_date=2027-01-01&end_date=2028-12-31",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((Number) list.getBody().get("count")).isEqualTo(1);
        Map<String, Object> listedYear = (Map<String, Object>) ((List<?>) list.getBody().get("data")).get(0);
        assertAcademicYearFlutterShape(listedYear);
        assertThat(listedYear).containsEntry("id", id).containsEntry("name", "2027-2028");

        ResponseEntity<Map> fetched = http.exchange("/academic-years/" + id, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) fetched.getBody().get("data"))
                .containsEntry("id", id).containsEntry("extra_data", Map.of("fixture", true));
        ResponseEntity<Map> current = http.exchange("/academic-years/current/me", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) current.getBody().get("data"))
                .containsEntry("id", fixture.academicYear().getId()).containsEntry("is_current", true);

        ResponseEntity<Map> updated = http.exchange("/academic-years/" + id, HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "2027-2028", "status", "Upcoming",
                        "extra_data", Map.of("edited", true)), headers), Map.class);
        Map<String, Object> updatedData = (Map<String, Object>) updated.getBody().get("data");
        assertAcademicYearFlutterShape(updatedData);
        assertThat(updatedData).containsEntry("status", "Upcoming")
                .containsEntry("extra_data", Map.of("edited", true));
        assertThat(academicYears.findById(id)).isPresent().get().satisfies(row ->
                assertThat(row.getExtraData()).containsEntry("edited", true));

        ResponseEntity<Map> stats = http.exchange("/academic-years/" + id + "/stats", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        Map<String, Object> statsData = (Map<String, Object>) stats.getBody().get("data");
        assertThat(statsData).containsKeys("academic_year", "periods", "counts", "financials");
        assertThat((Map<String, Object>) statsData.get("periods"))
                .containsEntry("start_date", "2027-04-01").containsEntry("is_current", false);
        assertThat((Map<String, Object>) statsData.get("counts"))
                .containsKeys("students", "classes", "subjects", "teacher_assignments", "timetable_periods", "exams");
        assertThat((Map<String, Object>) statsData.get("financials"))
                .containsKeys("total_fees", "collected_fees", "pending_fees", "fee_records");

        http.exchange("/academic-years/" + id + "/set-current", HttpMethod.PUT,
                new HttpEntity<>(headers), Map.class);
        assertThat(academicYears.findById(id)).isPresent().get().satisfies(row -> {
            assertThat(row.isCurrent()).isTrue();
            assertThat(row.isActive()).isTrue();
        });
        assertThat(organizations.findById(organization.getId()).orElseThrow().getCurrentAcademicYear().getId())
                .isEqualTo(id);
        ResponseEntity<Map> deleteCurrent = http.exchange("/academic-years/" + id, HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(deleteCurrent.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(academicYears.findById(id)).isPresent();

        ResponseEntity<Map> softDelete = http.exchange("/academic-years/" + fixture.academicYear().getId(),
                HttpMethod.DELETE, new HttpEntity<>(headers), Map.class);
        assertThat(softDelete.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(academicYears.findById(fixture.academicYear().getId())).isPresent().get().satisfies(row -> {
            assertThat(row.isActive()).isFalse();
            assertThat(row.getStatus()).isEqualTo(AcademicYearStatus.Closed);
        });
        ResponseEntity<Map> readDeleted = http.exchange("/academic-years/" + fixture.academicYear().getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(readDeleted.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        AcademicYear disposable = new AcademicYear();
        disposable.setOrganization(organization);
        disposable.setName("2029-2030");
        disposable.setStartDate(LocalDate.of(2029, 4, 1));
        disposable.setEndDate(LocalDate.of(2030, 3, 31));
        disposable.setCurrent(false);
        Integer disposableId = academicYears.saveAndFlush(disposable).getId();
        ResponseEntity<Map> permanentDelete = http.exchange("/academic-years/" + disposableId + "/permanent",
                HttpMethod.DELETE, new HttpEntity<>(headers), Map.class);
        assertThat(permanentDelete.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) permanentDelete.getBody().get("data")))
                .containsEntry("id", disposableId);
        assertThat(academicYears.findById(disposableId)).isEmpty();
    }

    private void assertAcademicYearFlutterShape(Map<String, Object> year) {
        assertThat(year).containsKeys("id", "organization_id", "name", "start_date", "end_date",
                "is_current", "status", "is_active", "created_by", "extra_data", "createdAt", "updatedAt");
        assertThat(year.get("createdAt")).isNotNull();
    }

    @Test
    void flutterFeeStructureCreateListUpdateAndDeleteMatchRequestModelsAndPersistence() {
        createTimetableFixture();
        user.setPermissions(List.of("CREATE_FEE", "VIEW_FEE", "EDIT_FEE", "DELETE_FEE"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> request = Map.of("fee_name", "Fixture tuition", "amount", 1250.50,
                "rule", "Monthly", "is_active", true);

        ResponseEntity<Map> created = http.exchange("/fee/structure", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> data = (Map<String, Object>) created.getBody().get("data");
        assertThat(data).containsEntry("fee_name", "Fixture tuition")
                .containsEntry("rule", "Monthly").containsEntry("is_active", true);
        Integer id = ((Number) data.get("id")).intValue();
        assertThat(feeStructures.findById(id)).isPresent().get().satisfies(row -> {
            assertThat(row.getOrganization().getId()).isEqualTo(organization.getId());
            assertThat(row.getAmount()).isEqualByComparingTo("1250.50");
        });

        ResponseEntity<Map> listed = http.exchange("/fee/structure", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map<String, Object>>) listed.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", id)
                        .containsEntry("fee_name", "Fixture tuition"));

        ResponseEntity<Map> updated = http.exchange("/fee/structure/" + id, HttpMethod.PUT,
                new HttpEntity<>(Map.of("fee_name", "Updated fixture tuition", "amount", 1350,
                        "rule", "Quarterly", "is_active", true), headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) updated.getBody().get("data"))
                .containsEntry("fee_name", "Updated fixture tuition");

        ResponseEntity<Map> deleted = http.exchange("/fee/structure/" + id, HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(feeStructures.findById(id)).isEmpty();
    }

    @Test
    void flutterGuestOnlineTestLoadsStartsAndSubmitsWithPersistedGradingResult() {
        TimetableFixture fixture = createTimetableFixture();
        Subject testSubject = new Subject();
        testSubject.setOrganization(organization);
        testSubject.setAcademicYear(fixture.academicYear());
        testSubject.setStandard(fixture.standard());
        testSubject.setName("Fixture subject");
        testSubject = subjects.saveAndFlush(testSubject);
        OnlineTest test = new OnlineTest();
        test.setOrganizationId(organization.getId());
        test.setAcademicYearId(fixture.academicYear().getId());
        test.setStandardId(fixture.standard().getId());
        test.setSubjectId(testSubject.getId());
        test.setTeacherId(user.getId());
        test.setTitle("Guest contract fixture");
        test.setInstructions("Fixture instructions");
        test.setDurationMinutes(30);
        test.setTotalMarks(2);
        test.setStatus(com.ellifo.backend.constants.OnlineTestStatus.ACTIVE);
        String publicToken = UUID.randomUUID().toString();
        test.setPublicToken(publicToken);
        test = onlineTests.saveAndFlush(test);

        OnlineTestQuestion question = new OnlineTestQuestion();
        question.setTestId(test.getId());
        question.setQuestionText("Fixture question?");
        question.setMarks(2);
        question.setOrderIndex(0);
        question = onlineTestQuestions.saveAndFlush(question);
        OnlineTestOption correct = new OnlineTestOption();
        correct.setQuestionId(question.getId());
        correct.setOptionText("Correct answer");
        correct.setCorrect(true);
        correct.setOrderIndex(0);
        correct = onlineTestOptions.saveAndFlush(correct);
        OnlineTestOption wrong = new OnlineTestOption();
        wrong.setQuestionId(question.getId());
        wrong.setOptionText("Wrong answer");
        wrong.setCorrect(false);
        wrong.setOrderIndex(1);
        onlineTestOptions.saveAndFlush(wrong);

        ResponseEntity<Map> loaded = http.getForEntity("/public/online-test/" + publicToken, Map.class);
        assertThat(loaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> loadedData = (Map<String, Object>) loaded.getBody().get("data");
        assertThat((Map<String, Object>) loadedData.get("organization")).containsEntry("name", organization.getName());
        assertThat((Map<String, Object>) loadedData.get("test")).containsEntry("title", "Guest contract fixture")
                .containsEntry("duration_minutes", 30).containsEntry("total_marks", 2);
        List<Map<String, Object>> questions = (List<Map<String, Object>>) loadedData.get("questions");
        assertThat(questions).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("question_text", "Fixture question?").containsEntry("marks", 2);
            assertThat((List<Map<String, Object>>) row.get("OnlineTestOptions")).hasSize(2)
                    .allSatisfy(option -> assertThat(option).doesNotContainKey("is_correct"));
        });

        ResponseEntity<Map> started = http.postForEntity("/public/online-test/" + publicToken + "/start",
                Map.of("first_name", "Fixture", "last_name", "Guest", "email", "guest-fixture@example.com",
                        "phone", "5551234567"), Map.class);
        assertThat(started.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> startedData = (Map<String, Object>) started.getBody().get("data");
        Integer attemptId = ((Number) startedData.get("attempt_id")).intValue();
        assertThat(startedData).containsKeys("attempt_id", "started_at", "deadline");

        Map<String, Object> submission = Map.of("answers", List.of(Map.of(
                "question_id", question.getId(), "selected_option_id", correct.getId())));
        ResponseEntity<Map> submitted = http.postForEntity("/public/online-test/" + publicToken
                + "/attempt/" + attemptId + "/submit", submission, Map.class);
        assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> result = (Map<String, Object>) submitted.getBody().get("data");
        assertThat(result).containsEntry("status", "SUBMITTED").containsEntry("total_marks", 2);
        assertThat(((Number) result.get("marks_obtained")).doubleValue()).isEqualTo(2.0);
        Map<String, Object> persisted = jdbc.queryForMap(
                "select status, marks_obtained from online_test_attempts where id = ?", attemptId);
        assertThat(persisted.get("status").toString()).isEqualTo("SUBMITTED");
        assertThat(new java.math.BigDecimal(persisted.get("marks_obtained").toString()))
                .isEqualByComparingTo("2.00");
        assertThat(jdbc.queryForObject("select count(*) from online_test_answers where attempt_id = ? and is_correct = true",
                Integer.class, attemptId)).isEqualTo(1);
    }

    @Test
    void flutterOnlineTestAdminCreateListDetailPublishResultsAndDeleteRoundTrip() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Online test fixture subject");
        subject = subjects.saveAndFlush(subject);
        user.setPermissions(List.of("ADD_ONLINE_TEST", "VIEW_ONLINE_TEST", "EDIT_ONLINE_TEST", "DELETE_ONLINE_TEST"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> question = Map.of("question_text", "What is 2 + 2?", "marks", 2,
                "explanation", "Basic addition", "options", List.of(
                        Map.of("option_text", "4", "is_correct", true),
                        Map.of("option_text", "5", "is_correct", false)));
        Map<String, Object> request = Map.of("standard_id", fixture.standard().getId(),
                "subject_id", subject.getId(), "title", "Flutter online test fixture",
                "instructions", "Choose one answer", "duration_minutes", 15,
                "questions", List.of(question));

        ResponseEntity<Map> created = http.exchange("/online-tests", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> createdData = (Map<String, Object>) created.getBody().get("data");
        assertThat(createdData).containsEntry("title", "Flutter online test fixture")
                .containsEntry("standard_id", fixture.standard().getId())
                .containsEntry("subject_id", subject.getId()).containsEntry("total_marks", 2)
                .containsEntry("duration_minutes", 15);
        Integer id = ((Number) createdData.get("id")).intValue();
        assertThat(onlineTests.findById(id)).isPresent().get().satisfies(row -> {
            assertThat(row.getOrganizationId()).isEqualTo(organization.getId());
            assertThat(row.getTotalMarks()).isEqualTo(2);
        });

        ResponseEntity<Map> listed = http.exchange("/online-tests?standard_id=" + fixture.standard().getId(),
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<Map<String, Object>>) listed.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", id)
                        .containsEntry("title", "Flutter online test fixture"));
        ResponseEntity<Map> detail = http.exchange("/online-tests/" + id, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        Map<String, Object> detailData = (Map<String, Object>) detail.getBody().get("data");
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map<String, Object>>) detailData.get("OnlineTestQuestions")).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("question_text", "What is 2 + 2?")
                        .containsEntry("marks", 2));

        ResponseEntity<Map> published = http.exchange("/online-tests/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("status", "ACTIVE"), headers), Map.class);
        assertThat(published.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(onlineTests.findById(id)).isPresent().get()
                .satisfies(row -> assertThat(row.getStatus().name()).isEqualTo("ACTIVE"));
        ResponseEntity<Map> results = http.exchange("/online-tests/" + id + "/results", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(results.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) results.getBody().get("data"))
                .containsKey("test").containsKey("attempts");

        ResponseEntity<Map> deleted = http.exchange("/online-tests/" + id, HttpMethod.DELETE,
                new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(onlineTests.findById(id)).isEmpty();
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
    void flutterStudentMigrationUsesFlutterPayloadAndPersistsTargetYearMapping() {
        TimetableFixture source = createTimetableFixture();
        AcademicYear targetYear = new AcademicYear();
        targetYear.setOrganization(organization);
        targetYear.setName("2027-2028");
        targetYear.setStartDate(LocalDate.of(2027, 7, 1));
        targetYear.setEndDate(LocalDate.of(2028, 6, 30));
        targetYear.setCurrent(false);
        targetYear = academicYears.saveAndFlush(targetYear);

        Standard target = new Standard();
        target.setOrganization(organization);
        target.setAcademicYear(targetYear);
        target.setClassName("Migrated");
        target.setSection("A");
        target = standards.saveAndFlush(target);
        Integer targetId = target.getId();

        Student student = createStudent("Migration fixture", UUID.randomUUID() + "@example.com");
        addStudentToStandard(student, source);
        user.setPermissions(List.of("EXECUTE_STUDENT_MIGRATION"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> request = Map.of(
                "source_academic_year_id", source.academicYear().getId(),
                "target_academic_year_id", targetYear.getId(),
                "source_standard_id", source.standard().getId(),
                "target_standard_id", targetId,
                "student_ids", List.of(student.getId()));

        ResponseEntity<Map> migrated = http.exchange("/migration/student-mappings", HttpMethod.POST,
                new HttpEntity<>(request, headers), Map.class);
        assertThat(migrated.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(migrated.getBody()).containsEntry("success", true);
        Map<String, Object> data = (Map<String, Object>) migrated.getBody().get("data");
        assertThat(data).containsEntry("mappings_created", 1).containsEntry("failed_students", List.of());
        assertThat(studentStandards.findAllByOrganization_IdAndAcademicYear_Id(
                organization.getId(), targetYear.getId())).singleElement().satisfies(mapping ->
                assertThat(mapping).extracting(row -> row.getStudent().getId(), row -> row.getStandard().getId())
                        .containsExactly(student.getId(), targetId));
    }

    @Test
    void flutterDriveConfigurationAuthCodeOnlyPayloadPassesContractValidation() {
        user.setPermissions(List.of("MANAGE_ORG_CONFIG"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> response = http.exchange("/homework/configure-drive", HttpMethod.POST,
                new HttpEntity<>(Map.of("authCode", "fixture-auth-code"), headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).containsEntry("success", false)
                .containsEntry("message", "Google Drive OAuth credentials are not configured on the server");
        assertThat(configurations.findByOrganization_IdAndConfigType(organization.getId(), "GOOGLE_DRIVE"))
                .isEmpty();
    }

    @Test
    void flutterBulkIdCardRequestReturnsPdfDataUrlForCurrentClassRoster() {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("ID Card Fixture", UUID.randomUUID() + "@example.com");
        addStudentToStandard(student, fixture);
        user.setRole("ADMIN");
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> response = http.exchange("/pdf-generation/id-cards/bulk", HttpMethod.POST,
                new HttpEntity<>(Map.of("standard_id", fixture.standard().getId(),
                        "template_name", "id_card/school_id_card"), headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        assertThat(data).containsEntry("cards", 1);
        String pdfUrl = (String) data.get("public_url");
        assertThat(pdfUrl).startsWith("data:application/pdf;base64,");
        byte[] pdf = java.util.Base64.getDecoder().decode(pdfUrl.substring(pdfUrl.indexOf(',') + 1));
        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    @Test
    void flutterStudentPhotoUploadAccepts110MbFixtureAndPersistsDownloadUrl() throws Exception {
        user.setPermissions(List.of("EDIT_STUDENT"));
        user = users.saveAndFlush(user);
        Student student = createStudent("Photo Size Fixture", UUID.randomUUID() + "@example.com");
        byte[] imageFixture = new byte[1_100_000];
        java.util.Arrays.fill(imageFixture, (byte) 0x41);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.IMAGE_JPEG);
        fileHeaders.setContentDispositionFormData("file", "fixture-photo.jpg");
        multipart.add("file", new HttpEntity<>(imageFixture, fileHeaders));

        ResponseEntity<Map> uploaded = http.exchange("/students/" + student.getId() + "/photo", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);

        assertThat(uploaded.getStatusCode()).as("photo upload response: %s", uploaded.getBody())
                .isEqualTo(HttpStatus.OK);
        assertThat(uploaded.getBody()).containsEntry("success", true);
        Map<String, Object> data = (Map<String, Object>) uploaded.getBody().get("data");
        String url = (String) data.get("url");
        assertThat(url).startsWith("/api/students/" + student.getId() + "/photo/").endsWith(".jpg");
        Student persisted = students.findByIdAndOrganization_Id(student.getId(), organization.getId()).orElseThrow();
        assertThat(persisted.getPhotoUrl()).isEqualTo(url);
        assertThat(persisted.getProfileImage()).isEqualTo(url);

        String filename = url.substring(url.lastIndexOf('/') + 1);
        HttpHeaders downloadHeaders = new HttpHeaders();
        downloadHeaders.setBearerAuth(headers.getFirst(HttpHeaders.AUTHORIZATION).substring(7));
        ResponseEntity<byte[]> downloaded = http.exchange("/students/" + student.getId() + "/photo/" + filename,
                HttpMethod.GET,
                new HttpEntity<>(downloadHeaders), byte[].class);
        assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(downloaded.getBody()).containsExactly(imageFixture);
    }

    @Test
    void flutterTemplateWiseBulkUploadReturnsJobAndPersistsGeneratedDocument() throws Exception {
        byte[] workbookBytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Students");
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("studentId");
            header.createCell(1).setCellValue("name");
            var student = sheet.createRow(1);
            student.createCell(0).setCellValue("fixture-1");
            student.createCell(1).setCellValue("Bulk Fixture Student");
            workbook.write(output);
            workbookBytes = output.toByteArray();
        }
        user.setRole("ADMIN");
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        fileHeaders.setContentDispositionFormData("file", "bulk-fixture.xlsx");
        multipart.add("file", new HttpEntity<>(workbookBytes, fileHeaders));
        multipart.add("templateName", "report-cards/preschool");
        multipart.add("templateType", "PRESCHOOL_REPORT_CARD");

        ResponseEntity<Map> response = http.exchange("/pdf-generation/bulk/generateTemplateWise", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        assertThat(data).containsEntry("rows", 1).containsEntry("message",
                "PDF generation started. Track progress using the bulk status endpoint.");
        String bulkId = (String) data.get("bulkRequestId");
        assertThat(bulkId).isNotBlank();
        List<GeneratedDocument> rows = List.of();
        for (int attempt = 0; attempt < 50; attempt++) {
            rows = generatedDocuments.findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
                    organization.getId(), bulkId);
            if (!rows.isEmpty() && rows.get(0).getStatus() != GeneratedDocumentStatus.PROCESSING) break;
            Thread.sleep(100);
        }
        assertThat(rows).singleElement().satisfies(row -> assertThat(row)
                .extracting(GeneratedDocument::getBulk, GeneratedDocument::getBulkRequestId,
                        GeneratedDocument::getReferenceId, GeneratedDocument::getStatus)
                .containsExactly(true, bulkId, null, GeneratedDocumentStatus.COMPLETED));
        assertThat(rows.get(0).getPublicUrl()).startsWith("/uploads/");
    }

    @Test
    void flutterStudyMaterialCreateFilterUpdateAndDeleteMatchModelContract() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard());
        subject.setName("Fixture Science");
        subject = subjects.saveAndFlush(subject);
        Integer subjectId = subject.getId();
        Integer standardId = fixture.standard().getId();
        user.setPermissions(List.of(
                "ADD_STUDY_MATERIAL", "EDIT_STUDY_MATERIAL", "DELETE_STUDY_MATERIAL"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("standard_id", standardId);
        body.put("subject_id", subjectId);
        body.put("title", "Fixture lab notes");
        body.put("description", "Flutter contract fixture");
        body.put("material_type", "FILE");
        body.put("file_url", "/uploads/study-materials/fixture.pdf");
        body.put("file_name", "fixture.pdf");
        body.put("file_type", "application/pdf");
        body.put("file_size", "2 KB");
        ResponseEntity<Map> created = http.exchange("/study-materials", HttpMethod.POST,
                new HttpEntity<>(body, headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> material = (Map<String, Object>) created.getBody().get("data");
        assertThat(material).containsEntry("title", "Fixture lab notes")
                .containsEntry("standard_id", standardId)
                .containsEntry("subject_id", subjectId)
                .containsEntry("file_url", "/uploads/study-materials/fixture.pdf")
                .containsEntry("file_name", "fixture.pdf")
                .containsEntry("file_type", "application/pdf")
                .containsEntry("file_size", "2 KB");
        Integer materialId = (Integer) material.get("id");
        assertThat(studyMaterials.findByIdAndOrganizationId(materialId, organization.getId()))
                .isPresent().get().satisfies(row ->
                        assertThat(row.getTitle()).isEqualTo("Fixture lab notes"));

        ResponseEntity<Map> listed = http.exchange(
                "/study-materials?standard_id=" + standardId + "&subject_id=" + subjectId
                        + "&search=lab&page=1&limit=5",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) listed.getBody().get("data")).singleElement().satisfies(row ->
                assertThat(row).containsEntry("id", materialId).containsEntry("title", "Fixture lab notes"));
        assertThat((Map<String, Object>) listed.getBody().get("pagination"))
                .containsEntry("total", 1).containsEntry("page", 1).containsEntry("limit", 5);

        body.put("title", "Updated lab notes");
        ResponseEntity<Map> updated = http.exchange("/study-materials/" + materialId,
                HttpMethod.PUT, new HttpEntity<>(body, headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) updated.getBody().get("data"))
                .containsEntry("id", materialId).containsEntry("title", "Updated lab notes");
        assertThat(studyMaterials.findByIdAndOrganizationId(materialId, organization.getId()))
                .isPresent().get().satisfies(row ->
                        assertThat(row.getTitle()).isEqualTo("Updated lab notes"));

        ResponseEntity<Map> deleted = http.exchange("/study-materials/" + materialId,
                HttpMethod.DELETE, new HttpEntity<>(headers), Map.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(deleted.getBody()).containsEntry("success", true);
        assertThat(studyMaterials.findByIdAndOrganizationId(materialId, organization.getId())).isEmpty();
    }

    @Test
    void flutterStudyMaterialMultipartUploadReturnsWorkingAuthenticatedDownloadUrl() throws Exception {
        user.setPermissions(List.of("ADD_STUDY_MATERIAL"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        byte[] fixtureBytes = "study material fixture".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String fixtureName = "contract-fixture-" + UUID.randomUUID() + ".txt";
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.TEXT_PLAIN);
        fileHeaders.setContentDispositionFormData("file", fixtureName);
        multipart.add("file", new HttpEntity<>(fixtureBytes, fileHeaders));
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<Map> uploaded = http.exchange("/study-materials/upload", HttpMethod.POST,
                new HttpEntity<>(multipart, headers), Map.class);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> data = (Map<String, Object>) uploaded.getBody().get("data");
        assertThat(data).containsEntry("file_name", fixtureName)
                .containsEntry("file_type", "text/plain").containsEntry("file_size", "1 KB");
        String fileUrl = (String) data.get("file_url");
        assertThat(fileUrl).startsWith("/uploads/study-materials/");

        java.nio.file.Path uploadRoot = java.nio.file.Path.of("uploads").toAbsolutePath().normalize();
        java.nio.file.Path uploadedPath = uploadRoot.resolve(fileUrl.substring("/uploads/".length()))
                .normalize();
        assertThat(uploadedPath.startsWith(uploadRoot)).isTrue();
        try {
            assertThat(java.nio.file.Files.readAllBytes(uploadedPath)).containsExactly(fixtureBytes);
            HttpHeaders downloadHeaders = new HttpHeaders();
            downloadHeaders.set(HttpHeaders.AUTHORIZATION, headers.getFirst(HttpHeaders.AUTHORIZATION));
            ResponseEntity<byte[]> downloaded = http.exchange(fileUrl, HttpMethod.GET,
                    new HttpEntity<>(downloadHeaders), byte[].class);
            assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(downloaded.getBody()).containsExactly(fixtureBytes);
        } finally {
            java.nio.file.Files.deleteIfExists(uploadedPath);
            java.nio.file.Path orgDir = uploadedPath.getParent();
            java.nio.file.Path materialDir = orgDir == null ? null : orgDir.getParent();
            if (orgDir != null) java.nio.file.Files.deleteIfExists(orgDir);
            if (materialDir != null) java.nio.file.Files.deleteIfExists(materialDir);
        }
    }

    @Test
    void dedicatedOnlineTestEditorPreservesMathAndLocksPublishedQuestions() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject(); subject.setOrganization(organization); subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard()); subject.setName("Editor Maths"); subject = subjects.saveAndFlush(subject);
        HttpHeaders headers = new HttpHeaders(); headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        HttpHeaders htmlHeaders = new HttpHeaders(); htmlHeaders.putAll(headers); htmlHeaders.setAccept(List.of(MediaType.TEXT_HTML));
        var page = http.exchange("/online-tests/form", HttpMethod.GET, new HttpEntity<>(htmlHeaders), String.class);
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).contains("data-test-editor", "Math Formula Editor", "Question Bank", "tex-mml-svg.js");
        String formula = "Solve \\(x^2 = 4\\)";
        var question = Map.of("question_text", formula, "marks", 3, "explanation", "<math><msqrt><mn>4</mn></msqrt></math>",
                "options", List.of(Map.of("option_text", "\\(2\\)", "is_correct", true), Map.of("option_text", "3", "is_correct", false)));
        var created = http.exchange("/online-tests/create", HttpMethod.POST,
                new HttpEntity<>(Map.of("title", "Math editor test", "standard_id", fixture.standard().getId(),
                        "subject_id", subject.getId(), "duration_minutes", 30, "questions", List.of(question)), headers), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        int id = ((Number) ((Map<?, ?>) created.getBody().get("data")).get("id")).intValue();
        var updated = http.exchange("/online-tests/" + id, HttpMethod.PUT,
                new HttpEntity<>(Map.of("questions", List.of(question)), headers), Map.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(onlineTestQuestions.findAllByTestIdOrderByOrderIndex(id)).singleElement()
                .satisfies(row -> assertThat(row.getQuestionText()).isEqualTo(formula));
        var bank = http.exchange("/online-tests/question-bank?subject_id=" + subject.getId(), HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(bank.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(bank.getBody().toString()).contains("Math editor test", formula);
        var published = http.exchange("/online-tests/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("status", "ACTIVE"), headers), Map.class);
        assertThat(published.getStatusCode()).isEqualTo(HttpStatus.OK);
        var blocked = http.exchange("/online-tests/" + id, HttpMethod.PUT,
                new HttpEntity<>(Map.of("questions", List.of(question)), headers), Map.class);
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var metadata = http.exchange("/online-tests/" + id, HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "Revised instructions test"), headers), Map.class);
        assertThat(metadata.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(onlineTestQuestions.findAllByTestIdOrderByOrderIndex(id)).hasSize(1);
    }

    @Test
    void primaryWorkspacePagesRenderWithoutTemplateErrors() {
        createTimetableFixture();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        for (String path : List.of("/dashboard", "/classes", "/subjects/manage", "/teachers",
                "/teacher-leaves", "/students", "/homework", "/lesson-plans", "/study-materials",
                "/online-tests", "/online-tests/form", "/exams", "/skills", "/events", "/holidays",
                "/enquiries", "/admissions", "/fee", "/fee/assign", "/fee/collection",
                "/academic-planner/list", "/syllabus-library", "/syllabus-library/assignments", "/my-syllabus",
                "/organization/organization-page", "/organization/academic-year", "/organization/configs",
                "/organization/migration", "/settings", "/access-control", "/profile",
                "/transport/routes", "/transport/vehicles", "/transport/students", "/transport/trips",
                "/timetable/class", "/lecture-timetable", "/attendance/class", "/attendance/subject",
                "/attendance/reports", "/team", "/reports")) {
            var response = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(response.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).as(path).contains("class=\"app-page", "Main navigation")
                    .doesNotContain("TemplateInputException", "Internal server error");
        }
    }

    @Test
    void listPagesRenderSharedToolbarBeforeEmptyState() {
        createTimetableFixture();
        HttpHeaders headers = new HttpHeaders(); headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        for (String path : List.of("/transport/students", "/transport/routes", "/transport/vehicles",
                "/homework", "/lesson-plans", "/skills")) {
            var response = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(response.getStatusCode()).as(path).isEqualTo(HttpStatus.OK);
            String html = response.getBody();
            assertThat(html).as(path).contains("ui-list-toolbar", "ui-list-empty", "No records found");
            assertThat(html.indexOf("ui-list-toolbar")).as(path + " toolbar above empty state")
                    .isLessThan(html.indexOf("ui-list-empty"));
            assertThat(html).doesNotContain("This page is connected to the school data service");
        }
    }

    @Test
    void editingSubjectCodePreservesClassAndTeacherAssignment() {
        TimetableFixture fixture = createTimetableFixture();
        Subject subject = new Subject();
        subject.setOrganization(organization); subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard()); subject.setName("Edit Subject"); subject.setActive(true);
        subject = subjects.saveAndFlush(subject);
        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setOrganization(organization); assignment.setAcademicYear(fixture.academicYear());
        assignment.setStandard(fixture.standard()); assignment.setSubject(subject); assignment.setUser(user);
        assignment.setType("SUBJECT_TEACHER");
        teacherAssignments.saveAndFlush(assignment);
        HttpHeaders headers = new HttpHeaders(); headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        for (Map<String, Object> payload : List.of(
                Map.<String, Object>of("name", "Edit Subject", "code", "ENG", "standardId", fixture.standard().getId(), "elective", true),
                Map.<String, Object>of("name", "Edit Subject", "code", "ENG2"))) {
            var response = http.exchange("/subjects/" + subject.getId(), HttpMethod.PUT, new HttpEntity<>(payload, headers), Map.class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            var saved = subjects.findById(subject.getId()).orElseThrow();
            assertThat(saved.getStandard().getId()).isEqualTo(fixture.standard().getId());
            assertThat(saved.getAcademicYear().getId()).isEqualTo(fixture.academicYear().getId());
            assertThat(saved.isElective()).isTrue();
            assertThat(teacherAssignments.findById(assignment.getId()).orElseThrow().getSubject().getId()).isEqualTo(subject.getId());
        }
        var listed = http.exchange("/subjects/list", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(listed.getBody().toString()).contains("Edit Subject", "ENG2");
    }

    @Test
    void legacyLockedIdCardIsVisibleAndCanBeUnpublishedUnlockedAndRegenerated() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Legacy Card", "legacy-card@example.com");
        addStudentToStandard(student, fixture);
        // A later-created enrollment must not override the session year's class.
        AcademicYear futureYear = new AcademicYear(); futureYear.setOrganization(organization);
        futureYear.setName("2027-2028"); futureYear.setStartDate(LocalDate.of(2027, 7, 1));
        futureYear.setEndDate(LocalDate.of(2028, 6, 30)); futureYear = academicYears.saveAndFlush(futureYear);
        Standard futureClass = new Standard(); futureClass.setOrganization(organization); futureClass.setAcademicYear(futureYear);
        futureClass.setClassName("Next class"); futureClass = standards.saveAndFlush(futureClass);
        StudentStandard futureEnrollment = new StudentStandard(); futureEnrollment.setOrganization(organization);
        futureEnrollment.setStudent(student); futureEnrollment.setStandard(futureClass); futureEnrollment.setAcademicYear(futureYear);
        studentStandards.saveAndFlush(futureEnrollment);
        var template = new com.ellifo.backend.entity.DocTemplate();
        template.setTitle("school_id_card.html"); template.setType("ID_CARD"); template.setCategory("ID_CARD");
        template.setOrganizationId(organization.getId()); template = docTemplates.saveAndFlush(template);
        var document = new com.ellifo.backend.entity.GeneratedDocument();
        document.setOrganizationId(organization.getId()); document.setAcademicYearId(fixture.academicYear().getId());
        document.setTemplateType("ID_CARD"); document.setReferenceId(student.getId());
        document.setStatus(com.ellifo.backend.constants.GeneratedDocumentStatus.COMPLETED);
        document.setFilename("legacy.pdf"); document.setFilePath("/uploads/legacy.pdf");
        document.setPublished(true); document.setLocked(true);
        document.setRequestPayload("{\"templateName\":\"id_card/school_id_card\",\"studentId\":" + student.getId() + "}");
        document = generatedDocuments.saveAndFlush(document);
        HttpHeaders headers = new HttpHeaders(); headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        var status = http.exchange("/pdf-generation/documents/students?templateId=" + template.getId()
                + "&standardId=" + fixture.standard().getId(), HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(status.getStatusCode()).isEqualTo(HttpStatus.OK);
        var row = (Map<?, ?>) ((List<?>) status.getBody().get("data")).get(0);
        assertThat(row.get("id")).isEqualTo(document.getId());
        assertThat(row.get("isLocked")).isEqualTo(true); assertThat(row.get("isPublished")).isEqualTo(true);
        assertThat(row.get("public_url")).isEqualTo("/uploads/legacy.pdf");
        var payload = Map.of("templateId", template.getId(), "templateType", "ID_CARD", "templateName", "id_card/school_id_card",
                "studentId", student.getId(), "standardId", fixture.standard().getId());
        assertThat(http.exchange("/pdf-generation/generate-single-server", HttpMethod.POST,
                new HttpEntity<>(payload, headers), Map.class).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(http.exchange("/pdf-generation/documents/publish", HttpMethod.POST,
                new HttpEntity<>(Map.of("templateId", template.getId(), "standardId", fixture.standard().getId(),
                        "studentId", student.getId(), "published", false), headers), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.exchange("/pdf-generation/toggle-lock", HttpMethod.POST,
                new HttpEntity<>(Map.of("id", document.getId(), "is_locked", false), headers), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.exchange("/pdf-generation/generate-single-server", HttpMethod.POST,
                new HttpEntity<>(payload, headers), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        var saved = generatedDocuments.findById(document.getId()).orElseThrow();
        assertThat(saved.getTemplateId()).isEqualTo(template.getId());
        assertThat(saved.getLocked()).isFalse(); assertThat(saved.getPublished()).isFalse();
        assertThat(saved.getFilePath()).isNotEqualTo("/uploads/legacy.pdf");
    }

    @Test
    void studentDocumentDispatchTracksEachDocumentTypeAndPublication() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Dispatch", "dispatch@example.com");
        addStudentToStandard(student, fixture);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        for (String type : List.of("ID_CARD", "LC", "BF", "CERTIFICATE")) {
            var template = new com.ellifo.backend.entity.DocTemplate();
            template.setTitle("dispatch-" + type); template.setType(type); template.setCategory(type);
            template.setOrganizationId(organization.getId()); template = docTemplates.saveAndFlush(template);
            var document = new com.ellifo.backend.entity.GeneratedDocument();
            document.setOrganizationId(organization.getId()); document.setAcademicYearId(fixture.academicYear().getId());
            document.setTemplateId(template.getId()); document.setTemplateType(type); document.setReferenceId(student.getId());
            document.setStatus(com.ellifo.backend.constants.GeneratedDocumentStatus.COMPLETED);
            document.setFilename("dispatch.pdf"); document.setFilePath("/uploads/dispatch.pdf");
            document.setPublicUrl("/uploads/dispatch.pdf"); document.setPublished(false); document.setLocked(false);
            document.setRequestPayload(Map.of("standardId", fixture.standard().getId()));
            document = generatedDocuments.saveAndFlush(document);
            String design = switch (type) {
                case "ID_CARD" -> "id_card/school_id_card";
                case "LC" -> "lc/lc_1";
                case "BF" -> "bf/bf_1";
                default -> "certificate/certificate";
            };
            var generation = http.exchange("/pdf-generation/generate-single-server", HttpMethod.POST,
                    new HttpEntity<>(Map.of("templateId", template.getId(), "templateType", type,
                            "templateName", design, "standardId", fixture.standard().getId(), "studentId", student.getId()), headers), Map.class);
            assertThat(generation.getStatusCode()).as(type + " generation: " + generation.getBody()).isEqualTo(HttpStatus.OK);
            document = generatedDocuments.findById(document.getId()).orElseThrow();
            assertThat(document.getFilePath()).isNotEqualTo("/uploads/dispatch.pdf");
            var generatedFile = java.nio.file.Path.of("target", "test-uploads", "pdf", document.getFilePath().substring("/uploads/".length()));
            try (var pdf = org.apache.pdfbox.Loader.loadPDF(java.nio.file.Files.readAllBytes(generatedFile))) {
                assertThat(pdf.getNumberOfPages()).isGreaterThan(0);
                assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(pdf)).contains(type.equals("CERTIFICATE") ? "Certificate" : "Dispatch");
            } catch (java.io.IOException exception) { throw new java.io.UncheckedIOException(exception); }
            var response = http.exchange("/pdf-generation/documents/students?templateId=" + template.getId()
                    + "&standardId=" + fixture.standard().getId(), HttpMethod.GET, new HttpEntity<>(headers), Map.class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().toString()).contains("COMPLETED", document.getPublicUrl());
            for (boolean published : List.of(true, false)) {
                var publication = http.exchange("/pdf-generation/documents/publish", HttpMethod.POST,
                        new HttpEntity<>(Map.of("templateId", template.getId(), "standardId", fixture.standard().getId(),
                                "studentId", student.getId(), "published", published), headers), Map.class);
                assertThat(publication.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(generatedDocuments.findById(document.getId()).orElseThrow().getPublished()).isEqualTo(published);
            }
        }
    }

    @Test
    void regeneratingReportUsesTheExamProviderAndPersistsTheUpdatedDocument() throws Exception {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Report Marks", "report-marks@example.com");
        addStudentToStandard(student, fixture);
        Subject subject = new Subject();
        subject.setOrganization(organization); subject.setAcademicYear(fixture.academicYear());
        subject.setStandard(fixture.standard()); subject.setName("English"); subject.setCode("ENG");
        subject.setActive(true); subject = subjects.saveAndFlush(subject);
        Exam exam = new Exam();
        exam.setOrganizationId(organization.getId()); exam.setAcademicYearId(fixture.academicYear().getId());
        exam.setStandardId(fixture.standard().getId()); exam.setSubjectId(subject.getId());
        exam.setTitle("PT-1"); exam.setExamType(ExamType.UNIT_TEST);
        exam.setMaxMarks(new BigDecimal("20")); exam.setStartDate(LocalDate.now()); exam.setEndDate(LocalDate.now());
        exam = exams.saveAndFlush(exam);
        jdbc.update("INSERT INTO exam_results (exam_id, student_id, marks, max_marks, is_absent) VALUES (?, ?, ?, ?, false)",
                exam.getId(), student.getId(), new BigDecimal("18"), new BigDecimal("20"));
        var template = new com.ellifo.backend.entity.DocTemplate();
        template.setTitle("report-cards/class-xi"); template.setType("REPORT_CARD");
        template.setCategory("REPORT_CARD"); template.setOrganizationId(organization.getId());
        template = docTemplates.saveAndFlush(template);
        var configuration = new com.ellifo.backend.entity.ReportCardConfiguration();
        configuration.setOrganizationId(organization.getId()); configuration.setAcademicYearId(fixture.academicYear().getId());
        configuration.setTemplateId(template.getId()); configuration.setStandardId(fixture.standard().getId());
        configuration.setConfigData(Map.of("exams", Map.of("pt1", List.of(exam.getId()))));
        reportCardConfigurations.saveAndFlush(configuration);
        var existing = new com.ellifo.backend.entity.GeneratedDocument();
        existing.setOrganizationId(organization.getId()); existing.setAcademicYearId(fixture.academicYear().getId());
        existing.setTemplateId(template.getId()); existing.setTemplateType("REPORT_CARD");
        existing.setReferenceId(student.getId()); existing.setFilename("old-empty-report.pdf");
        existing.setFilePath("/uploads/old-empty-report.pdf"); existing.setLocked(false); existing.setPublished(false);
        existing.setRequestPayload(Map.of("standardId", fixture.standard().getId()));
        existing = generatedDocuments.saveAndFlush(existing);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange("/pdf-generation/generate-single-server", HttpMethod.POST,
                new HttpEntity<>(Map.of("templateId", template.getId(), "templateType", "REPORT_CARD",
                        "standardId", fixture.standard().getId(), "studentId", student.getId()), headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        var persisted = generatedDocuments.findById(existing.getId()).orElseThrow();
        assertThat(persisted.getFilePath()).isNotEqualTo("/uploads/old-empty-report.pdf");
        assertThat(persisted.getDataJson().at("/subjects/0/name").asText()).isEqualTo("English");
        assertThat(persisted.getDataJson().at("/subjects/0/pt1Obt").asDouble()).isEqualTo(18d);
        assertThat(persisted.getLocked()).isTrue();
        var file = java.nio.file.Path.of("target", "test-uploads", "pdf", persisted.getFilePath().substring("/uploads/".length()));
        try (var pdf = org.apache.pdfbox.Loader.loadPDF(java.nio.file.Files.readAllBytes(file))) {
            assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(pdf)).contains("English", "18.0");
        } finally { java.nio.file.Files.deleteIfExists(file); }
    }

    @Test
    void flutterReportCardConfigurationAndStudentListMatchRepositoryModelsAndPersist() {
        TimetableFixture fixture = createTimetableFixture();
        Student student = createStudent("Report Card Fixture", "report-card-fixture@example.com");
        addStudentToStandard(student, fixture);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Integer templateId = 7421;
        Integer standardId = fixture.standard().getId();
        Map<String, Object> config = Map.of(
                "show_logo", true,
                "title", "Annual report fixture",
                "columns", List.of("subject", "score", "grade"));
        Map<String, Object> payload = Map.of(
                "templateId", templateId, "standardId", standardId, "config", config);

        ResponseEntity<Map> saved = http.exchange("/pdf-generation/report-card/config",
                HttpMethod.PUT, new HttpEntity<>(payload, headers), Map.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> savedData = (Map<String, Object>) saved.getBody().get("data");
        assertThat(savedData).containsEntry("template_id", templateId)
                .containsEntry("standard_id", standardId).containsEntry("is_published", false);
        assertThat((Map<String, Object>) savedData.get("config_data")).containsAllEntriesOf(config);
        assertThat(reportCardConfigurations.findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
                organization.getId(), fixture.academicYear().getId(), templateId, standardId))
                .isPresent().get().satisfies(row ->
                        assertThat(row.getConfigData()).containsAllEntriesOf(config));

        ResponseEntity<Map> fetched = http.exchange(
                "/pdf-generation/report-card/config?templateId=" + templateId + "&standardId=" + standardId,
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((Map<String, Object>) fetched.getBody().get("data"))
                .containsEntry("id", savedData.get("id"));
        ResponseEntity<Map> configurations = http.exchange("/pdf-generation/report-card/configs",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<Map>) configurations.getBody().get("data")).singleElement().satisfies(row ->
                assertThat(row).containsEntry("template_id", templateId).containsEntry("standard_id", standardId));

        ResponseEntity<Map> studentsResponse = http.exchange(
                "/pdf-generation/report-card/students?templateId=" + templateId + "&standardId=" + standardId,
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<Map>) studentsResponse.getBody().get("data")).singleElement().satisfies(row ->
                assertThat(row).containsEntry("studentId", student.getId())
                        .containsEntry("studentName", "Report Card Fixture Student")
                        .containsEntry("status", "NOT_GENERATED"));
    }

    @Test
    void flutterTemplateRepositoryListAcceptsSpringDataEnvelopeAndModelFields() {
        DocTemplate template = new DocTemplate();
        template.setTitle("Fixture invoice template");
        template.setDisplayName("Invoice fixture");
        template.setType("INVOICE");
        template.setCategory("FINANCE");
        template.setFavorite(false);
        template.setPremium(false);
        template.setStatus("ACTIVE");
        template.setTags(List.of("fixture", "invoice"));
        template.setOrganizationId(organization.getId());
        template.setCreatedAt(Instant.now());
        template = docTemplates.saveAndFlush(template);
        Integer templateId = template.getId();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> response = http.exchange("/templates", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) response.getBody().get("data")).anySatisfy(row ->
                assertThat(row).containsEntry("id", templateId)
                        .containsEntry("title", "Fixture invoice template")
                        .containsEntry("display_name", "Invoice fixture")
                        .containsEntry("type", "INVOICE")
                        .containsEntry("category", "FINANCE")
                        .containsEntry("status", "ACTIVE"));
    }

    @Test
    void flutterRegistrationContactLeadMatchesNodeValidationStatusAndPersistence() {
        long before = contactEnquiries.count();
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("name", "Registration Lead - Fixture School");
        payload.put("email", "registration-fixture@example.com");
        payload.put("phone", "5551112222");
        payload.put("subject", "Registration Lead: Fixture School (fixture-school.ellifo.com)");
        payload.put("message", "Initiated campus portal registration for fixture-school");
        payload.put("organization_name", "Fixture School");
        payload.put("city", "Fixture City");
        payload.put("extra_data", Map.of("slug", "fixture-school", "country", "India"));

        ResponseEntity<Map> created = http.exchange("/public/contact", HttpMethod.POST,
                new HttpEntity<>(payload), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).containsEntry("success", true);
        Integer id = (Integer) ((Map<String, Object>) created.getBody().get("data")).get("id");
        assertThat(contactEnquiries.findById(id)).isPresent().get().satisfies(row -> {
            assertThat(row.getName()).isEqualTo("Registration Lead - Fixture School");
            assertThat(row.getEmail()).isEqualTo("registration-fixture@example.com");
            assertThat(row.getMessage()).contains("Initiated campus portal registration");
            assertThat(row.getOrganizationName()).isEqualTo("Fixture School");
            assertThat(row.getCity()).isEqualTo("Fixture City");
            assertThat(row.getExtraData()).containsEntry("slug", "fixture-school");
        });
        assertThat(contactEnquiries.count()).isEqualTo(before + 1);

        Map<String, Object> invalid = new java.util.LinkedHashMap<>(payload);
        invalid.remove("message");
        ResponseEntity<Map> rejected = http.exchange("/public/contact", HttpMethod.POST,
                new HttpEntity<>(invalid), Map.class);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rejected.getBody()).containsEntry("success", false);
        assertThat(contactEnquiries.count()).isEqualTo(before + 1);
    }

    @Test
    void registrationRejectsInvalidAndDuplicateSchoolCodesWithoutCreatingAccounts() {
        String email = "slug-validation-" + UUID.randomUUID() + "@example.com";
        organization.setSlug("apsc");
        organizations.saveAndFlush(organization);
        Map<String, Object> school = new java.util.HashMap<>();
        school.put("name", "School Code Validation");
        Map<String, Object> payload = Map.of("user", Map.of(
                "first_name", "Fixture", "last_name", "Admin",
                "email", email, "password", "fixture-password-123"), "organization", school);
        long count = organizations.count();
        for (String invalid : List.of("", "a", "abcdefg", "-ab", "ab-", "a b", "AB", "a.b")) {
            school.put("slug", invalid);
            assertThat(http.postForEntity("/auth/register", payload, Map.class).getStatusCode())
                    .as("school code %s", invalid).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        school.remove("slug");
        assertThat(http.postForEntity("/auth/register", payload, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        school.put("slug", "apsc");
        assertThat(http.postForEntity("/auth/register", payload, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(organizations.count()).isEqualTo(count);
        assertThat(users.existsByEmailIgnoreCase(email)).isFalse();
    }

    @Test
    void flutterRegistrationCreatesCurrentYearVerifiedAdminAndCompleteSessionResponse() {
        String email = "registration-" + UUID.randomUUID() + "@example.com";
        String slug = UUID.randomUUID().toString().substring(0, 6);
        Map<String, Object> payload = Map.of(
                "user", Map.of(
                        "first_name", "Fixture", "last_name", "Administrator",
                        "email", email, "password", "fixture-password-123",
                        "phone", "+91 5551234567", "user_type", "SCHOOL"),
                "organization", Map.of(
                        "name", "Fixture Registration School", "slug", slug,
                        "website", "https://fixture.example", "city", "Fixture City",
                        "state", "Maharashtra", "country", "India", "postal_code", "400001",
                        "udise_code", "FIXTURE-1", "organization_type", "SCHOOL",
                        "extra_data", Map.of("enrollment_tier", "starter")));

        ResponseEntity<Map> response = http.exchange("/auth/register", HttpMethod.POST,
                new HttpEntity<>(payload), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> userData = (Map<String, Object>) response.getBody().get("user");
        Map<String, Object> organizationData = (Map<String, Object>) response.getBody().get("organization");
        assertThat(response.getBody()).containsEntry("success", true)
                .containsKey("token").containsKey("refreshToken");
        assertThat(userData).containsEntry("email", email).containsEntry("role", "ADMIN")
                .containsEntry("is_verified", true).containsEntry("phone", "+91 5551234567");
        assertThat(organizationData).containsEntry("name", "Fixture Registration School")
                .containsEntry("slug", slug).containsEntry("email", email)
                .containsEntry("phone", "+91 5551234567");
        Integer organizationId = (Integer) organizationData.get("id");
        Integer academicYearId = (Integer) organizationData.get("current_academic_year_id");
        assertThat(academicYearId).isNotNull();
        assertThat(academicYears.findById(academicYearId)).isPresent().get().satisfies(year -> {
            assertThat(year.isCurrent()).isTrue();
            assertThat(year.isActive()).isTrue();
            assertThat(year.getName()).matches("\\d{4}-\\d{4}");
            assertThat(year.getEndDate()).isAfter(year.getStartDate());
            assertThat(year.getOrganization().getId()).isEqualTo(organizationId);
        });
        assertThat(organizations.findById(organizationId)).isPresent().get().satisfies(org -> {
            assertThat(org.getCurrentAcademicYear().getId()).isEqualTo(academicYearId);
            assertThat(org.getEmail()).isEqualTo(email);
            assertThat(org.getPhone()).isEqualTo("+91 5551234567");
        });
        assertThat(users.findAllByEmailIgnoreCase(email)).singleElement().satisfies(admin ->
                assertThat(admin.isVerified()).isTrue());
    }

    @Test
    void flutterOrganizationPageTrailingSlashReturnsOrganizationFieldAndModelShape() {
        TimetableFixture fixture = createTimetableFixture();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        ResponseEntity<Map> response = http.exchange("/organizations/", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("success", true).containsKey("organization");
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("organization");
        assertThat(data).containsEntry("id", organization.getId())
                .containsEntry("name", "Example School")
                .containsEntry("current_academic_year_id", fixture.academicYear().getId())
                .containsEntry("is_active", true);
    }

    @Test
    void flutterRegistrationLocationPickersReturnNodeCompatibleCountryStateAndCityLists() {
        ResponseEntity<Map> countries = http.getForEntity("/public/locations/countries", Map.class);
        assertThat(countries.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(countries.getBody()).containsEntry("success", true);
        List<Map<String, Object>> countryRows = (List<Map<String, Object>>) countries.getBody().get("data");
        assertThat(countryRows).isNotEmpty().anySatisfy(row ->
                assertThat(row).containsEntry("iso2", "IN").containsEntry("name", "India"));

        ResponseEntity<Map> states = http.getForEntity("/public/locations/countries/IN/states", Map.class);
        assertThat(states.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> stateRows = (List<Map<String, Object>>) states.getBody().get("data");
        assertThat(stateRows).isNotEmpty().anySatisfy(row ->
                assertThat(row).containsEntry("iso2", "MH").containsEntry("name", "Maharashtra"));

        ResponseEntity<Map> cities = http.getForEntity(
                "/public/locations/countries/IN/states/MH/cities", Map.class);
        assertThat(cities.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cities.getBody()).containsEntry("success", true);
        assertThat((List<?>) cities.getBody().get("data")).isNotEmpty();
    }

    @Test
    void flutterTenantResolveReturnsPublicPortalSchoolAtTopLevel() {
        organization.setSlug("fixture-school");
        organizations.saveAndFlush(organization);
        ResponseEntity<Map> resolved = http.getForEntity(
                "/public/tenant/resolve?slug=fixture-school", Map.class);
        assertThat(resolved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resolved.getBody()).containsEntry("success", true);
        assertThat((Map<String, Object>) resolved.getBody().get("school"))
                .containsEntry("id", organization.getId())
                .containsEntry("name", organization.getName())
                .containsEntry("slug", "fixture-school")
                .containsKey("logo_url");
    }

    @Test
    void flutterOrganizationUpdateAndPublicTokenRepositoryResponsesPersistCorrectly() {
        createTimetableFixture();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        Map<String, Object> update = new java.util.LinkedHashMap<>();
        update.put("id", organization.getId());
        update.put("name", "Updated Fixture School");
        update.put("email", "updated-fixture@example.com");
        update.put("phone", "+91 5551112222");
        update.put("city", "Pune");
        update.put("state", "Maharashtra");
        update.put("country", "India");
        update.put("postal_code", "411001");
        update.put("organization_type", "SCHOOL");
        update.put("udise_code", "UPDATE-FIXTURE");

        ResponseEntity<Map> saved = http.exchange("/organizations/update", HttpMethod.POST,
                new HttpEntity<>(update, headers), Map.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> savedData = (Map<String, Object>) saved.getBody().get("data");
        assertThat(savedData).containsEntry("id", organization.getId())
                .containsEntry("name", "Updated Fixture School")
                .containsEntry("email", "updated-fixture@example.com")
                .containsEntry("phone", "+91 5551112222")
                .containsEntry("city", "Pune")
                .containsEntry("postal_code", "411001");
        assertThat(organizations.findById(organization.getId())).isPresent().get().satisfies(row -> {
            assertThat(row.getName()).isEqualTo("Updated Fixture School");
            assertThat(row.getCity()).isEqualTo("Pune");
            assertThat(row.getUdiseCode()).isEqualTo("UPDATE-FIXTURE");
        });

        ResponseEntity<Map> token = http.exchange("/organizations/public-token", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(token.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> tokenData = (Map<String, Object>) token.getBody().get("data");
        assertThat(tokenData).containsKeys("public_token", "enquiry_url", "admission_url");
        assertThat(tokenData.get("enquiry_url").toString())
                .contains("/public/enquiry/" + tokenData.get("public_token"));
        ResponseEntity<Map> regenerated = http.exchange("/organizations/regenerate-public-token",
                HttpMethod.POST, new HttpEntity<>(headers), Map.class);
        assertThat(regenerated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) regenerated.getBody().get("data"))
                .containsKeys("public_token", "enquiry_url", "admission_url");
        assertThat(organizations.findById(organization.getId()).orElseThrow().getPublicToken())
                .isEqualTo(((Map<String, Object>) regenerated.getBody().get("data")).get("public_token"));
    }

    @Test
    void flutterOrganizationLogoAndStampMultipartUploadsPersistAndReturnDownloadableUrls() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        byte[] pngFixture = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3};
        List<String> uploadedUrls = new java.util.ArrayList<>();
        try {
            for (String assetType : List.of("logo", "stamp")) {
                LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
                HttpHeaders fileHeaders = new HttpHeaders();
                fileHeaders.setContentType(MediaType.IMAGE_PNG);
                fileHeaders.setContentDispositionFormData("file", assetType + "-fixture.png");
                multipart.add("file", new HttpEntity<>(pngFixture, fileHeaders));
                HttpHeaders uploadHeaders = new HttpHeaders();
                uploadHeaders.setBearerAuth(headers.getFirst(HttpHeaders.AUTHORIZATION).substring(7));
                uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

                ResponseEntity<Map> uploaded = http.exchange("/organizations/upload-" + assetType,
                        HttpMethod.POST, new HttpEntity<>(multipart, uploadHeaders), Map.class);
                assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.OK);
                Map<String, Object> data = (Map<String, Object>) uploaded.getBody().get("data");
                assertThat(data.get("url").toString()).startsWith("/api/organizations/assets/" + assetType + "/");
                uploadedUrls.add((String) data.get("url"));
                Organization saved = organizations.findById(organization.getId()).orElseThrow();
                assertThat(assetType.equals("logo") ? saved.getLogoUrl() : saved.getStampUrl())
                        .isEqualTo(data.get("url"));

                String downloadPath = ((String) data.get("url")).replaceFirst("^/api", "");
                ResponseEntity<byte[]> download = http.exchange(downloadPath, HttpMethod.GET,
                        new HttpEntity<>(headers), byte[].class);
                assertThat(download.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(download.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
                assertThat(download.getBody()).containsExactly(pngFixture);
            }
        } finally {
            for (String url : uploadedUrls) {
                String[] parts = url.substring("/api/organizations/assets/".length()).split("/");
                Path fixtureFile = Path.of("target/test-organization-assets", organization.getId().toString(),
                        parts[0], parts[1]).toAbsolutePath().normalize();
                Files.deleteIfExists(fixtureFile);
            }
        }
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

        ResponseEntity<Map> rolePermissions = http.exchange("/users/permissions/role/TEACHER",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(rolePermissions.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> roleRows = (List<Map>) rolePermissions.getBody().get("permissions");
        assertThat(roleRows).isNotEmpty();
        ResponseEntity<Map> reset = http.exchange("/users/permissions/role/TEACHER/reset", HttpMethod.POST,
                new HttpEntity<>(Map.of(), headers), Map.class);
        assertThat(reset.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<Map>) reset.getBody().get("permissions")).isNotEmpty();
        ResponseEntity<Map> reloadedRole = http.exchange("/users/permissions/role/TEACHER",
                HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(reloadedRole.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reloadedRole.getBody().get("permissions")).isEqualTo(reset.getBody().get("permissions"));
    }

    @Test
    void studentAndParentRoleResetReturnsNodeDefaultsAndPersistsFullPermissionSets() {
        user.setRole("ADMIN");
        user = users.saveAndFlush(user);
        User student = createRoleUser("STUDENT", List.of("VIEW_LESSON_PLAN"));
        User parent = createRoleUser("PARENT", List.of("VIEW_LESSON_PLAN"));
        OrganizationConfiguration override = new OrganizationConfiguration();
        override.setOrganization(organization);
        override.setConfigType("ROLE_DEFAULT_PERMISSIONS");
        override.setConfigData(Map.of(
                "STUDENT", List.of("VIEW_LESSON_PLAN"),
                "PARENT", List.of("VIEW_LESSON_PLAN")));
        override.setCreatedBy(user.getId());
        configurations.saveAndFlush(override);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());

        ResponseEntity<Map> studentBefore = http.exchange("/users/permissions/role/STUDENT", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(studentBefore.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertRolePermission(studentBefore.getBody(), "Lesson Plan", "VIEW");
        assertRolePermissions(studentBefore.getBody(), "Student", List.of());

        ResponseEntity<Map> studentReset = http.exchange("/users/permissions/role/STUDENT/reset", HttpMethod.POST,
                new HttpEntity<>(Map.of(), headers), Map.class);
        assertThat(studentReset.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(users.findById(student.getId()).orElseThrow().getPermissions())
                .contains("VIEW_STUDENT", "VIEW_ATTENDANCE", "VIEW_FEE", "VIEW_LESSON_PLAN")
                .hasSizeGreaterThan(10);
        assertRolePermission(studentReset.getBody(), "Student", "VIEW");
        assertRolePermission(studentReset.getBody(), "Fee", "VIEW");
        assertRolePermission(studentReset.getBody(), "Student Self-Service", "VIEW_DOCUMENTS");
        assertThat(configurations.findByOrganization_IdAndConfigType(
                organization.getId(), "ROLE_DEFAULT_PERMISSIONS")).get()
                .satisfies(row -> assertThat(row.getConfigData()).doesNotContainKey("STUDENT"));

        ResponseEntity<Map> parentBefore = http.exchange("/users/permissions/role/PARENT", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(parentBefore.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertRolePermissions(parentBefore.getBody(), "Parent Access", List.of());
        assertRolePermission(parentBefore.getBody(), "Lesson Plan", "VIEW");

        ResponseEntity<Map> parentReset = http.exchange("/users/permissions/role/PARENT/reset", HttpMethod.POST,
                new HttpEntity<>(Map.of(), headers), Map.class);
        assertThat(parentReset.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(users.findById(parent.getId()).orElseThrow().getPermissions())
                .contains("VIEW_CHILD_STUDENT", "VIEW_CHILD_ATTENDANCE", "VIEW_CHILD_FEES",
                        "VIEW_FEE", "VIEW_LESSON_PLAN")
                .hasSizeGreaterThan(8);
        assertRolePermission(parentReset.getBody(), "Parent Access", "VIEW_STUDENT");
        assertRolePermission(parentReset.getBody(), "Parent Access", "VIEW_ATTENDANCE");
        assertRolePermission(parentReset.getBody(), "Parent Access", "VIEW_FEES");
        assertRolePermission(parentReset.getBody(), "Parent Access", "VIEW_DOCUMENTS");
        assertThat(configurations.findByOrganization_IdAndConfigType(
                organization.getId(), "ROLE_DEFAULT_PERMISSIONS")).get()
                .satisfies(row -> assertThat(row.getConfigData()).doesNotContainKey("PARENT"));
    }

    private void assertRolePermission(Map response, String entity, String permission) {
        assertThat(rolePermissions(response, entity)).contains(permission);
    }

    private void assertRolePermissions(Map response, String entity, List<String> permissions) {
        assertThat(rolePermissions(response, entity)).containsExactlyElementsOf(permissions);
    }

    private List<String> rolePermissions(Map response, String entity) {
        List<Map> rows = (List<Map>) response.get("permissions");
        return (List<String>) rows.stream().filter(row -> entity.equals(row.get("entity")))
                .findFirst().orElseThrow().get("userpermission");
    }

    private User createRoleUser(String role, List<String> permissions) {
        User account = new User();
        account.setFirstName("Role Fixture");
        account.setLastName(role);
        account.setEmail(UUID.randomUUID() + "@example.com");
        account.setPassword(encoder.encode(PASSWORD));
        account.setOrganization(organization);
        account.setRole(role);
        account.setPermissions(permissions.stream().map(permission -> (Object) permission).toList());
        return users.saveAndFlush(account);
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

        ResponseEntity<byte[]> classTemplate = http.exchange(
                "/student-import-export/template/" + fixture.standard().getId(), HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        assertThat(classTemplate.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(classTemplate.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("student_template_" + fixture.standard().getId() + ".xlsx");
        assertThat(classTemplate.getBody()).startsWith((byte) 'P', (byte) 'K');
        ResponseEntity<byte[]> genericTemplate = http.exchange("/students/getStudentExcelTemplate",
                HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
        assertThat(genericTemplate.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(genericTemplate.getBody()).startsWith((byte) 'P', (byte) 'K');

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
    void flutterTeacherSignatureUploadAndDownloadUseMultipartAndPersistUrl() throws Exception {
        User teacher = createTeacher(List.of());
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        byte[] signatureBytes = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 5, 6};
        LinkedMultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.IMAGE_PNG);
        fileHeaders.setContentDispositionFormData("file", "signature-fixture.png");
        multipart.add("file", new HttpEntity<>(signatureBytes, fileHeaders));
        multipart.add("userId", teacher.getId().toString());
        HttpHeaders uploadHeaders = new HttpHeaders();
        uploadHeaders.setBearerAuth(headers.getFirst(HttpHeaders.AUTHORIZATION).substring(7));
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<Map> uploaded = http.exchange("/users/upload-signature", HttpMethod.POST,
                new HttpEntity<>(multipart, uploadHeaders), Map.class);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        String url = ((Map<String, Object>) uploaded.getBody().get("data")).get("url").toString();
        assertThat(url).startsWith("/api/users/signature/" + teacher.getId() + "/");
        assertThat(users.findById(teacher.getId())).isPresent().get().satisfies(row ->
                assertThat(row.getDigitalSignature()).isEqualTo(url));
        ResponseEntity<byte[]> downloaded = http.exchange(url.substring("/api".length()), HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
        assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(downloaded.getBody()).containsExactly(signatureBytes);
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
    void flutterTimetableStandardTeacherReadAndCopyWeekReturnPersistedPeriods() {
        TimetableFixture fixture = createTimetableFixture();
        user.setRole("ADMIN");
        user.setPermissions(List.of("ADD_TIMETABLE", "VIEW_TIMETABLE"));
        user = users.saveAndFlush(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login(PASSWORD).getBody().accessToken());
        User teacher = createTeacher(List.of());
        Timetable source = saveTimetable(
                fixture, LocalTime.of(9, 0), LocalTime.of(10, 0), TimetablePeriodType.LECTURE);
        source.setUser(teacher);
        source.setSpecificDate(LocalDate.of(2026, 4, 6));
        timetables.saveAndFlush(source);

        ResponseEntity<Map> standardRows = http.exchange("/timetables/standard/" + fixture.standard().getId()
                        + "?date=2026-04-06", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<Map<String, Object>>) standardRows.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", source.getId())
                        .containsEntry("standard_id", fixture.standard().getId())
                        .containsEntry("specific_date", "2026-04-06"));
        ResponseEntity<Map> teacherRows = http.exchange("/timetables/teacher/" + teacher.getId()
                        + "?date=2026-04-06", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat((List<Map<String, Object>>) teacherRows.getBody().get("data"))
                .anySatisfy(row -> assertThat(row).containsEntry("id", source.getId())
                        .containsEntry("user_id", teacher.getId()));

        ResponseEntity<Map> copied = http.exchange("/timetables/copy-week", HttpMethod.POST,
                new HttpEntity<>(Map.of("from_date", "2026-04-06", "to_date", "2026-04-13",
                        "standard_ids", List.of(fixture.standard().getId()),
                        "teacher_ids", List.of(teacher.getId())), headers), Map.class);
        assertThat(copied.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> result = (Map<String, Object>) copied.getBody().get("data");
        assertThat(result).containsEntry("source_count", 1);
        assertThat((List<Map<String, Object>>) result.get("created")).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("standard_id", fixture.standard().getId())
                        .containsEntry("specific_date", "2026-04-13").containsEntry("user_id", teacher.getId()));
        assertThat(timetables.findAllByOrganization_IdAndAcademicYear_IdAndSpecificDateBetween(
                organization.getId(), fixture.academicYear().getId(), LocalDate.of(2026, 4, 13), LocalDate.of(2026, 4, 13)))
                .hasSize(1);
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
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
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
