package io.github.jvpgjava.creatingj.inference.adapter.in.web.mapper.v1;

import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ConfiguredProviderResponse;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ConfiguredProvidersResponse;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ProviderModelResponse;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ProviderTestResponse;
import io.github.jvpgjava.creatingj.inference.domain.ConfiguredProvider;
import io.github.jvpgjava.creatingj.inference.domain.ProviderTestResult;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public final class ProviderHttpMapper {

    public ConfiguredProvidersResponse toProvidersResponse(List<ConfiguredProvider> providers) {
        return new ConfiguredProvidersResponse(providers.stream()
                .map(this::toProviderResponse)
                .toList());
    }

    private ConfiguredProviderResponse toProviderResponse(ConfiguredProvider provider) {
        return new ConfiguredProviderResponse(
                provider.provider().slug(),
                provider.privacy().name(),
                provider.models().stream()
                        .map(model -> new ProviderModelResponse(
                                model.modelId(),
                                model.vision(),
                                model.freeTier(),
                                model.privacy().name()))
                        .toList());
    }

    public ProviderTestResponse toTestResponse(ProviderTestResult result) {
        return new ProviderTestResponse(
                result.provider().slug(),
                result.model(),
                result.status().name(),
                result.latencyMs(),
                result.errorKind() == null ? null : result.errorKind().name());
    }
}
