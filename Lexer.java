import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class Lexer {
    private TextManager textManager;    // Read characters one by one from input text
    private List<Token> ListOfTokens;   // Store all the tokens
    private HashMap<String, Token.TokenTypes> keywords;     // Maps specific keywords to their token types
    private HashMap<String, Token.TokenTypes> punctuation;  // Maps punctuation or operators to their token types

    private int line = 1;               // Current line number
    private int column = 1;             // Current column number in the line
    private int indentLevel = 0;        // Current indentation level in spaces
    private int currentIndent = 0;      // Spaces counted at the start of the current line
    private boolean atLineStart = true; // True if at the beginning of a new line


    // Constructor
    public Lexer(String text) {
        this.textManager = new TextManager(text);   // Initialize TextManager with the input text
        this.keywords = new HashMap<>();            // Create a map to store keywords and their types
        this.punctuation = new HashMap<>();         // Create a map to store punctuations and their types

        // Add keywords to the token-types they represents
        keywords.put("unique", Token.TokenTypes.UNIQUE);
        keywords.put("var", Token.TokenTypes.VAR);

        // Add punctuations to the token-types they represents
        punctuation.put("=", Token.TokenTypes.EQUAL);
        punctuation.put("!=", Token.TokenTypes.NOTEQUAL);
        punctuation.put("{", Token.TokenTypes.LEFTCURLY);
        punctuation.put("}", Token.TokenTypes.RIGHTCURLY);
        punctuation.put("[", Token.TokenTypes.LEFTBRACE);
        punctuation.put("]", Token.TokenTypes.RIGHTBRACE);
        punctuation.put(",", Token.TokenTypes.COMMA);
        punctuation.put(":", Token.TokenTypes.COLON);
        punctuation.put(".", Token.TokenTypes.DOT);
        punctuation.put("=>", Token.TokenTypes.YIELDS);
    }

    // Method to scan the entire text and return a list of tokens
    public List<Token> Lex() {
        ListOfTokens = new ArrayList<>();

        while (!textManager.isAtEnd()) {
            char c = textManager.peekCharacter();   // Look at the next character without moving forward

            // If  at the start of a line and encounter spaces or tabs, count indentation
            if (atLineStart && (c == ' ' || c == '\t')) {
                trackWhitespace();
                continue; // Keep reading whitespace until non-whitespace is found
            }

            // If finished counting indentation, handle indent/dedent tokens
            if (atLineStart) {
                trackIndentation();
                atLineStart = false;
            }

            if (Character.isLetter(c)) {
                ListOfTokens.add(readWord());
            }
            else if (Character.isDigit(c) || (c == '.' && Character.isDigit(textManager.peekCharacter(1)))) {
                ListOfTokens.add(readNumber());
            }
            else if (c == '\n') {
                trackNewline();
            }
            else if (c == ' ' || c == '\t') {
                trackWhitespace();
            }
            else {
                ListOfTokens.add(readPunctuation());
            }
        }

        // At the end of the text, close any remaining indentation levels
        while (indentLevel > 0) {
            ListOfTokens.add(new Token(Token.TokenTypes.DEDENT, line, column));
            indentLevel -= 4; // assuming 4 spaces per level
        }

        // Ensure the file ends with at least one NEWLINE token
        if (ListOfTokens.isEmpty() || ListOfTokens.get(ListOfTokens.size() - 1).Type != Token.TokenTypes.NEWLINE) {
            ListOfTokens.add(new Token(Token.TokenTypes.NEWLINE, line, column));
        }

        // Add an extra NEWLINE token to mark the end
        ListOfTokens.add(new Token(Token.TokenTypes.NEWLINE, line, column));

        return ListOfTokens;    // Return the list of tokens found
    }

    // Method to read a full word (letters and digits) and returns the correct token
    private Token readWord() {
        StringBuilder wordBuilder = new StringBuilder();    // Build the word character by character
        Token token = null;
        int startCol = column;

        // Collect all letters/digits for the word
        while (!textManager.isAtEnd() && (Character.isLetterOrDigit(textManager.peekCharacter()))) {
            wordBuilder.append(textManager.getCharacter());
            column++;
        }

        String word = wordBuilder.toString();   // Convert the collected characters to a String

        // Check if the word is a keyword
        if (keywords.containsKey(word)) {
            token = new Token(keywords.get(word), line, startCol);
        } else {
            token = new Token(Token.TokenTypes.IDENTIFIER, line, startCol, word);
        }

        return token;   // Return the token for this word
    }
    // Method to read numbers and returns the correct token
    private Token readNumber() {
        StringBuilder numberBuilder = new StringBuilder();    // Build the word character by character
        Token token = null;
        int startCol = column;
        boolean hasDecimal = false;     // Track decimal point

        while (!textManager.isAtEnd()) {
            char c = textManager.peekCharacter();

            if (Character.isDigit(c)) {
                numberBuilder.append(textManager.getCharacter());  // Add digits to the number
                column++;
            }
            else if (c == '.' && !hasDecimal) {
                // Allow only one decimal point
                hasDecimal = true;
                numberBuilder.append(textManager.getCharacter());
                column++;
            }
            else {
                break;  // Stop when reach a non-number character
            }
        }

        String number = numberBuilder.toString();
        token = new Token(Token.TokenTypes.NUMBER, line, startCol, number);

        return token;
    }

    // Method to read punctuations and operators and returns the correct token
    private Token readPunctuation() {
        int startCol = column;

        char firstChar = textManager.getCharacter();    // Read the first character of the potential symbol
        column++;

        String symbol = "" + firstChar;     // Start building the symbol

        // Check if the next character forms a two-character symbol
        if (!textManager.isAtEnd()) {
            symbol += textManager.peekCharacter();

            if (punctuation.containsKey(symbol)) {
                textManager.getCharacter();
                column++;
                return new Token(punctuation.get(symbol), line, startCol);
            }
        }

        // If no two-character match, check for a single-character punctuation
        if (punctuation.containsKey(String.valueOf(firstChar))) {
            return new Token(punctuation.get(String.valueOf(firstChar)), line, startCol);
        }

        // If the symbol is unknown, treat it as a generic identifier-like token
        return new Token(Token.TokenTypes.IDENTIFIER, line, startCol, symbol);
    }

    // Method to handle change in indentation
    private void trackIndentation() {
        if (currentIndent > indentLevel) {
            // Increase indentation
            int levelsToAdd = (currentIndent - indentLevel) / 4;
            for (int i = 0; i < levelsToAdd; i++) {
                ListOfTokens.add(new Token(Token.TokenTypes.INDENT, line, column));
            }
            indentLevel = currentIndent;
        }
        else if (currentIndent < indentLevel) {
            // Decrease indentation
            int levelsToRemove = (indentLevel - currentIndent) / 4;
            for (int i = 0; i < levelsToRemove; i++) {
                ListOfTokens.add(new Token(Token.TokenTypes.DEDENT, line, column));
            }
            indentLevel = currentIndent;
        }
    }

    // Method to handle newline characters
    private void trackNewline() {
        textManager.getCharacter(); // Consume the newline
        ListOfTokens.add(new Token(Token.TokenTypes.NEWLINE, line, column));
        line++;
        column = 1;
        currentIndent = 0;  // Reset current indentation count
        atLineStart = true; // Now at the start of a new line
    }

    // Method to handle spaces and tabs
    private void trackWhitespace() {
        char c = textManager.getCharacter();

        if (c == ' ') {
            column++;
            if (atLineStart) {
                currentIndent++;
            }
        }
        else { // tab
            column += 4;    // Count a tab as 4 spaces
            if (atLineStart) {
                currentIndent += 4;
            }
        }
    }
}
