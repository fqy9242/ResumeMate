package top.codeflux.resumeMate.persistence;

import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;

import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ResumeContactAccessRepository {

    private final MybatisPlusTemplate sql;

    public ResumeContactAccessRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    public Optional<PublicTarget> findPublicTarget(String resumeId) {
        return sql.query(
                """
                        SELECT id, user_id AS owner_id, name AS resume_name
                        FROM resume_document
                        WHERE id = ? AND public_visible = 1
                        """,
                (rs, rowNum) -> new PublicTarget(
                        rs.getString("owner_id"),
                        rs.getString("resume_name")
                ),
                resumeId
        ).stream().findFirst();
    }

    public AccessState findState(String resumeId, String viewerId, String ownerId) {
        if (ownerId.equals(viewerId)) {
            return new AccessState(true, false, true);
        }
        String status = sql.queryForObject(
                "SELECT status FROM resume_contact_access WHERE resume_id = ? AND viewer_user_id = ?",
                String.class,
                resumeId,
                viewerId
        );
        return new AccessState(
                status != null,
                "APPROVED".equalsIgnoreCase(status),
                false
        );
    }

    public RequestResult request(String resumeId, String ownerId, String viewerId) {
        String status = sql.queryForObject(
                "SELECT status FROM resume_contact_access WHERE resume_id = ? AND viewer_user_id = ?",
                String.class,
                resumeId,
                viewerId
        );
        if ("APPROVED".equalsIgnoreCase(status)) {
            return new RequestResult(false, status);
        }
        if ("PENDING".equalsIgnoreCase(status)) {
            return new RequestResult(false, status);
        }
        if (status == null) {
            sql.update(
                    """
                            INSERT INTO resume_contact_access
                                (id, resume_id, owner_user_id, viewer_user_id, status)
                            VALUES (?, ?, ?, ?, 'PENDING')
                            """,
                    "contact-access-" + java.util.UUID.randomUUID(),
                    resumeId,
                    ownerId,
                    viewerId
            );
        } else {
            sql.update(
                    """
                            UPDATE resume_contact_access
                            SET owner_user_id = ?, status = 'PENDING', approved_at = NULL,
                                requested_at = CURRENT_TIMESTAMP
                            WHERE resume_id = ? AND viewer_user_id = ?
                            """,
                    ownerId,
                    resumeId,
                    viewerId
            );
        }
        return new RequestResult(true, "PENDING");
    }

    public Optional<ContactRequest> findPendingRequest(String notificationId, String ownerId, String resumeId) {
        return sql.query(
                """
                        SELECT ca.resume_id, ca.viewer_user_id
                        FROM app_notification n
                        JOIN resume_contact_access ca
                          ON ca.resume_id = n.resume_id
                         AND ca.viewer_user_id = n.actor_user_id
                         AND ca.owner_user_id = n.user_id
                        WHERE n.id = ?
                          AND n.user_id = ?
                          AND n.resume_id = ?
                          AND n.notification_type = 'CONTACT_REQUEST'
                          AND ca.status = 'PENDING'
                        """,
                (rs, rowNum) -> new ContactRequest(
                        rs.getString("resume_id"),
                        rs.getString("viewer_user_id")
                ),
                notificationId,
                ownerId,
                resumeId
        ).stream().findFirst();
    }

    public void approve(ContactRequest request) {
        sql.update(
                """
                        UPDATE resume_contact_access
                        SET status = 'APPROVED', approved_at = CURRENT_TIMESTAMP
                        WHERE resume_id = ? AND viewer_user_id = ? AND status = 'PENDING'
                        """,
                request.resumeId(),
                request.viewerId()
        );
    }

    public void deleteForResume(String resumeId) {
        sql.update("DELETE FROM resume_contact_access WHERE resume_id = ?", resumeId);
    }

    public record PublicTarget(String ownerId, String resumeName) {
    }

    public record AccessState(boolean requested, boolean granted, boolean owner) {
    }

    public record RequestResult(boolean shouldNotify, String status) {
    }

    public record ContactRequest(String resumeId, String viewerId) {
    }
}
