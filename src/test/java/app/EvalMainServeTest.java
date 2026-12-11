package app;

import AIIntegration.AIService;
import DatabaseService.DatabaseService;
import FinancialData.FinancialDataFacade;
import AIChat.AIController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.file.Paths;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Verifies the JSON-line protocol the KUMA runner depends on. */
public class EvalMainServeTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private DatabaseService database;
    private String originalDatabasePath;

    @Before
    public void setUp() throws Exception {
        originalDatabasePath = System.getProperty("finance.db.path");
        System.setProperty("finance.db.path",
                Paths.get("eval-serve-test.db").toAbsolutePath().toString());
        database = DatabaseService.getInstance();
        database.saveBalance("kuma-eval@example.com", new BigDecimal("4250.50"));
    }

    @After
    public void tearDown() throws Exception {
        if (database != null) {
            database.close();
        }
        if (originalDatabasePath == null) {
            System.clearProperty("finance.db.path");
        } else {
            System.setProperty("finance.db.path", originalDatabasePath);
        }
    }

    private EvalSession session(AIService service) {
        return new EvalSession("kuma-eval@example.com",
                new AIController(new FinancialDataFacade(database), service));
    }

    private String[] serve(String requests, EvalSession session) throws Exception {
        StringWriter written = new StringWriter();
        PrintWriter out = new PrintWriter(written, true);
        EvalMain.serve(new BufferedReader(new StringReader(requests)), out, session);
        String text = written.toString().trim();
        return text.isEmpty() ? new String[0] : text.split("\\R");
    }

    @Test
    public void returnsOneMatchingJsonLinePerInputAndKeepsSessionState() throws Exception {
        final int[] calls = {0};
        AIService service = prompt -> {
            calls[0]++;
            return "turn " + calls[0] + " sawPrevious=" + prompt.contains("first question");
        };
        String requests = "{\"id\":\"a\",\"input\":\"first question\"}\n"
                + "{\"id\":\"b\",\"input\":\"second question\"}\n";

        String[] lines = serve(requests, session(service));

        assertEquals(2, lines.length);
        JsonNode first = JSON.readTree(lines[0]);
        JsonNode second = JSON.readTree(lines[1]);
        assertEquals("a", first.get("id").asText());
        assertEquals("b", second.get("id").asText());
        assertTrue(second.get("output").asText().contains("sawPrevious=true"));
        assertFalse(first.get("telemetry_export_ok").asBoolean());
    }

    @Test
    public void missingOtlpSettingsStillAnswerWithoutClaimingExport() throws Exception {
        String requests = "{\"id\":\"1\",\"input\":\"hello\",\"otlp\":"
                + "{\"OTEL_EXPORTER_OTLP_TRACES_ENDPOINT\":\"http://127.0.0.1:1/v1/traces\"}}\n";

        String[] lines = serve(requests, session(prompt -> "ok"));

        JsonNode response = JSON.readTree(lines[0]);
        assertEquals("ok", response.get("output").asText());
        assertFalse(response.get("telemetry_export_ok").asBoolean());
    }

    @Test
    public void rejectsRequestWithoutId() throws Exception {
        try {
            serve("{\"input\":\"no id\"}\n", session(prompt -> "ok"));
            fail("Expected a request without an id to be rejected");
        } catch (IOException expected) {
            assertEquals("Evaluation request requires id and input.", expected.getMessage());
        }
    }

    @Test
    public void rejectsBlankInputInsteadOfAnsweringIt() throws Exception {
        try {
            serve("{\"id\":\"1\",\"input\":\"   \"}\n", session(prompt -> "ok"));
            fail("Expected blank input to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("Evaluation input is required.", expected.getMessage());
        }
    }

    @Test
    public void emptyStreamProducesNoOutput() throws Exception {
        assertEquals(0, serve("", session(prompt -> "ok")).length);
    }
}
