package io.github.jvpgjava.creatingj.memory.application.port.out;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.memory.domain.MemoryId;
import io.github.jvpgjava.creatingj.memory.domain.UserMemory;

import java.util.List;
import java.util.Optional;

public interface UserMemoryStorePort {

    UserMemory save(UserMemory memory);

    Optional<UserMemory> findByIdAndOwner(MemoryId memoryId, UserId ownerUserId);

    Optional<UserMemory> findByOwnerAndContentHash(UserId ownerUserId, String contentHash);

    List<UserMemory> findByOwner(UserId ownerUserId);

    List<UserMemory> findEnabledByOwner(UserId ownerUserId);

    long countByOwner(UserId ownerUserId);

    boolean deleteByIdAndOwner(MemoryId memoryId, UserId ownerUserId);
}
