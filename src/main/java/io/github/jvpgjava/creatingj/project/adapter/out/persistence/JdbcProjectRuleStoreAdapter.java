package io.github.jvpgjava.creatingj.project.adapter.out.persistence;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.application.port.out.ProjectRuleStorePort;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import io.github.jvpgjava.creatingj.project.domain.ProjectRule;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleCategory;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@ConditionalOnProperty(name = "creatingj.persistence.jdbc.enabled", havingValue = "true", matchIfMissing = true)
public class JdbcProjectRuleStoreAdapter implements ProjectRuleStorePort {

    private final JdbcClient jdbcClient;

    public JdbcProjectRuleStoreAdapter(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public ProjectRule save(ProjectRule rule) {
        jdbcClient.sql("""
                INSERT INTO project_rules (
                    id, project_id, owner_user_id, category, title, content,
                    priority, enabled, content_hash, created_at, updated_at
                )
                VALUES (
                    :id, :projectId, :ownerUserId, :category, :title, :content,
                    :priority, :enabled, :contentHash, :createdAt, :updatedAt
                )
                ON CONFLICT (id) DO UPDATE SET
                    category = EXCLUDED.category,
                    title = EXCLUDED.title,
                    content = EXCLUDED.content,
                    priority = EXCLUDED.priority,
                    enabled = EXCLUDED.enabled,
                    content_hash = EXCLUDED.content_hash,
                    updated_at = EXCLUDED.updated_at
                """)
                .param("id", rule.id().value())
                .param("projectId", rule.projectId().value())
                .param("ownerUserId", rule.ownerUserId().value())
                .param("category", rule.category().name())
                .param("title", rule.title())
                .param("content", rule.content())
                .param("priority", rule.priority())
                .param("enabled", rule.enabled())
                .param("contentHash", rule.contentHash())
                .param("createdAt", OffsetDateTime.ofInstant(rule.createdAt(), ZoneOffset.UTC))
                .param("updatedAt", OffsetDateTime.ofInstant(rule.updatedAt(), ZoneOffset.UTC))
                .update();
        return rule;
    }

    @Override
    public Optional<ProjectRule> findByIdAndProject(
            ProjectRuleId ruleId,
            ProjectId projectId,
            UserId ownerUserId
    ) {
        return jdbcClient.sql("""
                SELECT id, project_id, owner_user_id, category, title, content,
                       priority, enabled, content_hash, created_at, updated_at
                FROM project_rules
                WHERE id = :id AND project_id = :projectId AND owner_user_id = :ownerUserId
                """)
                .param("id", ruleId.value())
                .param("projectId", projectId.value())
                .param("ownerUserId", ownerUserId.value())
                .query(this::mapRow)
                .optional();
    }

    @Override
    public Optional<ProjectRule> findByProjectAndContentHash(ProjectId projectId, String contentHash) {
        return jdbcClient.sql("""
                SELECT id, project_id, owner_user_id, category, title, content,
                       priority, enabled, content_hash, created_at, updated_at
                FROM project_rules
                WHERE project_id = :projectId AND content_hash = :contentHash
                """)
                .param("projectId", projectId.value())
                .param("contentHash", contentHash)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public List<ProjectRule> findByProjectOrderByPriority(ProjectId projectId, UserId ownerUserId) {
        return jdbcClient.sql("""
                SELECT id, project_id, owner_user_id, category, title, content,
                       priority, enabled, content_hash, created_at, updated_at
                FROM project_rules
                WHERE project_id = :projectId AND owner_user_id = :ownerUserId
                ORDER BY priority ASC, updated_at DESC
                """)
                .param("projectId", projectId.value())
                .param("ownerUserId", ownerUserId.value())
                .query(this::mapRow)
                .list();
    }

    @Override
    public List<ProjectRule> findEnabledByProject(ProjectId projectId, UserId ownerUserId) {
        return jdbcClient.sql("""
                SELECT id, project_id, owner_user_id, category, title, content,
                       priority, enabled, content_hash, created_at, updated_at
                FROM project_rules
                WHERE project_id = :projectId AND owner_user_id = :ownerUserId AND enabled = TRUE
                ORDER BY priority ASC, updated_at DESC
                """)
                .param("projectId", projectId.value())
                .param("ownerUserId", ownerUserId.value())
                .query(this::mapRow)
                .list();
    }

    @Override
    public void deleteByIdAndProject(ProjectRuleId ruleId, ProjectId projectId, UserId ownerUserId) {
        jdbcClient.sql("""
                DELETE FROM project_rules
                WHERE id = :id AND project_id = :projectId AND owner_user_id = :ownerUserId
                """)
                .param("id", ruleId.value())
                .param("projectId", projectId.value())
                .param("ownerUserId", ownerUserId.value())
                .update();
    }

    private ProjectRule mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new ProjectRule(
                new ProjectRuleId(rs.getObject("id", UUID.class)),
                new ProjectId(rs.getObject("project_id", UUID.class)),
                new UserId(rs.getObject("owner_user_id", UUID.class)),
                ProjectRuleCategory.parseOrDefault(rs.getString("category")),
                rs.getString("title"),
                rs.getString("content"),
                rs.getInt("priority"),
                rs.getBoolean("enabled"),
                rs.getString("content_hash"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant()
        );
    }
}
