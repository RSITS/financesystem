package com.finance.cli;

import java.util.ArrayList;
import java.util.List;

final class CommandParser {
    private CommandParser() {
    }

    static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        boolean quoted = false;
        boolean tokenStarted = false;
        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (current == '"') {
                quoted = !quoted;
                tokenStarted = true;
            } else if (current == '\\' && quoted && index + 1 < line.length()) {
                token.append(line.charAt(++index));
                tokenStarted = true;
            } else if (Character.isWhitespace(current) && !quoted) {
                if (tokenStarted) {
                    tokens.add(token.toString());
                    token.setLength(0);
                    tokenStarted = false;
                }
            } else {
                token.append(current);
                tokenStarted = true;
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("Не закрыта кавычка в команде.");
        }
        if (tokenStarted) {
            tokens.add(token.toString());
        }
        return tokens;
    }
}
