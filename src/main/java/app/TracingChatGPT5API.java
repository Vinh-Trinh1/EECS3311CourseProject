package app;

import AIIntegration.ChatGPT5API;
import AIIntegration.ChatGPT5Response;
import AIIntegration.OpenAIResponsesAPI;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import java.io.IOException;

/**
 * Records the actual model request/response as a GenAI "chat" span. The project calls OpenAI
 * through its own HttpURLConnection client, so no automatic instrumentation exists; this wraps
 * the real call once. When no Input trace is active it only delegates.
 */
public final class TracingChatGPT5API implements ChatGPT5API {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final ChatGPT5API delegate;

    public TracingChatGPT5API(ChatGPT5API delegate) {
        this.delegate = delegate;
    }

    @Override
    public ChatGPT5Response chatCompletion(String prompt) throws IOException {
        Tracer tracer = EvalTrace.currentTracer();
        if (tracer == null) {
            return delegate.chatCompletion(prompt);
        }
        boolean real = delegate instanceof OpenAIResponsesAPI;
        String model = real ? ((OpenAIResponsesAPI) delegate).getModel() : "offline-fallback";
        Span span = tracer.spanBuilder("chat " + model).startSpan();
        span.setAttribute("gen_ai.operation.name", "chat");
        span.setAttribute("gen_ai.system", real ? "openai" : "offline-fallback");
        span.setAttribute("gen_ai.request.model", model);
        span.setAttribute("gen_ai.input.messages", message("user", prompt));
        try (Scope ignored = span.makeCurrent()) {
            ChatGPT5Response response = delegate.chatCompletion(prompt);
            if (response != null && response.getContent() != null) {
                span.setAttribute("gen_ai.output.messages",
                        message("assistant", response.getContent()));
            }
            span.setStatus(StatusCode.OK);
            return response;
        } catch (IOException | RuntimeException error) {
            span.setStatus(StatusCode.ERROR);
            throw error;
        } finally {
            span.end();
        }
    }

    private static String message(String role, String content) {
        ArrayNode messages = JSON.createArrayNode();
        ObjectNode message = messages.addObject();
        message.put("role", role);
        message.put("content", content);
        return messages.toString();
    }
}
