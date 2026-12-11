package app;

import AIChat.AgentTool;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import java.sql.SQLException;

/** Records the actual tool execution (arguments and result) as a GenAI "execute_tool" span. */
public final class TracingAgentTool implements AgentTool {
    private final AgentTool delegate;

    public TracingAgentTool(AgentTool delegate) {
        this.delegate = delegate;
    }

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public String execute() throws SQLException {
        Tracer tracer = EvalTrace.currentTracer();
        if (tracer == null) {
            return delegate.execute();
        }
        Span span = tracer.spanBuilder("execute_tool " + delegate.getName()).startSpan();
        span.setAttribute("gen_ai.operation.name", "execute_tool");
        span.setAttribute("gen_ai.tool.name", delegate.getName());
        // The tool takes no arguments: it reads the signed-in account's records.
        span.setAttribute("gen_ai.tool.call.arguments", "{}");
        try (Scope ignored = span.makeCurrent()) {
            String result = delegate.execute();
            span.setAttribute("gen_ai.tool.call.result", result == null ? "" : result);
            span.setStatus(StatusCode.OK);
            return result;
        } catch (SQLException | RuntimeException error) {
            span.setStatus(StatusCode.ERROR);
            throw error;
        } finally {
            span.end();
        }
    }
}
