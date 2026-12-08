package app;

import AIChat.AIController;
import java.io.IOException;
import java.sql.SQLException;

public final class EvalSession {
    private final String accountEmail;
    private final AIController controller;

    public EvalSession(String accountEmail, AIController controller) {
        if (accountEmail == null || accountEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Evaluation account email is required.");
        }
        if (controller == null) {
            throw new IllegalArgumentException("Evaluation AI controller is required.");
        }
        this.accountEmail = accountEmail.trim();
        this.controller = controller;
    }

    public String answer(String input) throws IOException, SQLException {
        if (input == null || input.trim().isEmpty()) {
            throw new IllegalArgumentException("Evaluation input is required.");
        }
        return controller.askQuestion(accountEmail, input.trim());
    }
}
