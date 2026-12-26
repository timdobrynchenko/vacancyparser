package ru.netology.vacancyparser.tracing;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.data.LinkData;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.sdk.trace.samplers.SamplingResult;

import java.util.List;

// Решает, какие трейсы записывать в Jaeger:
// - /actuator, /h2-console и SQL вне запроса не пишем;
// - запрос с ?trace=1 пишем всегда;
// - из остальных пишем долю tracing.ratio
public class VacancySampler implements Sampler {

    private static final AttributeKey<String> URL_PATH = AttributeKey.stringKey("url.path");
    private static final AttributeKey<String> URL_QUERY = AttributeKey.stringKey("url.query");

    private final Sampler ratio;

    public VacancySampler(double ratio) {
        this.ratio = Sampler.traceIdRatioBased(ratio);
    }

    @Override
    public SamplingResult shouldSample(Context parentContext, String traceId, String name, SpanKind spanKind,
                                       Attributes attributes, List<LinkData> parentLinks) {
        String path = attributes.get(URL_PATH);
        if (path != null && (path.startsWith("/actuator") || path.startsWith("/h2-console"))) {
            return SamplingResult.drop();
        }
        // SQL вне запроса
        if (spanKind == SpanKind.CLIENT) {
            return SamplingResult.drop();
        }
        String query = attributes.get(URL_QUERY);
        if (query != null && query.contains("trace=1")) {
            return SamplingResult.recordAndSample();
        }
        return ratio.shouldSample(parentContext, traceId, name, spanKind, attributes, parentLinks);
    }

    @Override
    public String getDescription() {
        return "VacancySampler{" + ratio.getDescription() + "}";
    }
}
