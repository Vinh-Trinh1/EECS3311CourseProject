package AIChat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

public class AgentMemory {
    private static final int MAX_TURNS = 10;
    private final Deque<String> turns = new ArrayDeque<>();

    public synchronized void remember(String question, String answer) {
        turns.addLast("User: " + question + "\nAssistant: " + answer);
        while (turns.size() > MAX_TURNS) {
            turns.removeFirst();
        }
    }

    public synchronized List<String> getRecentTurns() {
        return Collections.unmodifiableList(new ArrayList<>(turns));
    }

    public synchronized String asPromptContext() {
        StringBuilder context = new StringBuilder();
        for (String turn : turns) {
            context.append(turn).append('\n');
        }
        return context.toString();
    }

    public synchronized String asPromptContext(int maxChars) {
        if (maxChars < 0) {
            throw new IllegalArgumentException("Prompt context limit cannot be negative.");
        }
        int firstIncluded = turns.size();
        int length = 0;
        int index = turns.size() - 1;
        Iterator<String> iterator = turns.descendingIterator();
        while (iterator.hasNext()) {
            String turn = iterator.next();
            int turnLength = turn.length() + 1;
            if (turnLength > maxChars - length) {
                break;
            }
            length += turnLength;
            firstIncluded = index--;
        }

        StringBuilder context = new StringBuilder(length);
        int current = 0;
        for (String turn : turns) {
            if (current++ >= firstIncluded) {
                context.append(turn).append('\n');
            }
        }
        return context.toString();
    }
}
