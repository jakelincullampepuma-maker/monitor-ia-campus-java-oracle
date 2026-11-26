package pe.monitorcampus.web.preview;

import com.vaadin.flow.spring.annotation.UIScope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Component
@UIScope
public class PreviewState {

    public record Task(String id, String title, String courseId, String deadline) {}

    public record DemoUser(
            int id,
            String name,
            String email,
            String role,
            String courseId,
            boolean active
    ) {}

    public record DemoCourse(
            String id,
            String code,
            String name,
            String teacher,
            String photo,
            int progress,
            int students,
            String schedule,
            String description,
            boolean active
    ) {}

    public record DemoEnrollment(
            int id,
            String studentName,
            String studentEmail,
            String courseId,
            String period,
            boolean active
    ) {}

    public record ScheduledSession(
            int id,
            String courseId,
            String topic,
            LocalDate date,
            LocalTime startTime,
            int durationMinutes,
            String room,
            boolean closed
    ) {}

    public record AttendanceCheckIn(
            int sessionId,
            String studentName,
            LocalTime registeredAt,
            String status
    ) {}

    public record DemoGradeEntry(
            int id,
            String courseId,
            String studentName,
            String evaluation,
            BigDecimal score,
            boolean published
    ) {}

    public record DemoActivity(
            int id,
            String courseId,
            String title,
            String description,
            String deadline,
            boolean published
    ) {}

    public record DemoSubmission(
            String taskId,
            String simulatedFileName,
            String comment,
            String submittedAt
    ) {}

    public record DemoResourceItem(
            int id,
            String courseId,
            boolean announcement,
            String title,
            String body,
            String dateLabel,
            boolean published
    ) {}

    public record ChatMessage(
            boolean fromUser,
            String content,
            String courseContext,
            List<String> sources,
            String timestamp
    ) {}

    public record DemoProfilePrefs(
            String displayAlias,
            String academicBio,
            String language,
            boolean emailAlerts,
            boolean weeklyDigest,
            boolean consentPersonalization,
            boolean consentEmoScan,
            boolean consentFacial
    ) {}

    public static final List<String> PERSONAL_STATES =
            List.of("Por hacer", "En progreso", "En revisión", "Completado");

    public static final List<String> USER_ROLES =
            List.of("Estudiante", "Docente", "Administrador");

    public static final List<String> COURSE_IDS =
            List.of("java", "oracle", "web", "ia");

    private final Map<String, String> personal = new HashMap<>();
    private final Set<Integer> readNotifications = new HashSet<>();

    private final Map<Integer, DemoUser> demoUsers = new LinkedHashMap<>();
    private int nextUserId = 7;

    private final Map<String, DemoCourse> demoCourses = new LinkedHashMap<>();
    private final Map<Integer, DemoEnrollment> demoEnrollments = new LinkedHashMap<>();
    private int nextEnrollmentId = 5;

    private final Map<Integer, ScheduledSession> sessions = new LinkedHashMap<>();
    private int nextSessionId = 4;
    private final Map<Integer, AttendanceCheckIn> studentCheckIns = new LinkedHashMap<>();

    private final Map<Integer, DemoGradeEntry> demoGrades = new LinkedHashMap<>();
    private final Map<Integer, DemoActivity> teacherActivities = new LinkedHashMap<>();
    private int nextActivityId = 5;
    private final Map<String, DemoSubmission> studentSubmissions = new LinkedHashMap<>();

    private final Map<Integer, DemoResourceItem> demoResources = new LinkedHashMap<>();
    private int nextResourceId = 5;

    private final List<ChatMessage> chatMessages = new ArrayList<>();
    private DemoProfilePrefs profilePrefs = new DemoProfilePrefs(
            "Perfil DEMO", "Interés en Java, Oracle y analítica académica.",
            "es-PE", true, true, false, false, false);

    public PreviewState() {
        demoUsers.put(1, new DemoUser(1, "Estudiante demo 1",
                "estudiante1@demo.invalid", "Estudiante", "java", true));
        demoUsers.put(2, new DemoUser(2, "Estudiante demo 2",
                "estudiante2@demo.invalid", "Estudiante", "java", true));
        demoUsers.put(3, new DemoUser(3, "Estudiante demo 3",
                "estudiante3@demo.invalid", "Estudiante", "java", true));
        demoUsers.put(4, new DemoUser(4, "Estudiante demo 4",
                "estudiante4@demo.invalid", "Estudiante", "java", false));
        demoUsers.put(5, new DemoUser(5, "Docente demo",
                "docente@demo.invalid", "Docente", "java", true));
        demoUsers.put(6, new DemoUser(6, "Administrador demo",
                "admin@demo.invalid", "Administrador", "java", true));

        for (var c : DemoCatalog.courses(PreviewRole.ADMIN)) {
            demoCourses.put(c.id(), new DemoCourse(
                    c.id(), c.code(), c.name(), c.teacher(), c.photo(),
                    c.progress(), c.students(), c.schedule(), c.description(), true));
        }

        demoEnrollments.put(1, new DemoEnrollment(1, "Estudiante demo 1", "estudiante1@demo.invalid", "java", "2026-II", true));
        demoEnrollments.put(2, new DemoEnrollment(2, "Estudiante demo 2", "estudiante2@demo.invalid", "oracle", "2026-II", true));
        demoEnrollments.put(3, new DemoEnrollment(3, "Estudiante demo 3", "estudiante3@demo.invalid", "web", "2026-II", true));
        demoEnrollments.put(4, new DemoEnrollment(4, "Estudiante demo 4", "estudiante4@demo.invalid", "ia", "2026-II", false));

        sessions.put(1, new ScheduledSession(
                1, "java", "Desarrollo de Software · Patrones y Arquitectura",
                LocalDate.of(2026, 11, 25), LocalTime.of(7, 0), 90, "LAB-04", false));
        sessions.put(2, new ScheduledSession(
                2, "oracle", "Consultas SQL y optimización relacional",
                LocalDate.of(2026, 11, 26), LocalTime.of(18, 0), 90, "LAB-02", false));
        sessions.put(3, new ScheduledSession(
                3, "java", "Fundamentos de POO y pruebas",
                LocalDate.of(2026, 11, 20), LocalTime.of(7, 0), 90, "LAB-04", true));
        studentCheckIns.put(3, new AttendanceCheckIn(3, "Alex · ejemplo", LocalTime.of(7, 8), "PRESENTE"));

        demoGrades.put(1, new DemoGradeEntry(1, "java", "Estudiante demo 1", "Proyecto de unidad", new BigDecimal("17.4"), true));
        demoGrades.put(2, new DemoGradeEntry(2, "java", "Estudiante demo 2", "Proyecto de unidad", new BigDecimal("15.0"), true));
        demoGrades.put(3, new DemoGradeEntry(3, "java", "Estudiante demo 3", "Proyecto de unidad", null, false));
        demoGrades.put(4, new DemoGradeEntry(4, "java", "Estudiante demo 4", "Práctica calificada", BigDecimal.ZERO, true));

        teacherActivities.put(1, new DemoActivity(1, "java", "Proyecto de patrones de diseño", "Implementa los patrones Factory y Strategy en Java 21.", "18 jun · 23:59", true));
        teacherActivities.put(2, new DemoActivity(2, "java", "Sistema de biblioteca", "Modela clases y pruebas unitarias básicas.", "20 jun · 18:00", true));
        teacherActivities.put(3, new DemoActivity(3, "java", "Guía de refactorización (Borrador)", "Borrador docente DEMO aún no visible como definitivo.", "25 jun · 20:00", false));

        demoResources.put(1, new DemoResourceItem(1, "java", false, "Proyecto de unidad", "Evaluación práctica de orientación a objetos. Peso DEMO: 30%.", "18/06/2025", true));
        demoResources.put(2, new DemoResourceItem(2, "java", false, "Práctica de POO", "Cuestionario y ejercicios de diseño de clases.", "22/06/2025", false));
        demoResources.put(3, new DemoResourceItem(3, "java", true, "Bienvenidos a la unidad de patrones", "Revisa la guía antes de la sesión de laboratorio.", "16/06/2025", true));
        demoResources.put(4, new DemoResourceItem(4, "java", true, "Recordatorio de entrega del proyecto", "No olvides adjuntar tus evidencias DEMO antes del cierre.", "17/06/2025", true));
    }

    public List<DemoUser> people(PreviewRole role) {
        if (role == PreviewRole.ADMIN) {
            return List.copyOf(demoUsers.values());
        }

        if (role == PreviewRole.TEACHER) {
            return demoUsers.values().stream()
                    .filter(user -> user.role().equals("Estudiante"))
                    .filter(user -> user.courseId().equals("java"))
                    .toList();
        }

        return List.of();
    }

    public DemoUser createDemoUser(
            PreviewRole actor,
            String name,
            String email,
            String role,
            String courseId
    ) {
        requireAdmin(actor);
        validateUser(name, email, role, courseId);

        boolean duplicate = demoUsers.values().stream()
                .anyMatch(user -> user.email().equalsIgnoreCase(email.strip()));

        if (duplicate) {
            throw new IllegalArgumentException("Ese correo DEMO ya está registrado.");
        }

        int id = nextUserId++;
        DemoUser user = new DemoUser(
                id, name.strip(), email.strip(), role, courseId, true
        );
        demoUsers.put(id, user);
        return user;
    }

    public DemoUser updateDemoUser(
            PreviewRole actor,
            int id,
            String name,
            String email,
            String role,
            String courseId
    ) {
        requireAdmin(actor);
        validateUser(name, email, role, courseId);

        DemoUser current = demoUsers.get(id);
        if (current == null) {
            throw new IllegalArgumentException("El usuario DEMO no existe.");
        }

        boolean duplicate = demoUsers.values().stream()
                .anyMatch(user -> user.id() != id
                        && user.email().equalsIgnoreCase(email.strip()));

        if (duplicate) {
            throw new IllegalArgumentException("Ese correo DEMO ya está registrado.");
        }

        DemoUser updated = new DemoUser(
                id, name.strip(), email.strip(), role, courseId, current.active()
        );
        demoUsers.put(id, updated);
        return updated;
    }

    public void setDemoUserActive(
            PreviewRole actor,
            int id,
            boolean active
    ) {
        requireAdmin(actor);

        DemoUser current = demoUsers.get(id);
        if (current == null) {
            throw new IllegalArgumentException("El usuario DEMO no existe.");
        }

        demoUsers.put(id, new DemoUser(
                current.id(),
                current.name(),
                current.email(),
                current.role(),
                current.courseId(),
                active
        ));
    }

    private void requireAdmin(PreviewRole actor) {
        if (actor != PreviewRole.ADMIN) {
            throw new IllegalArgumentException(
                    "La gestión de usuarios DEMO requiere el rol visual administrador."
            );
        }
    }

    private void validateUser(
            String name,
            String email,
            String role,
            String courseId
    ) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Ingresa el nombre.");
        }

        if (name.strip().length() > 80) {
            throw new IllegalArgumentException("El nombre admite máximo 80 caracteres.");
        }

        if (email == null || !email.strip().matches(
                "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("Ingresa un correo válido.");
        }

        if (!USER_ROLES.contains(role)) {
            throw new IllegalArgumentException("Selecciona un rol válido.");
        }

        if (!COURSE_IDS.contains(courseId)) {
            throw new IllegalArgumentException("Selecciona un curso válido.");
        }
    }

    public List<Task> tasks(PreviewRole role) {
        var courses = DemoCatalog.courses(role).stream()
                .map(DemoCatalog.Course::id).toList();

        return List.of(
                new Task("a1", "Proyecto de patrones de diseño", "java", "18 jun · 23:59"),
                new Task("a2", "Sistema de biblioteca", "java", "20 jun · 18:00"),
                new Task("a3", "Laboratorio de consultas SQL", "oracle", "18 jun · 18:00"),
                new Task("a4", "Diseño responsive", "web", "20 jun · 15:00")
        ).stream().filter(task -> courses.contains(task.courseId())).toList();
    }

    public String personalState(Task task) {
        return personal.getOrDefault(task.id(), PERSONAL_STATES.getFirst());
    }

    public void movePersonal(PreviewRole role, String taskId, String state) {
        if (role != PreviewRole.STUDENT
                || !PERSONAL_STATES.contains(state)
                || tasks(role).stream().noneMatch(task -> task.id().equals(taskId))) {
            throw new IllegalArgumentException("Acción demo no permitida");
        }
        personal.put(taskId, state);
    }

    public boolean isRead(int id) {
        return readNotifications.contains(id);
    }

    public void markRead(int id) {
        if (id >= 0 && id < 3) {
            readNotifications.add(id);
        }
    }

    // --- Flujo DEMO de sesiones y asistencia (regla 15 minutos) ---

    public static String computeAttendanceStatus(
            LocalTime startTime,
            LocalTime registeredAt,
            boolean sessionClosed
    ) {
        if (registeredAt != null) {
            long minutes = Duration.between(startTime, registeredAt).toMinutes();
            return minutes <= 15 ? "PRESENTE" : "TARDANZA";
        }
        return sessionClosed ? "AUSENTE" : "Sesión abierta";
    }

    public List<ScheduledSession> sessions(PreviewRole role, String courseScope) {
        var allowed = DemoCatalog.courses(role).stream().map(DemoCatalog.Course::id).toList();
        return sessions.values().stream()
                .filter(s -> allowed.contains(s.courseId()))
                .filter(s -> courseScope == null || s.courseId().equals(courseScope))
                .sorted(Comparator.comparing(ScheduledSession::date).thenComparing(ScheduledSession::startTime))
                .toList();
    }

    public ScheduledSession saveSession(
            PreviewRole actor,
            Integer existingId,
            String courseId,
            String topic,
            LocalDate date,
            LocalTime startTime,
            int durationMinutes,
            String room
    ) {
        if (actor != PreviewRole.TEACHER) {
            throw new IllegalArgumentException("Solo el rol visual docente puede programar sesiones DEMO.");
        }
        if (DemoCatalog.course(actor, courseId).isEmpty()) {
            throw new IllegalArgumentException("El curso no pertenece al ámbito visual del docente.");
        }
        if (topic == null || topic.isBlank() || date == null || startTime == null
                || room == null || room.isBlank() || durationMinutes < 15 || durationMinutes > 240) {
            throw new IllegalArgumentException("Completa tema, fecha, hora, aula y duración válida (15–240 min).");
        }
        int id = existingId == null ? nextSessionId++ : existingId;
        boolean closed = existingId != null && sessions.containsKey(existingId) && sessions.get(existingId).closed();
        ScheduledSession saved = new ScheduledSession(
                id, courseId, topic.strip(), date, startTime, durationMinutes, room.strip(), closed);
        sessions.put(id, saved);
        return saved;
    }

    public void closeSession(PreviewRole actor, int sessionId) {
        if (actor != PreviewRole.TEACHER) {
            throw new IllegalArgumentException("Solo el docente puede cerrar una sesión DEMO.");
        }
        ScheduledSession current = sessions.get(sessionId);
        if (current == null || DemoCatalog.course(actor, current.courseId()).isEmpty()) {
            throw new IllegalArgumentException("Sesión DEMO no disponible.");
        }
        sessions.put(sessionId, new ScheduledSession(
                current.id(), current.courseId(), current.topic(), current.date(),
                current.startTime(), current.durationMinutes(), current.room(), true));
    }

    public AttendanceCheckIn registerStudentAttendance(
            PreviewRole actor,
            int sessionId,
            LocalTime simulatedTime
    ) {
        if (actor != PreviewRole.STUDENT) {
            throw new IllegalArgumentException("Solo el estudiante puede registrar su propia asistencia DEMO.");
        }
        ScheduledSession session = sessions.get(sessionId);
        if (session == null || DemoCatalog.course(actor, session.courseId()).isEmpty()) {
            throw new IllegalArgumentException("La sesión seleccionada no pertenece a tus cursos DEMO.");
        }
        if (session.closed()) {
            throw new IllegalArgumentException("La sesión ya cerró; no se pueden registrar nuevas asistencias.");
        }
        if (simulatedTime == null || simulatedTime.isBefore(session.startTime())) {
            throw new IllegalArgumentException("La hora de registro no puede ser anterior al inicio de la clase.");
        }
        String status = computeAttendanceStatus(session.startTime(), simulatedTime, false);
        AttendanceCheckIn record = new AttendanceCheckIn(sessionId, actor.displayName(), simulatedTime, status);
        studentCheckIns.put(sessionId, record);
        return record;
    }

    public Optional<AttendanceCheckIn> studentCheckIn(int sessionId) {
        return Optional.ofNullable(studentCheckIns.get(sessionId));
    }

    public String studentSessionStatus(ScheduledSession session) {
        AttendanceCheckIn checkIn = studentCheckIns.get(session.id());
        return computeAttendanceStatus(
                session.startTime(),
                checkIn == null ? null : checkIn.registeredAt(),
                session.closed());
    }

    // --- Libro de calificaciones docente DEMO ---

    public List<DemoGradeEntry> grades(PreviewRole role, String courseScope) {
        var allowed = DemoCatalog.courses(role).stream().map(DemoCatalog.Course::id).toList();
        return demoGrades.values().stream()
                .filter(g -> allowed.contains(g.courseId()))
                .filter(g -> courseScope == null || g.courseId().equals(courseScope))
                .toList();
    }

    public DemoGradeEntry updateDemoGrade(
            PreviewRole actor,
            int gradeId,
            BigDecimal score,
            boolean published
    ) {
        if (actor != PreviewRole.TEACHER) {
            throw new IllegalArgumentException("Solo el docente puede editar el libro de calificaciones DEMO.");
        }
        DemoGradeEntry current = demoGrades.get(gradeId);
        if (current == null || DemoCatalog.course(actor, current.courseId()).isEmpty()) {
            throw new IllegalArgumentException("Registro de nota DEMO no encontrado.");
        }
        if (score != null && (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.valueOf(20)) > 0)) {
            throw new IllegalArgumentException("La nota debe estar entre 0 y 20, o dejarse vacía como pendiente.");
        }
        DemoGradeEntry updated = new DemoGradeEntry(
                current.id(), current.courseId(), current.studentName(),
                current.evaluation(), score, published);
        demoGrades.put(gradeId, updated);
        return updated;
    }

    // --- Catálogo de cursos y matrículas DEMO (Admin) ---

    public List<DemoCourse> adminCourses() {
        return List.copyOf(demoCourses.values());
    }

    public DemoCourse saveAdminCourse(
            PreviewRole actor,
            String existingId,
            String code,
            String name,
            String teacher,
            String schedule,
            String description
    ) {
        requireAdmin(actor);
        if (code == null || code.isBlank() || name == null || name.isBlank()
                || teacher == null || teacher.isBlank()) {
            throw new IllegalArgumentException("Completa código, nombre y docente DEMO.");
        }
        String id = existingId != null && demoCourses.containsKey(existingId)
                ? existingId
                : code.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        DemoCourse prev = demoCourses.get(id);
        DemoCourse saved = new DemoCourse(
                id,
                code.strip().toUpperCase(Locale.ROOT),
                name.strip(),
                teacher.strip(),
                prev != null ? prev.photo() : "java",
                prev != null ? prev.progress() : 0,
                prev != null ? prev.students() : 0,
                schedule == null || schedule.isBlank() ? "Por definir · DEMO" : schedule.strip(),
                description == null || description.isBlank() ? "Curso agregado en modo DEMO temporal." : description.strip(),
                prev == null || prev.active());
        demoCourses.put(id, saved);
        return saved;
    }

    public void setAdminCourseActive(PreviewRole actor, String courseId, boolean active) {
        requireAdmin(actor);
        DemoCourse c = demoCourses.get(courseId);
        if (c == null) throw new IllegalArgumentException("Curso DEMO no encontrado.");
        demoCourses.put(courseId, new DemoCourse(
                c.id(), c.code(), c.name(), c.teacher(), c.photo(),
                c.progress(), c.students(), c.schedule(), c.description(), active));
    }

    public List<DemoEnrollment> enrollments(PreviewRole actor) {
        if (actor != PreviewRole.ADMIN) return List.of();
        return List.copyOf(demoEnrollments.values());
    }

    public DemoEnrollment createEnrollment(
            PreviewRole actor,
            String studentName,
            String studentEmail,
            String courseId,
            String period
    ) {
        requireAdmin(actor);
        if (studentName == null || studentName.isBlank() || studentEmail == null || !studentEmail.contains("@")
                || !demoCourses.containsKey(courseId) || period == null || period.isBlank()) {
            throw new IllegalArgumentException("Completa estudiante, correo válido, curso y periodo DEMO.");
        }
        int id = nextEnrollmentId++;
        DemoEnrollment saved = new DemoEnrollment(
                id, studentName.strip(), studentEmail.strip(), courseId, period.strip(), true);
        demoEnrollments.put(id, saved);
        return saved;
    }

    public void setEnrollmentActive(PreviewRole actor, int enrollmentId, boolean active) {
        requireAdmin(actor);
        DemoEnrollment e = demoEnrollments.get(enrollmentId);
        if (e == null) throw new IllegalArgumentException("Matrícula DEMO no encontrada.");
        demoEnrollments.put(enrollmentId, new DemoEnrollment(
                e.id(), e.studentName(), e.studentEmail(), e.courseId(), e.period(), active));
    }

    // --- Actividades docentes y entregas estudiante DEMO ---

    public List<DemoActivity> teacherActivities(PreviewRole role, String courseScope) {
        var allowed = DemoCatalog.courses(role).stream().map(DemoCatalog.Course::id).toList();
        return teacherActivities.values().stream()
                .filter(a -> allowed.contains(a.courseId()))
                .filter(a -> courseScope == null || a.courseId().equals(courseScope))
                .toList();
    }

    public DemoActivity saveTeacherActivity(
            PreviewRole actor,
            Integer existingId,
            String courseId,
            String title,
            String description,
            String deadline,
            boolean published
    ) {
        if (actor != PreviewRole.TEACHER) {
            throw new IllegalArgumentException("Solo el docente puede crear o editar actividades DEMO.");
        }
        if (DemoCatalog.course(actor, courseId).isEmpty()) {
            throw new IllegalArgumentException("Curso fuera del ámbito visual docente.");
        }
        if (title == null || title.isBlank() || deadline == null || deadline.isBlank()) {
            throw new IllegalArgumentException("Completa título y fecha límite DEMO.");
        }
        int id = existingId == null ? nextActivityId++ : existingId;
        DemoActivity saved = new DemoActivity(
                id, courseId, title.strip(),
                description == null ? "" : description.strip(),
                deadline.strip(), published);
        teacherActivities.put(id, saved);
        return saved;
    }

    public Optional<DemoSubmission> submission(String taskId) {
        return Optional.ofNullable(studentSubmissions.get(taskId));
    }

    public DemoSubmission saveStudentSubmission(
            PreviewRole actor,
            String taskId,
            String simulatedFileName,
            String comment
    ) {
        if (actor != PreviewRole.STUDENT) {
            throw new IllegalArgumentException("Solo el estudiante puede registrar entregas DEMO.");
        }
        if (simulatedFileName == null || simulatedFileName.isBlank()) {
            throw new IllegalArgumentException("Indica un nombre de archivo simulado (no se sube archivo real).");
        }
        DemoSubmission saved = new DemoSubmission(
                taskId, simulatedFileName.strip(),
                comment == null ? "" : comment.strip(),
                "Registrado en DEMO · sin subida real");
        studentSubmissions.put(taskId, saved);
        return saved;
    }

    // --- Evaluaciones y anuncios docente DEMO ---

    public List<DemoResourceItem> resources(PreviewRole role, boolean announcement, String courseScope) {
        var allowed = DemoCatalog.courses(role).stream().map(DemoCatalog.Course::id).toList();
        return demoResources.values().stream()
                .filter(r -> r.announcement() == announcement)
                .filter(r -> allowed.contains(r.courseId()))
                .filter(r -> courseScope == null || r.courseId().equals(courseScope))
                .toList();
    }

    public DemoResourceItem saveResource(
            PreviewRole actor,
            Integer existingId,
            String courseId,
            boolean announcement,
            String title,
            String body,
            String dateLabel,
            boolean published
    ) {
        if (actor != PreviewRole.TEACHER) {
            throw new IllegalArgumentException("Solo el docente puede crear o publicar en modo DEMO.");
        }
        if (DemoCatalog.course(actor, courseId).isEmpty()) {
            throw new IllegalArgumentException("Curso fuera del ámbito docente.");
        }
        if (title == null || title.isBlank() || body == null || body.isBlank()) {
            throw new IllegalArgumentException("Completa título y descripción DEMO.");
        }
        int id = existingId == null ? nextResourceId++ : existingId;
        DemoResourceItem saved = new DemoResourceItem(
                id, courseId, announcement, title.strip(), body.strip(),
                dateLabel == null || dateLabel.isBlank() ? "25/11/2026" : dateLabel.strip(),
                published);
        demoResources.put(id, saved);
        return saved;
    }

    // --- Chatbot DEMO ---

    public List<ChatMessage> chatMessages() {
        return List.copyOf(chatMessages);
    }

    public void sendDemoChat(String courseContext, String prompt) {
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("Escribe una consulta antes de enviar.");
        }
        String clean = prompt.strip();
        String ctx = courseContext == null || courseContext.isBlank() ? "General del campus" : courseContext;
        chatMessages.add(new ChatMessage(true, clean, ctx, List.of(), "Ahora · Tú"));
        String reply = "[RESPUESTA DEMO · sin LLM conectado] Recibí tu consulta sobre \"" + ctx
                + "\". Cuando I1 integre POST /api/chatbot/message con recuperación autorizada, "
                + "aquí verás una respuesta generada con tus materiales del curso.";
        List<String> sources = List.of(
                ctx + " · Guía de unidad (fuente DEMO)",
                "Sílabo referencial 2026-II (fuente DEMO)");
        chatMessages.add(new ChatMessage(false, reply, ctx, sources, "Ahora · Asistente DEMO"));
    }

    public void clearChat() {
        chatMessages.clear();
    }

    // --- Perfil, preferencias y consentimientos IA DEMO ---

    public DemoProfilePrefs profilePrefs() {
        return profilePrefs;
    }

    public void saveProfilePrefs(DemoProfilePrefs updated) {
        if (updated == null || updated.displayAlias() == null || updated.displayAlias().isBlank()) {
            throw new IllegalArgumentException("El nombre visible DEMO no puede quedar vacío.");
        }
        this.profilePrefs = updated;
    }

    public void setEmoScanConsent(PreviewRole actor, boolean granted) {
        if (actor != PreviewRole.STUDENT) {
            throw new IllegalArgumentException("El consentimiento de EmoScan es personal y privado del estudiante.");
        }
        this.profilePrefs = new DemoProfilePrefs(
                profilePrefs.displayAlias(),
                profilePrefs.academicBio(),
                profilePrefs.language(),
                profilePrefs.emailAlerts(),
                profilePrefs.weeklyDigest(),
                profilePrefs.consentPersonalization(),
                granted,
                profilePrefs.consentFacial());
    }
}