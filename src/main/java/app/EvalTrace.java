package app;

import com.fasterxml.jackson.databind.JsonNode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/**
 * Owns the trace exporter for ONE evaluation Input. The Agent session lives for the whole Case,
 * but KUMA sends fresh OTLP settings with every Input, so a new EvalTrace is opened per Input.
 */
public final class EvalTrace implements AutoCloseable {
    private static volatile Tracer current;

    private final CheckedExporter exporter;
    private final SdkTracerProvider provider;

    EvalTrace(SpanExporter delegate) {
        this.exporter = new CheckedExporter(delegate);
        this.provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
    }

    /** Builds the exporter from the "otlp" object of one request line. */
    static EvalTrace fromSettings(JsonNode settings) {
        String endpoint = text(settings, "OTEL_EXPORTER_OTLP_TRACES_ENDPOINT");
        String protocol = text(settings, "OTEL_EXPORTER_OTLP_TRACES_PROTOCOL");
        String headers = text(settings, "OTEL_EXPORTER_OTLP_TRACES_HEADERS");
        String prefix = "Authorization=";
        if (!"http/protobuf".equals(protocol) || !headers.startsWith(prefix + "Bearer ")) {
            throw new IllegalStateException("Unexpected OTLP settings from the evaluation runner.");
        }
        SpanExporter delegate = OtlpHttpSpanExporter.builder()
                .setEndpoint(endpoint)
                .addHeader("Authorization", headers.substring(prefix.length()))
                .setTimeout(Duration.ofSeconds(3))
                .build();
        return new EvalTrace(delegate);
    }

    private static String text(JsonNode settings, String name) {
        JsonNode value = settings.get(name);
        if (value == null || !value.isTextual()) {
            throw new IllegalStateException("Missing OTLP setting " + name);
        }
        return value.asText();
    }

    Tracer tracer() {
        return provider.get("eecs3311.finance-agent");
    }

    /** Makes this trace the target for model/tool spans created while the Input is processed. */
    void activate() {
        current = tracer();
    }

    static void deactivate() {
        current = null;
    }

    /** The tracer for the Input being processed, or null when tracing is off. */
    static Tracer currentTracer() {
        return current;
    }

    /** True only if every span was flushed and the exporter confirmed delivery. */
    boolean delivered() {
        boolean flushed = provider.forceFlush().join(4, TimeUnit.SECONDS).isSuccess();
        return flushed && !exporter.exports.isEmpty()
                && CompletableResultCode.ofAll(exporter.exports)
                        .join(4, TimeUnit.SECONDS).isSuccess();
    }

    @Override
    public void close() {
        deactivate();
        provider.close();
    }

    private static final class CheckedExporter implements SpanExporter {
        private final SpanExporter delegate;
        private final Collection<CompletableResultCode> exports = new ConcurrentLinkedQueue<>();

        CheckedExporter(SpanExporter delegate) {
            this.delegate = delegate;
        }

        @Override
        public CompletableResultCode export(Collection<SpanData> spans) {
            CompletableResultCode result = delegate.export(spans);
            exports.add(result);
            return result;
        }

        @Override
        public CompletableResultCode flush() {
            return delegate.flush();
        }

        @Override
        public CompletableResultCode shutdown() {
            return delegate.shutdown();
        }
    }
}
