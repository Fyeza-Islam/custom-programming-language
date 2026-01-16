import AST.*;
import java.util.LinkedList;
import java.util.Optional;

public class TokenManager {

    private LinkedList<Token> tokens;

    // Constructor
    public TokenManager(LinkedList<Token> tokens) {
        this.tokens = tokens;
    }

    // Get the current line number from the first token in the list
    public int getLine() {
        return tokens.getFirst().LineNumber;
    }

    // Get the current column number from the first token in the list
    public int getColumn() {
        return tokens.getFirst().ColumnNumber;
    }

    // Check if run out of tokens
    public boolean Done() {
        return tokens.isEmpty();
    }

    // Check if the next token matches the expected type
    public Optional<Token> MatchAndRemove(Token.TokenTypes t) {
        if (Done()) {
            return Optional.empty();
        }

        Token nextToken = tokens.getFirst();    // Look at the next token without removing it yet

        // Check if the token type matches
        if (nextToken.Type == t) {
            // It matches - remove it from the list and return it
            tokens.removeFirst();
            return Optional.of(nextToken);
        } else {
            return Optional.empty();
        }
    }

    // Look ahead at tokens without removing them
    public Optional<Token> Peek (int i) {
        if (i <= 0 || i > tokens.size()) {
            return Optional.empty();
        }

        return Optional.of(tokens.get(i - 1));
    }
}
