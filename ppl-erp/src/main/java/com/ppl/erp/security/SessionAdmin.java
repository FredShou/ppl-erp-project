package com.ppl.erp.security;

import com.ppl.erp.common.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class SessionAdmin {

    private final JdbcClient jdbc;
    private final JdbcIndexedSessionRepository sessions;

    public SessionPage list(String currentSession, int page, int size) {
        long now = Instant.now().toEpochMilli();
        String active = """
                FROM SPRING_SESSION s JOIN erp_user u ON s.SESSION_ID = u.active_session_id
                WHERE u.locked = FALSE AND s.PRINCIPAL_NAME IS NOT NULL AND s.EXPIRY_TIME > :now
                    AND EXISTS (SELECT 1 FROM SPRING_SESSION_ATTRIBUTES a
                                WHERE a.SESSION_PRIMARY_ID = s.PRIMARY_ID AND a.ATTRIBUTE_NAME = 'deviceId')
                """;
        long total = jdbc.sql("SELECT COUNT(*) " + active)
                .param("now", now).query(Long.class).single();
        var rows = jdbc.sql("""
                        SELECT s.PRIMARY_ID, s.SESSION_ID, s.PRINCIPAL_NAME, s.CREATION_TIME, s.LAST_ACCESS_TIME,
                            u.administrator, u.super_administrator
                        """ + active + " ORDER BY s.LAST_ACCESS_TIME DESC, s.PRIMARY_ID LIMIT :size OFFSET :offset")
                .param("now", now).param("size", size).param("offset", (long) (page - 1) * size)
                .query(SessionRow.class).list();

        var records = new ArrayList<SessionView>();
        for (var row : rows) {
            Session session = sessions.findById(row.sessionId());
            if (session != null) {
                Instant loggedInAt = session.getAttribute("loggedInAt");
                records.add(new SessionView(row.primaryId(), row.principalName(),
                        session.getAttribute("clientIp"), session.getAttribute("clientAgent"),
                        Objects.requireNonNullElse(loggedInAt, Instant.ofEpochMilli(row.creationTime())),
                        Instant.ofEpochMilli(row.lastAccessTime()),
                        Objects.equals(currentSession, row.sessionId()), row.administrator(), row.superAdministrator()));
            }
        }
        return new SessionPage(records, total);
    }

    public void revoke(String id, String currentSession) {
        int affected = jdbc.sql("""
                        DELETE s FROM SPRING_SESSION s
                        JOIN erp_user target ON target.active_session_id = s.SESSION_ID
                        JOIN erp_user actor ON actor.active_session_id = :current
                        WHERE s.PRIMARY_ID = :id AND s.SESSION_ID <> :current
                            AND actor.administrator = TRUE AND actor.locked = FALSE
                            AND actor.password_change_required = FALSE AND target.super_administrator = FALSE
                            AND (actor.super_administrator = TRUE OR target.administrator = FALSE)
                        """).param("id", id).param("current", currentSession).update();
        if (affected == 0) {
            throw new BizException("无权结束该会话，或会话已失效");
        }
    }

    private record SessionRow(String primaryId, String sessionId, String principalName,
                              long creationTime, long lastAccessTime, boolean administrator, boolean superAdministrator) {
    }

    public record SessionView(String id, String username, String ip, String client,
                              Instant createdAt, Instant lastAccessAt, boolean current, boolean administrator,
                              boolean superAdministrator) {
    }

    public record SessionPage(List<SessionView> records, long total) {
    }
}
