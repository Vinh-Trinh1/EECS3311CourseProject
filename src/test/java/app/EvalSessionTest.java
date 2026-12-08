package app;

import AIChat.AIController;
import AIIntegration.AIService;
import FinancialData.FinancialDataFacade;
import DatabaseService.DatabaseService;
import java.io.IOException;
import java.sql.SQLException;
import java.nio.file.Paths;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class EvalSessionTest {
    private DatabaseService database;
    private String originalDatabasePath;

    @Before
    public void setUp() throws Exception {
        originalDatabasePath = System.getProperty("finance.db.path");
        System.setProperty("finance.db.path",
                Paths.get("eval-session-test.db").toAbsolutePath().toString());
        database = DatabaseService.getInstance();
        database.saveBalance("kuma-eval@example.com",
                new java.math.BigDecimal("4250.50"));
    }

    @After
    public void tearDown() throws SQLException {
        if (database != null) {
            database.close();
        }
        if (originalDatabasePath == null) {
            System.clearProperty("finance.db.path");
        } else {
            System.setProperty("finance.db.path", originalDatabasePath);
        }
    }

    @Test
    public void preservesConversationStateAcrossInputs() throws Exception {
        final StringBuilder prompts = new StringBuilder();
        AIService service = prompt -> {
            prompts.append(prompt).append('\n');
            return "Turn " + (prompts.toString().split("Question:", -1).length - 1);
        };
        AIController controller = new AIController(
                new FinancialDataFacade(database), service);
        EvalSession session = new EvalSession("kuma-eval@example.com", controller);

        assertEquals("Turn 1", session.answer("What is my balance?"));
        assertEquals("Turn 2", session.answer("What did I just ask?"));
        assert(prompts.toString().contains("What is my balance?"));
        assert(prompts.toString().contains("What did I just ask?"));
    }

    @Test
    public void rejectsEmptyInput() {
        AIService service = prompt -> "unused";
        EvalSession session = new EvalSession(
                "kuma-eval@example.com",
                new AIController(new FinancialDataFacade(database), service));
        try {
            session.answer("   ");
            fail("Expected empty evaluation input to be rejected");
        } catch (IllegalArgumentException | IOException | SQLException expected) {
            assertEquals("Evaluation input is required.", expected.getMessage());
        }
    }
}
