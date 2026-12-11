package app;

import AIChat.AgentTool;
import AIIntegration.ChatGPT5API;
import AIIntegration.ChatGPT5Response;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Checks that model and tool calls are recorded as the Evidence KUMA inspects. */
public class EvalTracingTest {
    private final List<SpanData> exported = new ArrayList<>();

    @After
    public void clearTrace() {
        EvalTrace.deactivate();
    }

    private EvalTrace newTrace() {
        return new EvalTrace(new SpanExporter() {
            @Override
            public CompletableResultCode export(Collection<SpanData> spans) {
                exported.addAll(spans);
                return CompletableResultCode.ofSuccess();
            }

            @Override
            public CompletableResultCode flush() {
                return CompletableResultCode.ofSuccess();
            }

            @Override
            public CompletableResultCode shutdown() {
                return CompletableResultCode.ofSuccess();
            }
        });
    }

    private static String attr(SpanData span, String key) {
        return span.getAttributes().get(AttributeKey.stringKey(key));
    }

    @Test
    public void modelCallIsRecordedWithInputAndOutputMessages() throws Exception {
        EvalTrace trace = newTrace();
        trace.activate();
        ChatGPT5API api = new TracingChatGPT5API(
                prompt -> new ChatGPT5Response("answer to " + prompt));

        ChatGPT5Response response = api.chatCompletion("What is my balance?");
        trace.close();

        assertEquals("answer to What is my balance?", response.getContent());
        assertEquals(1, exported.size());
        SpanData span = exported.get(0);
        assertEquals("chat", attr(span, "gen_ai.operation.name"));
        assertTrue(attr(span, "gen_ai.input.messages").contains("What is my balance?"));
        assertTrue(attr(span, "gen_ai.output.messages").contains("answer to"));
        assertEquals("offline-fallback", attr(span, "gen_ai.system"));
    }

    @Test
    public void toolCallIsRecordedWithArgumentsAndResult() throws Exception {
        EvalTrace trace = newTrace();
        trace.activate();
        AgentTool tool = new TracingAgentTool(new AgentTool() {
            @Override
            public String getName() {
                return "financial_data";
            }

            @Override
            public String execute() {
                return "Balance: 4250.50";
            }
        });

        assertEquals("Balance: 4250.50", tool.execute());
        trace.close();

        assertEquals(1, exported.size());
        SpanData span = exported.get(0);
        assertEquals("execute_tool", attr(span, "gen_ai.operation.name"));
        assertEquals("financial_data", attr(span, "gen_ai.tool.name"));
        assertEquals("{}", attr(span, "gen_ai.tool.call.arguments"));
        assertEquals("Balance: 4250.50", attr(span, "gen_ai.tool.call.result"));
    }

    @Test
    public void childSpansShareTheInvocationTrace() throws Exception {
        EvalTrace trace = newTrace();
        trace.activate();
        Span root = trace.tracer().spanBuilder("invoke_agent test").startSpan();
        try (Scope ignored = root.makeCurrent()) {
            new TracingChatGPT5API(p -> new ChatGPT5Response("x")).chatCompletion("q");
        } finally {
            root.end();
        }
        trace.close();

        assertEquals(2, exported.size());
        assertEquals(exported.get(0).getTraceId(), exported.get(1).getTraceId());
    }

    @Test
    public void failuresAreRethrownAndStillEndTheSpan() throws Exception {
        EvalTrace trace = newTrace();
        trace.activate();
        ChatGPT5API failing = new TracingChatGPT5API(prompt -> {
            throw new IOException("model down");
        });
        try {
            failing.chatCompletion("q");
            fail("Expected the model failure to propagate");
        } catch (IOException expected) {
            assertEquals("model down", expected.getMessage());
        }
        trace.close();

        assertEquals(1, exported.size());
        assertEquals("ERROR", exported.get(0).getStatus().getStatusCode().name());
    }

    @Test
    public void withoutAnActiveTraceCallsPassThroughUnrecorded() throws Exception {
        assertNull(EvalTrace.currentTracer());
        ChatGPT5API api = new TracingChatGPT5API(prompt -> new ChatGPT5Response("plain"));
        assertEquals("plain", api.chatCompletion("q").getContent());
        assertEquals(0, exported.size());
    }

    @Test(expected = SQLException.class)
    public void toolFailuresPropagate() throws Exception {
        EvalTrace trace = newTrace();
        trace.activate();
        try {
            new TracingAgentTool(new AgentTool() {
                @Override
                public String getName() {
                    return "financial_data";
                }

                @Override
                public String execute() throws SQLException {
                    throw new SQLException("db down");
                }
            }).execute();
        } finally {
            trace.close();
        }
    }
}
