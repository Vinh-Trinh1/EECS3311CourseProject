package app;

import AIChat.AIController;
import AIIntegration.AIService;
import AIIntegration.AIServiceFactory;
import AIIntegration.ChatGPTAdapter;
import AIIntegration.OfflineChatGPT5;
import AIIntegration.AIServiceProxy;
import DatabaseService.DatabaseService;
import DashboardCategories.Expense;
import FinancialData.FinancialDataFacade;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
                            createEvaluationService()));

            BufferedReader in = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true);
            String line;
            while ((line = in.readLine()) != null) {
                JsonNode request = JSON.readTree(line);
                if (request == null || !request.has("id") || !request.has("input")) {
                    throw new IOException("Evaluation request requires id and input.");
                }
                String id = request.get("id").asText();
                String answer = session.answer(request.get("input").asText());
                ObjectNode response = JSON.createObjectNode();
                response.put("id", id);
                response.put("output", answer);
                response.put("telemetry_export_ok", false);
                out.println(JSON.writeValueAsString(response));
                if (out.checkError()) {
                    throw new IOException("Evaluation response pipe closed.");
                }
            }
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

    static AIService createEvaluationService() {
        String key = System.getenv("OPENAI_API_KEY");
        if (key == null || key.trim().isEmpty()) {
            String configured = System.getProperty("openai.api.key");
            if (configured == null || configured.trim().isEmpty()) {
                return new AIServiceProxy(new ChatGPTAdapter(new OfflineChatGPT5()));
            }
        }
        return AIServiceFactory.createDefaultService();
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
