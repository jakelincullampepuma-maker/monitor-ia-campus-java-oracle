package pe.monitorcampus.oracleadapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.auth.AcademicCredentials;
import pe.monitorcampus.application.auth.CredentialStateQueries;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

/** Proposed CAMPUS_AUTH projections only. Construction does not connect; never a credential writer. */
public final class JdbcAcademicAuthQueries {
    static final String LOGIN = """
        SELECT c.USUARIO_ID, c.PASSWORD_BCRYPT, c.HABILITADA,
               c.VERSION_CREDENCIAL, c.BLOQUEADA_HASTA
        FROM MONITOR_AUTH_OWNER.V_CREDENCIALES_LOGIN c
        JOIN MONITOR_IA_V2.V_USUARIOS_AUTH u ON u.ID = c.USUARIO_ID
        WHERE NLSSORT(u.USERNAME, 'NLS_SORT=BINARY') = NLSSORT(:identificador, 'NLS_SORT=BINARY')
        FETCH FIRST 2 ROWS ONLY
        """;
    static final String STATE = """
        SELECT c.USUARIO_ID, c.HABILITADA, c.VERSION_CREDENCIAL, c.BLOQUEADA_HASTA
        FROM MONITOR_AUTH_OWNER.V_CREDENCIALES_ESTADO c
        JOIN MONITOR_IA_V2.V_USUARIOS_AUTH u ON u.ID = c.USUARIO_ID
        WHERE c.USUARIO_ID = :verifiedUserId
        FETCH FIRST 2 ROWS ONLY
        """;
    static final String ACTOR = """
        SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.V_USUARIOS_AUTH
        WHERE ID = :verifiedUserId FETCH FIRST 2 ROWS ONLY
        """;
    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAcademicAuthQueries(DataSource campusAuthDataSource) {
        jdbc = new NamedParameterJdbcTemplate(Objects.requireNonNull(campusAuthDataSource));
        jdbc.getJdbcTemplate().setQueryTimeout(10);
    }

    // Separate views of this adapter avoid incompatible findByUserId return types on the existing ports.
    public AcademicCredentials credentials() { return this::credentialsByIdentifier; }
    public CredentialStateQueries states() { return this::stateByUserId; }
    public AcademicActorQueries actors() { return this::actorByUserId; }

    private Optional<AcademicCredentials.Credential> credentialsByIdentifier(String identifier) {
        if (identifier == null || identifier.codePointCount(0,identifier.length()) < 3
            || identifier.codePointCount(0,identifier.length()) > 50
            || identifier.codePoints().anyMatch(c -> Character.isISOControl(c) || (c >= 0xD800 && c <= 0xDFFF)))
            throw new IllegalArgumentException("Invalid academic identifier");
        try {
            return unique(jdbc.query(LOGIN,Map.of("identificador",identifier),(rs,index) -> {
                String hash = rs.getString("PASSWORD_BCRYPT");
                if (hash == null || !hash.matches("\\$2b\\$(12|13|14)\\$[./A-Za-z0-9]{53}")) throw unavailable();
                return new AcademicCredentials.Credential(state(rs),hash);
            }));
        } catch (RuntimeException failure) { throw unavailable(); }
    }

    private Optional<CredentialStateQueries.State> stateByUserId(long userId) {
        requireUserId(userId);
        try { return unique(jdbc.query(STATE,Map.of("verifiedUserId",userId),(rs,index) -> state(rs))); }
        catch (RuntimeException failure) { throw unavailable(); }
    }

    private Optional<CourseAccess.Actor> actorByUserId(long userId) {
        requireUserId(userId);
        try {
            return unique(jdbc.query(ACTOR,Map.of("verifiedUserId",userId),(rs,index) -> {
                CampusRole role;
                try { role = CampusRole.valueOf(rs.getString("ROL")); }
                catch (IllegalArgumentException | NullPointerException unknown) { role = null; }
                return new CourseAccess.Actor(positiveInt(rs,"ID"),role,"activo".equals(rs.getString("ESTADO")));
            }));
        } catch (RuntimeException failure) { throw unavailable(); }
    }

    private static CredentialStateQueries.State state(ResultSet row) throws SQLException {
        var enabled = row.getBigDecimal("HABILITADA");
        if (enabled == null) throw unavailable();
        int flag = enabled.intValueExact();
        if (flag != 0 && flag != 1) throw unavailable();
        var blocked = row.getObject("BLOQUEADA_HASTA",OffsetDateTime.class);
        return new CredentialStateQueries.State(positiveInt(row,"USUARIO_ID"),positiveInt(row,"VERSION_CREDENCIAL"),
            flag == 1,blocked == null ? null : blocked.toInstant());
    }

    private static long positiveInt(ResultSet row, String column) throws SQLException {
        var value = row.getBigDecimal(column);
        if (value == null) throw unavailable();
        int result = value.intValueExact();
        if (result <= 0) throw unavailable();
        return result;
    }
    private static void requireUserId(long id) {
        if (id <= 0 || id > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid academic user ID");
    }
    private static <T> Optional<T> unique(List<T> rows) {
        if (rows.size() > 1) throw unavailable();
        return rows.stream().findFirst();
    }
    private static AcademicIdentityUnavailable unavailable() { return new AcademicIdentityUnavailable(); }
    @Override public String toString() { return "AcademicAuthQueries[redacted,review-required]"; }
}
