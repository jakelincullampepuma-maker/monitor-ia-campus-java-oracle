package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.zaxxer.hikari.HikariConfig;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.monitorcampus.application.*;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

/** Checks the actual default logging policy with synthetic sentinels. Never creates a pool. */
@SpringBootTest
@ActiveProfiles("preparation")
class BackendLoggingTest {
    @Test void rootDebugCannotDumpPoolSecretsOrResolvedRepositoryExceptions() throws Exception {
        String sentinel = "offline-log-sentinel-not-a-real-secret";
        var root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        var pool = (Logger) LoggerFactory.getLogger(HikariConfig.class);
        var originalLevel = root.getLevel();
        var capture = new ListAppender<ILoggingEvent>();
        capture.start(); root.addAppender(capture);
        try {
            root.setLevel(Level.DEBUG);
            assertFalse(pool.isDebugEnabled(), "Infrastructure loggers must not inherit verbose root logging");
            var config = new HikariConfig();
            config.setJdbcUrl("jdbc:offline:unused");
            config.setPassword(sentinel);
            config.addDataSourceProperty("javax.net.ssl.trustStorePassword", sentinel);
            config.validate(); // Configuration only; no HikariDataSource and no JDBC connection.

            PagedCourseQueries queries = new PagedCourseQueries() {
                public List<Course> visibleTo(long id) { throw new AssertionError("Unbounded query forbidden"); }
                public List<Course> visibleTo(long id, CoursePageRequest page) {
                    throw new QueryTimeoutException(sentinel, new java.sql.SQLTimeoutException(sentinel));
                }
            };
            var useCase = new MyCourses(() -> OptionalLong.of(71),
                id -> Optional.of(new CourseAccess.Actor(id, CampusRole.estudiante, true)), queries);
            var mvc = MockMvcBuilders.standaloneSetup(new MyCoursesController(new MyCoursesService(useCase)))
                .setControllerAdvice(new AcademicApiExceptionHandler()).build();
            var response = mvc.perform(get("/api/v1/me/cursos")).andReturn().getResponse();
            assertEquals(503, response.getStatus());
            assertFalse(response.getContentAsString().contains(sentinel));
            for (var event : capture.list) {
                String rendered = event.getFormattedMessage();
                if (event.getThrowableProxy() != null) rendered += ThrowableProxyUtil.asString(event.getThrowableProxy());
                assertFalse(rendered.contains(sentinel), "Synthetic secret appeared in a captured log");
            }
        } finally {
            root.setLevel(originalLevel); root.detachAppender(capture); capture.stop();
        }
    }
}
