package com.ellifo.backend;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.entity.RefreshToken;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Timetable;
import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.constants.TimetableDay;
import com.ellifo.backend.constants.TimetablePeriodType;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.RefreshTokenRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.TimetableRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApplicationIntegrationTest {
    @Autowired TestRestTemplate http;
    @Autowired UserRepository users;
    @Autowired OrganizationRepository organizations;
    @Autowired OrganizationConfigurationRepository configurations;
    @Autowired AcademicYearRepository academicYears;
    @Autowired StandardRepository standards;
    @Autowired TimetableRepository timetables;
    @Autowired TeacherStandardSubjectRepository teacherAssignments;
    @Autowired StudentRepository students;
    @Autowired StudentStandardRepository studentStandards;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired EmailComponent emailComponent;
    @Autowired PdfComponent pdfComponent;
    @MockitoBean JavaMailSender mailSender;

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
