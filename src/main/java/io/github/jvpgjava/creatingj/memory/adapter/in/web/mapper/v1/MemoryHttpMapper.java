package io.github.jvpgjava.creatingj.memory.adapter.in.web.mapper.v1;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.CreateUserMemoryRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ExportUserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ImportUserMemoriesRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ImportUserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UpdateUserMemoryRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UserMemoryResponse;
import io.github.jvpgjava.creatingj.memory.application.port.in.ManageUserMemoriesUseCase;
import io.github.jvpgjava.creatingj.memory.domain.MemoryCategory;
import io.github.jvpgjava.creatingj.memory.domain.MemoryId;
import io.github.jvpgjava.creatingj.memory.domain.MemoryImportParser;
import io.github.jvpgjava.creatingj.memory.domain.MemorySource;
import io.github.jvpgjava.creatingj.memory.domain.UserMemory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class MemoryHttpMapper {

    private final ObjectMapper objectMapper;

    public MemoryHttpMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ManageUserMemoriesUseCase.CreateCommand toCreateCommand(UserId actorId, CreateUserMemoryRequest request) {
        return new ManageUserMemoriesUseCase.CreateCommand(
                actorId,
                MemoryCategory.parseOrDefault(request.category()),
                request.title(),
                request.content(),
                MemorySource.MANUAL,
                request.enabled() == null || request.enabled()
        );
    }

    public ManageUserMemoriesUseCase.UpdateCommand toUpdateCommand(
            UserId actorId,
            String memoryId,
            UpdateUserMemoryRequest request
    ) {
        MemoryCategory category = (request.category() == null || request.category().isBlank())
                ? null
                : MemoryCategory.parseOrDefault(request.category());
        return new ManageUserMemoriesUseCase.UpdateCommand(
                actorId,
                MemoryId.parse(memoryId),
                category,
                request.title(),
                request.content(),
                request.enabled()
        );
    }

    public ManageUserMemoriesUseCase.ImportCommand toImportCommand(UserId actorId, ImportUserMemoriesRequest request) {
        MemoryCategory defaultCategory = MemoryCategory.parseOrDefault(request.defaultCategory());
        MemorySource source = MemorySource.parseOrDefault(request.source(), MemorySource.IMPORTED_TEXT);

        List<ManageUserMemoriesUseCase.ImportItem> structured = new ArrayList<>();
        if (request.items() != null) {
            for (ImportUserMemoriesRequest.ImportMemoryItemRequest item : request.items()) {
                if (item != null && item.content() != null && !item.content().isBlank()) {
                    MemoryCategory itemCat = (item.category() == null || item.category().isBlank())
                            ? defaultCategory
                            : MemoryCategory.parseOrDefault(item.category());
                    structured.add(new ManageUserMemoriesUseCase.ImportItem(
                            itemCat,
                            item.title(),
                            item.content(),
                            item.enabled() == null || item.enabled()
                    ));
                }
            }
        }

        String remainingRawText = request.rawText();
        if (remainingRawText != null && !remainingRawText.isBlank()) {
            String trimmed = remainingRawText.trim();
            if ((trimmed.startsWith("{") && trimmed.endsWith("}"))
                    || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
                List<ManageUserMemoriesUseCase.ImportItem> parsedJson = tryParseJsonMemories(trimmed, defaultCategory);
                if (!parsedJson.isEmpty()) {
                    structured.addAll(parsedJson);
                    remainingRawText = null;
                    if (source == MemorySource.IMPORTED_TEXT) {
                        source = MemorySource.IMPORTED_JSON;
                    }
                }
            }
        }

        return new ManageUserMemoriesUseCase.ImportCommand(
                actorId,
                source,
                defaultCategory,
                remainingRawText,
                List.copyOf(structured)
        );
    }

    public UserMemoryResponse toResponse(UserMemory memory) {
        return new UserMemoryResponse(
                memory.id().toString(),
                memory.category().name(),
                memory.title(),
                memory.content(),
                memory.source().name(),
                memory.enabled(),
                memory.createdAt(),
                memory.updatedAt()
        );
    }

    public UserMemoriesResponse toListResponse(ManageUserMemoriesUseCase.MemoryListResult result) {
        return new UserMemoriesResponse(
                result.items().stream().map(this::toResponse).toList(),
                result.enabledCount(),
                result.maxAllowed()
        );
    }

    public ImportUserMemoriesResponse toImportResponse(ManageUserMemoriesUseCase.ImportResult result) {
        return new ImportUserMemoriesResponse(
                result.importedCount(),
                result.skippedDuplicateCount(),
                result.skippedUnsafeCount(),
                result.skippedLimitCount(),
                result.imported().stream().map(this::toResponse).toList()
        );
    }

    public ExportUserMemoriesResponse toExportResponse(
            String format,
            Instant exportedAt,
            String markdown,
            List<UserMemory> memories
    ) {
        return new ExportUserMemoriesResponse(
                format,
                exportedAt,
                memories.size(),
                markdown,
                memories.stream().map(this::toResponse).toList()
        );
    }

    private List<ManageUserMemoriesUseCase.ImportItem> tryParseJsonMemories(
            String jsonText,
            MemoryCategory defaultCategory
    ) {
        try {
            JsonNode root = objectMapper.readTree(jsonText);
            JsonNode arrayNode = null;
            if (root.isArray()) {
                arrayNode = root;
            } else if (root.isObject()) {
                if (root.has("memories") && root.get("memories").isArray()) {
                    arrayNode = root.get("memories");
                } else if (root.has("items") && root.get("items").isArray()) {
                    arrayNode = root.get("items");
                }
            }
            if (arrayNode == null) {
                return List.of();
            }
            List<ManageUserMemoriesUseCase.ImportItem> out = new ArrayList<>();
            for (JsonNode element : arrayNode) {
                if (out.size() >= MemoryImportParser.MAX_IMPORT_BATCH) {
                    break;
                }
                if (element.isString()) {
                    String text = element.asString();
                    if (!text.isBlank()) {
                        out.add(new ManageUserMemoriesUseCase.ImportItem(defaultCategory, null, text, true));
                    }
                } else if (element.isObject()) {
                    String content = readTextField(element, "content", "text", "memory", "value");
                    if (content == null || content.isBlank()) {
                        continue;
                    }
                    String title = readTextField(element, "title", "name", "key");
                    String catRaw = readTextField(element, "category", "type", "group");
                    MemoryCategory category = (catRaw == null || catRaw.isBlank())
                            ? defaultCategory
                            : MemoryCategory.parseOrDefault(catRaw);
                    boolean enabled = !element.has("enabled") || element.get("enabled").asBoolean(true);
                    out.add(new ManageUserMemoriesUseCase.ImportItem(category, title, content, enabled));
                }
            }
            return out;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private static String readTextField(JsonNode node, String... names) {
        for (String name : names) {
            if (node.has(name) && node.get(name).isString()) {
                String value = node.get(name).asString();
                if (!value.isBlank()) {
                    return value;
                }
            }
        }
        return null;
    }
}
