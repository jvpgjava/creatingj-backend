package io.github.jvpgjava.creatingj.memory.adapter.out.persistence;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.memory.application.port.out.UserMemoryStorePort;
import io.github.jvpgjava.creatingj.memory.domain.MemoryCategory;
import io.github.jvpgjava.creatingj.memory.domain.MemoryId;
import io.github.jvpgjava.creatingj.memory.domain.MemorySource;
import io.github.jvpgjava.creatingj.memory.domain.UserMemory;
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
public class JdbcUserMemoryStoreAdapter implements UserMemoryStorePort {

    private final JdbcClient jdbcClient;

    public JdbcUserMemoryStoreAdapter(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public UserMemory save(UserMemory memory) {
        jdbcClient.sql("""
                INSERT INTO user_memories (
                    id, owner_user_id, category, title, content, source,
                    enabled, content_hash, created_at, updated_at
                )
                VALUES (
                    :id, :ownerUserId, :category, :title, :content, :source,
                    :enabled, :contentHash, :createdAt, :updatedAt
                )
                ON CONFLICT (id) DO UPDATE SET
                    category = EXCLUDED.category,
                    title = EXCLUDED.title,
                    content = EXCLUDED.content,
                    enabled = EXCLUDED.enabled,
                    content_hash = EXCLUDED.content_hash,
                    updated_at = EXCLUDED.updated_at
                """)
                .param("id", memory.id().value())
                .param("ownerUserId", memory.ownerUserId().value())
                .param("category", memory.category().name())
                .param("title", memory.title())
                .param("content", memory.content())
                .param("source", memory.source().name())
                .param("enabled", memory.enabled())
                .param("contentHash", memory.contentHash())
                .param("createdAt", OffsetDateTime.ofInstant(memory.createdAt(), ZoneOffset.UTC))
                .param("updatedAt", OffsetDateTime.ofInstant(memory.updatedAt(), ZoneOffset.UTC))
                .update();
        return memory;
    }

    @Override
    public Optional<UserMemory> findByIdAndOwner(MemoryId memoryId, UserId ownerUserId) {
        return jdbcClient.sql("""
                SELECT id, owner_user_id, category, title, content, source,
                       enabled, content_hash, created_at, updated_at
                FROM user_memories
                WHERE id = :id AND owner_user_id = :ownerUserId
                """)
                .param("id", memoryId.value())
                .param("ownerUserId", ownerUserId.value())
                .query(this::mapRow)
                .optional();
    }

    @Override
    public Optional<UserMemory> findByOwnerAndContentHash(UserId ownerUserId, String contentHash) {
        return jdbcClient.sql("""
                SELECT id, owner_user_id, category, title, content, source,
                       enabled, content_hash, created_at, updated_at
                FROM user_memories
                WHERE owner_user_id = :ownerUserId AND content_hash = :contentHash
                """)
                .param("ownerUserId", ownerUserId.value())
                .param("contentHash", contentHash)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public List<UserMemory> findByOwner(UserId ownerUserId) {
        return jdbcClient.sql("""
                SELECT id, owner_user_id, category, title, content, source,
                       enabled, content_hash, created_at, updated_at
                FROM user_memories
                WHERE owner_user_id = :ownerUserId
                ORDER BY enabled DESC, updated_at DESC
                """)
                .param("ownerUserId", ownerUserId.value())
                .query(this::mapRow)
                .list();
    }

    @Override
    public List<UserMemory> findEnabledByOwner(UserId ownerUserId) {
        return jdbcClient.sql("""
                SELECT id, owner_user_id, category, title, content, source,
                       enabled, content_hash, created_at, updated_at
                FROM user_memories
                WHERE owner_user_id = :ownerUserId AND enabled = TRUE
                ORDER BY updated_at DESC
                """)
                .param("ownerUserId", ownerUserId.value())
                .query(this::mapRow)
                .list();
    }

    @Override
    public long countByOwner(UserId ownerUserId) {
        Long count = jdbcClient.sql("SELECT COUNT(*) FROM user_memories WHERE owner_user_id = :ownerUserId")
                .param("ownerUserId", ownerUserId.value())
                .query(Long.class)
                .single();
        return count == null ? 0L : count;
    }

    @Override
    public boolean deleteByIdAndOwner(MemoryId memoryId, UserId ownerUserId) {
        int rows = jdbcClient.sql("DELETE FROM user_memories WHERE id = :id AND owner_user_id = :ownerUserId")
                .param("id", memoryId.value())
                .param("ownerUserId", ownerUserId.value())
                .update();
        return rows > 0;
    }

    private UserMemory mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new UserMemory(
                new MemoryId(rs.getObject("id", UUID.class)),
                new UserId(rs.getObject("owner_user_id", UUID.class)),
                MemoryCategory.parseOrDefault(rs.getString("category")),
                rs.getString("title"),
                rs.getString("content"),
                MemorySource.parseOrDefault(rs.getString("source"), MemorySource.MANUAL),
                rs.getBoolean("enabled"),
                rs.getString("content_hash"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant()
        );
    }
}
