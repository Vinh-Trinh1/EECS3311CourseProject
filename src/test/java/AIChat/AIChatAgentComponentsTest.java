package AIChat;

import AIIntegration.AIService;
import DatabaseService.DatabaseService;
import FinancialData.FinancialDataFacade;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class AIChatAgentComponentsTest {
    private DatabaseService database;
    private String firstAccount;
    private String secondAccount;

    @Before
    public void setUp() throws SQLException {
        database = DatabaseService.getInstance();
        String suffix = UUID.randomUUID().toString();
        firstAccount = "agent-test-" + suffix + "@example.com";
        secondAccount = "agent-test-other-" + suffix + "@example.com";
    }

    @After
    public void tearDown() throws SQLException {
        if (database != null) {
            try (java.sql.PreparedStatement statement = database.getConnection()
                    .prepareStatement("DELETE FROM account_balances WHERE account_email IN (?, ?)")) {
                statement.setString(1, firstAccount);
                statement.setString(2, secondAccount);
                statement.executeUpdate();
            } finally {
                database.close();
            }
        }
    }

    @Test
    public void agentMemoryKeepsOnlyRecentTurnsAndReturnsImmutableSnapshot() {
        AgentMemory memory = new AgentMemory();
        for (int turn = 1; turn <= 11; turn++) {
            memory.remember("question-" + turn, "answer-" + turn);
        }

        assertEquals(10, memory.getRecentTurns().size());
        assertFalse(memory.asPromptContext().contains("User: question-1\n"));
        assertTrue(memory.asPromptContext().contains("question-2"));
        assertThrows(UnsupportedOperationException.class,
                () -> memory.getRecentTurns().add("external mutation"));
    }

    @Test
    public void toolRegistryExecutesRegisteredToolAndRejectsDuplicateOrUnknownNames()
            throws SQLException {
        ToolRegistry registry = new ToolRegistry();
        AgentTool tool = new StubTool("test_tool", "result");
        registry.register(tool);

        assertEquals("result", registry.execute("test_tool"));
        assertThrows(IllegalArgumentException.class, () -> registry.register(tool));
        assertThrows(IllegalArgumentException.class, () -> registry.execute("missing"));
    }

    @Test
    public void financialDataToolReturnsAccountContextAndValidatesOwner() throws Exception {
        database.saveBalance(firstAccount, new BigDecimal("321.45"));
        GetFinancialDataTool tool = new GetFinancialDataTool(
                new FinancialDataFacade(database), firstAccount);

        assertTrue(tool.execute().contains("$321.45"));
        assertThrows(IllegalArgumentException.class,
                () -> new GetFinancialDataTool(new FinancialDataFacade(database), " "));
    }

    @Test
    public void chatAIIncludesFinancialContextAndConversationHistory() throws Exception {
        StringBuilder prompts = new StringBuilder();
        AtomicInteger callCount = new AtomicInteger();
        AIService service = prompt -> {
            prompts.append(prompt).append('\n');
            return "answer-" + callCount.incrementAndGet();
        };
        ToolRegistry registry = new ToolRegistry();
        registry.register(new StubTool("financial_data", "Balance: $321.45"));
        ChatAI chat = new ChatAI(service, new AgentMemory(), registry);

        assertEquals("answer-1", chat.processQuestion("First question"));
        assertEquals("answer-2", chat.processQuestion("Follow-up"));
        assertTrue(prompts.toString().contains("Balance: $321.45"));
        assertTrue(prompts.toString().contains("User: First question"));
        assertTrue(prompts.toString().contains("Question: Follow-up"));
    }

    @Test
    public void controllerKeepsConversationMemoryIsolatedPerAccount()
            throws SQLException, IOException {
        database.saveBalance(firstAccount, new BigDecimal("321.45"));
        database.saveBalance(secondAccount, new BigDecimal("765.00"));
        StringBuilder prompts = new StringBuilder();
        AIService service = prompt -> {
            prompts.append("---PROMPT---\n").append(prompt).append('\n');
            return "ok";
        };
        AIController controller = new AIController(
                new FinancialDataFacade(database), service);

        controller.askQuestion(firstAccount, "first user's question");
        controller.askQuestion(firstAccount.toUpperCase(java.util.Locale.ROOT),
                "first user's follow-up");
        controller.askQuestion(secondAccount, "second user's question");

        String[] accountPrompts = prompts.toString().split("---PROMPT---\\n");
        assertEquals(3, accountPrompts.length - 1);
        assertTrue(accountPrompts[2].contains("first user's question"));
        assertFalse(accountPrompts[3].contains("first user's question"));
        assertTrue(accountPrompts[3].contains("Question: second user's question"));
    }

    private static final class StubTool implements AgentTool {
        private final String name;
        private final String result;

        private StubTool(String name, String result) {
            this.name = name;
            this.result = result;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String execute() {
            return result;
        }
    }
}
