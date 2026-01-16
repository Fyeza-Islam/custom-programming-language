public class TextManager {
    private final String text;  // The input text
    private int position;   // Current position in the text

    // Constructor
    public TextManager(String text) {
        this.text = text;
        this.position = 0;
    }

    // Method ot check if reached the end of the text
    public boolean isAtEnd() {
        return position >= text.length();
    }

    // Method to look at the current character without moving forward
    public char peekCharacter() {
        return text.charAt(position);
    }

    // Method to look ahead by a certain distance without moving forward
    public char peekCharacter(int distance) {
        return text.charAt(position + distance);
    }

    // Returns the current character and moves the position forward by one
    public char getCharacter() {
        return text.charAt(position++);
    }
}
