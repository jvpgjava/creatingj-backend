package io.github.jvpgjava.creatingj.memory.adapter.in.web.controller.v1;

import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.apidocs.v1.MemoryApiDocs;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.CreateUserMemoryRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ExportUserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ImportUserMemoriesRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ImportUserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UpdateUserMemoryRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UserMemoryResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.mapper.v1.MemoryHttpMapper;
import io.github.jvpgjava.creatingj.memory.application.port.in.ManageUserMemoriesUseCase;
import io.github.jvpgjava.creatingj.memory.domain.MemoryId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/memories")
public final class MemoryController implements MemoryApiDocs {

    private final ManageUserMemoriesUseCase manageMemories;
    private final MemoryHttpMapper mapper;
    private final ClockPort clock;

    public MemoryController(
            ManageUserMemoriesUseCase manageMemories,
            MemoryHttpMapper mapper,
            ClockPort clock
    ) {
        this.manageMemories = manageMemories;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    @GetMapping
    public ResponseEntity<UserMemoriesResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(mapper.toListResponse(manageMemories.list(actor.id())));
    }

    @Override
    @PostMapping
    public ResponseEntity<UserMemoryResponse> create(
            @Valid @RequestBody CreateUserMemoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        var created = manageMemories.create(mapper.toCreateCommand(actor.id(), request));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(created));
    }

    @Override
    @PatchMapping("/{memoryId}")
    public ResponseEntity<UserMemoryResponse> update(
            @PathVariable String memoryId,
            @Valid @RequestBody UpdateUserMemoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        var updated = manageMemories.update(mapper.toUpdateCommand(actor.id(), memoryId, request));
        return ResponseEntity.ok(mapper.toResponse(updated));
    }

    @Override
    @DeleteMapping("/{memoryId}")
    public ResponseEntity<Void> delete(
            @PathVariable String memoryId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        manageMemories.delete(actor.id(), MemoryId.parse(memoryId));
        return ResponseEntity.noContent().build();
    }

    @Override
    @PostMapping("/import")
    public ResponseEntity<ImportUserMemoriesResponse> importMemories(
            @Valid @RequestBody ImportUserMemoriesRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        var result = manageMemories.importMemories(mapper.toImportCommand(actor.id(), request));
        return ResponseEntity.ok(mapper.toImportResponse(result));
    }

    @Override
    @GetMapping("/export")
    public ResponseEntity<ExportUserMemoriesResponse> export(
            @RequestParam(defaultValue = "json") String format,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        String normalizedFormat = "markdown".equalsIgnoreCase(format == null ? "" : format.trim())
                ? "markdown"
                : "json";
        var listed = manageMemories.list(actor.id());
        String markdown = manageMemories.exportMarkdown(actor.id());
        return ResponseEntity.ok(mapper.toExportResponse(
                normalizedFormat.toLowerCase(Locale.ROOT),
                clock.now(),
                markdown,
                listed.items()
        ));
    }
}
