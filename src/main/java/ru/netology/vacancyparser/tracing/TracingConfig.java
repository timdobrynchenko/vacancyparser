package ru.netology.vacancyparser.tracing;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.autoconfigure.spi.AutoConfigurationCustomizerProvider;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TracingConfig {

    @Bean
    public Tracer vacancyTracer(OpenTelemetry openTelemetry) {
        return openTelemetry.getTracer("ru.netology.vacancyparser");
    }

    @Bean
    public AutoConfigurationCustomizerProvider vacancySamplerCustomizer(@Value("${tracing.ratio:1.0}") double ratio) {
        return customizer -> customizer.addSamplerCustomizer(
                (sampler, config) -> Sampler.parentBased(new VacancySampler(ratio)));
    }
}
