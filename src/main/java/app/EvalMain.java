package app;

import AIChat.AIController;
import AIChat.AgentTool;
import AIIntegration.AIService;
import AIIntegration.AIServiceFactory;
import AIIntegration.ChatGPTAdapter;
import AIIntegration.OfflineChatGPT5;
import AIIntegration.AIServiceProxy;
import AIIntegration.ChatGPT5API;
import DatabaseService.DatabaseService;
import DashboardCategories.Expense;
import FinancialData.FinancialDataFacade;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.function.UnaryOperator;

public final class EvalMain {
    private static final String EVAL_ACCOUNT = "kuma-eval@example.com";
    private static final ObjectMapper JSON = new ObjectMapper();

    private EvalMain() {
    }

    public static void main(String[] args) {
        if (args.length != 1 || !"--eval-session".equals(args[0])) {
            System.err.println("Usage: java -jar my-agent.jar --eval-session");
            System.exit(2);
        }

        DatabaseService databaseService = null;
        try {
            configureEvaluationDatabase();
            databaseService = DatabaseService.getInstance();
            seedEvaluationData(databaseService);
            EvalSession session = new EvalSession(
                    EVAL_ACCOUNT,
                    new AIController(
                            new FinancialDataFacade(databaseService),
                            createEvaluationService(),
                            new UnaryOperator<AgentTool>() {
                                @Override
                                public AgentTool apply(AgentTool tool) {
                                    return new TracingAgentTool(tool);
                                }
                            }));

            BufferedReader in = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true);
            serve(in, out, session);
        } catch (Exception error) {
            System.err.println("Evaluation failed: " + error.getMessage());
            System.exit(1);
        } finally {
            if (databaseService != null) {
                try {
                    databaseService.close();
                } catch (Exception ignored) {
                    // A closed session is not a request response.
                }
            }
        }
    }

    /**
     * Handles one JSON line per Input until EOF. Each Input gets its own trace exporter built
     * from the request's "otlp" settings; the Agent session itself is shared by all Inputs.
     * Request failures propagate so the process exits nonzero, as the runner expects.
     */
    static void serve(BufferedReader in, PrintWriter out, EvalSession session) throws Exception {
        String line;
        while ((line = in.readLine()) != null) {
            JsonNode request = JSON.readTree(line);
            if (request == null || !request.hasNonNull("id") || !request.hasNonNull("input")) {
                throw new IOException("Evaluation request requires id and input.");
            }
            String id = request.get("id").asText();
            String input = request.get("input").asText();

            EvalTrace trace = openTrace(request.get("otlp"));
            String answer;
            boolean exported = false;
            try {
                answer = answerTraced(session, input, trace);
                if (trace != null) {
                    exported = trace.delivered();
                    if (!exported) {
                        System.err.println("Trace export incomplete; returning the actual answer.");
                    }
                }
            } finally {
                if (trace != null) {
                    trace.close();
                }
            }

            ObjectNode response = JSON.createObjectNode();
            response.put("id", id);
            response.put("output", answer);
            response.put("telemetry_export_ok", exported);
            out.println(JSON.writeValueAsString(response));
            if (out.checkError()) {
                throw new IOException("Evaluation response pipe closed.");
            }
        }
    }

    private static EvalTrace openTrace(JsonNode otlp) {
        if (otlp == null || !otlp.isObject()) {
            return null;
        }
        try {
            return EvalTrace.fromSettings(otlp);
        } catch (RuntimeException error) {
            // Missing capture must not block the evaluation; the flag stays false.
            System.err.println("Trace export disabled for this Input: " + error.getMessage());
            return null;
        }
    }

    private static String answerTraced(EvalSession session, String input, EvalTrace trace)
            throws Exception {
        if (trace == null) {
            return session.answer(input);
        }
        trace.activate();
        Span span = trace.tracer().spanBuilder("invoke_agent finance_assistant").startSpan();
        span.setAttribute("gen_ai.operation.name", "invoke_agent");
        span.setAttribute("gen_ai.agent.name", "finance_assistant");
        try (Scope ignored = span.makeCurrent()) {
            String answer = session.answer(input);
            span.setStatus(StatusCode.OK);
            return answer;
        } catch (Exception error) {
            span.setStatus(StatusCode.ERROR);
            throw error;
        } finally {
            span.end();
        }
    }

    static AIService createEvaluationService() {
        String key = System.getenv("OPENAI_API_KEY");
        boolean hasKey = key != null && !key.trim().isEmpty();
        if (!hasKey) {
            String configured = System.getProperty("openai.api.key");
            hasKey = configured != null && !configured.trim().isEmpty();
        }
        if (!hasKey && "1".equals(System.getenv("EVAL_REQUIRE_OPENAI"))) {
            throw new IllegalStateException(
                    "EVAL_REQUIRE_OPENAI=1 but no OPENAI_API_KEY is configured.");
        }
        if (!hasKey) {
            System.err.println("WARNING: no OPENAI_API_KEY; using the offline fallback model. "
                    + "Do not use this for official KUMA evidence.");
            return new AIServiceProxy(new ChatGPTAdapter(
                    new TracingChatGPT5API(new OfflineChatGPT5())));
        }
        return AIServiceFactory.createDefaultService(new UnaryOperator<ChatGPT5API>() {
            @Override
            public ChatGPT5API apply(ChatGPT5API api) {
                return new TracingChatGPT5API(api);
            }
        });
    }

    private static void configureEvaluationDatabase() throws IOException {
        String configuredPath = System.getenv("FINANCE_DB_PATH");
        Path databasePath;
        if (configuredPath != null && !configuredPath.trim().isEmpty()) {
            databasePath = Paths.get(configuredPath);
        } else {
            databasePath = Paths.get(System.getProperty("java.io.tmpdir"), "kuma-finance.db");
        }
        Files.createDirectories(databasePath.toAbsolutePath().getParent());
        System.setProperty("finance.db.path", databasePath.toAbsolutePath().toString());
    }

    private static void seedEvaluationData(DatabaseService database) throws Exception {
        try (java.sql.PreparedStatement deleteExpenses =
                     database.getConnection().prepareStatement(
                             "DELETE FROM monthly_expenses WHERE account_email = ? COLLATE NOCASE")) {
            deleteExpenses.setString(1, EVAL_ACCOUNT);
            deleteExpenses.executeUpdate();
        }
        try (java.sql.PreparedStatement deleteBudgetLines =
                     database.getConnection().prepareStatement(
                             "DELETE FROM budget_lines WHERE budget_id IN "
                                     + "(SELECT id FROM budgets WHERE account_email = ? COLLATE NOCASE)")) {
            deleteBudgetLines.setString(1, EVAL_ACCOUNT);
            deleteBudgetLines.executeUpdate();
        }
        try (java.sql.PreparedStatement deleteBudgets =
                     database.getConnection().prepareStatement(
                             "DELETE FROM budgets WHERE account_email = ? COLLATE NOCASE")) {
            deleteBudgets.setString(1, EVAL_ACCOUNT);
            deleteBudgets.executeUpdate();
        }
        database.saveBalance(EVAL_ACCOUNT, new BigDecimal("4250.50"));

        LocalDate today = LocalDate.now();
        saveExpense(database, "Monthly rent", "Housing",
                new BigDecimal("1650.00"), today.minusDays(2));
        saveExpense(database, "Neighborhood grocery store", "Groceries",
                new BigDecimal("86.42"), today.minusDays(5));
        saveExpense(database, "Bus pass", "Transportation",
                new BigDecimal("72.00"), today.minusDays(8));
        saveExpense(database, "Internet bill", "Bills",
                new BigDecimal("65.00"), today.minusDays(12));
    }

    private static void saveExpense(
            DatabaseService database, String description, String category,
            BigDecimal amount, LocalDate date) throws Exception {
        Expense expense = new Expense(amount, date, description);
        expense.assignCategory(category);
        database.saveExpense(EVAL_ACCOUNT, expense);
    }
}
