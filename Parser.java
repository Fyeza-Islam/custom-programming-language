import AST.*;
import java.util.Optional;
import java.util.LinkedList;

public class NushaFall2025Parser {
    private TokenManager tokenManager;

    // Constructor
    public NushaFall2025Parser() {
        // Empty constructor
    }

    public Optional<Nusha> Nusha(LinkedList<Token> tokens) throws SyntaxErrorException {
        // Check for empty input
        if (tokens.isEmpty()) {
            return Optional.empty();
        }

        this.tokenManager = new TokenManager(tokens);
        Nusha program = new Nusha();    // Create the root AST node for the Nusha program

        // Parse all three sections of the program
        program.definitions = parseDefinitions();
        program.variables = parseVariables();
        program.rules = parseRules();

        // Consume all remaining tokens
        while (!tokenManager.Done()) {
            tokenManager.MatchAndRemove(tokenManager.Peek(1).get().Type);
        }

        return Optional.of(program);
    }

    // Consume newline tokens
    private void RequireNewLine() throws SyntaxErrorException {
        while (tokenManager.MatchAndRemove(Token.TokenTypes.NEWLINE).isPresent()) {
            // Keep consuming newlines
        }
    }

    // EBNF: Definitions = Definition*
    // Parses zero or more definitions
    private Definitions parseDefinitions() throws SyntaxErrorException {
        Definitions definitions = new Definitions();
        RequireNewLine();   // Consume any initial newlines

        while (true) {
            Optional<Definition> definition = parseDefinition();
            if (definition.isPresent()) {
                definitions.definition.add(definition.get());
                RequireNewLine();
            } else {
                break;
            }
        }

        return definitions;
    }

    // EBNF: Definition = IDENTIFIER "=" (Choices | Struct) NEWLINE
    // Parses a single definition which can be either Choices or Struct
    private Optional<Definition> parseDefinition() throws SyntaxErrorException {
        // Check for identifier (definition name)
        Optional<Token> nameToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (nameToken.isEmpty()) {
            return Optional.empty();
        }

        // Require equals sign
        if (tokenManager.MatchAndRemove(Token.TokenTypes.EQUAL).isEmpty()) {
            throw new SyntaxErrorException("Expected '=' after definition name",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        Definition definition = new Definition();
        definition.definitionName = nameToken.get().Value.get();

        // Try to parse as Choices first
        Optional<Choices> choices = parseChoices();
        if (choices.isPresent()) {
            definition.choices = choices;
            definition.nstruct = Optional.empty();
        } else {
            // Try to parse as Struct if Choices failed
            Optional<NStruct> nstruct = parseStruct();
            if (nstruct.isPresent()) {
                definition.nstruct = nstruct;
                definition.choices = Optional.empty();
            } else {
                throw new SyntaxErrorException("Expected choices or struct after '='",
                        tokenManager.getLine(), tokenManager.getColumn());
            }
        }

        // Require newline after definition
        RequireNewLine();
        return Optional.of(definition);
    }

    // EBNF: Choices = "{" IDENTIFIER ( "," IDENTIFIER )* "}"
    // Parses a set of choices enclosed in curly braces
    private Optional<Choices> parseChoices() {
        // Check for opening curly brace
        if (tokenManager.MatchAndRemove(Token.TokenTypes.LEFTCURLY).isEmpty()) {
            return Optional.empty();
        }

        Choices choices = new Choices();

        // Parse first identifier
        Optional<Token> firstChoice = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (firstChoice.isEmpty()) {
            return Optional.empty();
        }
        choices.choice.add(firstChoice.get().Value.get());

        // Parse additional identifiers separated by commas
        while (tokenManager.MatchAndRemove(Token.TokenTypes.COMMA).isPresent()) {
            Optional<Token> nextChoice = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
            if (nextChoice.isPresent()) {
                choices.choice.add(nextChoice.get().Value.get());
            } else {
                break;
            }
        }

        // Require closing curly brace
        if (tokenManager.MatchAndRemove(Token.TokenTypes.RIGHTCURLY).isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(choices);
    }

    // EBNF: Struct = "[" Entry ( "," Entry )* "]"
    // Parses a structure enclosed in square brackets
    private Optional<NStruct> parseStruct() throws SyntaxErrorException {
        // Check for opening square bracket
        if (tokenManager.MatchAndRemove(Token.TokenTypes.LEFTBRACE).isEmpty()) {
            return Optional.empty();
        }

        NStruct nstruct = new NStruct();

        // Parse first entry
        Optional<Entry> firstEntry = parseEntry();
        if (firstEntry.isEmpty()) {
            return Optional.empty();
        }
        nstruct.entry.add(firstEntry.get());

        // Parse additional entries separated by commas
        while (tokenManager.MatchAndRemove(Token.TokenTypes.COMMA).isPresent()) {
            Optional<Entry> nextEntry = parseEntry();
            if (nextEntry.isPresent()) {
                nstruct.entry.add(nextEntry.get());
            } else {
                break;
            }
        }

        // Require closing square bracket
        if (tokenManager.MatchAndRemove(Token.TokenTypes.RIGHTBRACE).isEmpty()) {
            throw new SyntaxErrorException("Expected ']' to close struct",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        return Optional.of(nstruct);
    }

    // EBNF: Entry = "unique"? IDENTIFIER IDENTIFIER
    // Parses a single entry in a structure
    private Optional<Entry> parseEntry() throws SyntaxErrorException {
        // Check for optional UNIQUE keyword
        boolean isUnique = tokenManager.MatchAndRemove(Token.TokenTypes.UNIQUE).isPresent();

        // Get type (first identifier)
        Optional<Token> typeToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (typeToken.isEmpty()) {
            return Optional.empty();
        }

        // Get name (second identifier)
        Optional<Token> nameToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (nameToken.isEmpty()) {
            throw new SyntaxErrorException("Expected identifier for entry name",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        Entry entry = new Entry();
        entry.unique = isUnique;
        entry.type = typeToken.get().Value.get();
        entry.name = nameToken.get().Value.get();

        return Optional.of(entry);
    }

    // EBNF: Variables = Variable*
    // Parses zero or more variable declarations
    private Variables parseVariables() throws SyntaxErrorException {
        Variables variables = new Variables();
        RequireNewLine();   // Consume any initial newlines before the first variable

        while (true) {
            Optional<Variable> variable = parseVariable();
            if (variable.isPresent()) {
                variables.variable.add(variable.get());
                RequireNewLine();   // Consume any newlines after the variable declaration
            } else {
                break;
            }
        }

        return variables;
    }

    // EBNF: Variable = "var" IDENTIFIER ":" IDENTIFIER ( "[" NUMBER "]")? NEWLINE
    // Parses a single variable declaration with optional array size
    private Optional<Variable> parseVariable() throws SyntaxErrorException {
        // Check for "var" keyword
        if (tokenManager.MatchAndRemove(Token.TokenTypes.VAR).isEmpty()) {
            return Optional.empty(); // Not a variable declaration
        }

        // Parse variable name (must be an IDENTIFIER)
        Optional<Token> nameToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (nameToken.isEmpty()) {
            throw new SyntaxErrorException("Expected identifier after 'var'",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        // Require colon
        if (tokenManager.MatchAndRemove(Token.TokenTypes.COLON).isEmpty()) {
            throw new SyntaxErrorException("Expected ':' after variable name",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        // Parse type name (must be an IDENTIFIER)
        Optional<Token> typeToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (typeToken.isEmpty()) {
            throw new SyntaxErrorException("Expected type after ':'",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        Variable variable = new Variable();
        variable.variableName = nameToken.get().Value.get();
        variable.type = typeToken.get().Value.get();

        // Check for optional array size specification
        if (tokenManager.MatchAndRemove(Token.TokenTypes.LEFTBRACE).isPresent()) {
            Optional<Token> sizeToken = tokenManager.MatchAndRemove(Token.TokenTypes.NUMBER);
            if (sizeToken.isPresent()) {
                variable.size = Optional.of(sizeToken.get().Value.get());
            } else {
                throw new SyntaxErrorException("Expected number for array size",
                        tokenManager.getLine(), tokenManager.getColumn());
            }

            // Require closing bracket ']'
            if (tokenManager.MatchAndRemove(Token.TokenTypes.RIGHTBRACE).isEmpty()) {
                throw new SyntaxErrorException("Expected ']' to close array size",
                        tokenManager.getLine(), tokenManager.getColumn());
            }
        } else {
            variable.size = Optional.empty();
        }

        RequireNewLine();   // Require newline after variable declaration
        return Optional.of(variable);
    }

    // EBNF: Rules = Rule*
    // Parses zero or more rules
    private Rules parseRules() throws SyntaxErrorException {
        Rules rules = new Rules();
        RequireNewLine();   // Consume any initial newlines

        while (true) {
            Optional<Rule> rule = parseRule();
            if (rule.isPresent()) {
                rules.rule.add(rule.get());
                RequireNewLine();   // Consume any newlines between rules
            } else {
                break;
            }
        }

        return rules;
    }

    // EBNF: Rule = Expression ("=>" NEWLINE INDENT Expression* DEDENT)?
    // Parses a single rule with optional block of expressions
    private Optional<Rule> parseRule() throws SyntaxErrorException {
        // Parse the main expression
        Optional<Expression> expression = parseExpression();
        if (expression.isEmpty()) {
            return Optional.empty();
        }

        Rule rule = new Rule();
        rule.expression = expression.get();

        // Check for optional "=>" part
        if (tokenManager.MatchAndRemove(Token.TokenTypes.YIELDS).isPresent()) {
            RequireNewLine();

            // Require indent
            if (tokenManager.MatchAndRemove(Token.TokenTypes.INDENT).isEmpty()) {
                throw new SyntaxErrorException("Expected indent after '=>'",
                        tokenManager.getLine(), tokenManager.getColumn());
            }

            // Parse zero or more expressions in the block
            while (true) {
                RequireNewLine();   // Consume any leading newlines

                // Check if reached the end of the block (DEDENT)
                if (tokenManager.Peek(1).isPresent() && tokenManager.Peek(1).get().Type == Token.TokenTypes.DEDENT) {
                    break;
                }

                // Try to parse an expression
                Optional<Expression> thenExpr = parseExpression();
                if (thenExpr.isPresent()) {
                    rule.thens.add(thenExpr.get());
                } else {
                    if (tokenManager.Peek(1).isPresent() &&
                            tokenManager.Peek(1).get().Type == Token.TokenTypes.NEWLINE) {
                    } else if (tokenManager.Peek(1).isPresent() &&
                            tokenManager.Peek(1).get().Type == Token.TokenTypes.DEDENT) {
                        break;
                    } else {
                        throw new SyntaxErrorException("Expected expression or end of block",
                                tokenManager.getLine(), tokenManager.getColumn());
                    }
                }
            }

            // Require dedent
            if (tokenManager.MatchAndRemove(Token.TokenTypes.DEDENT).isEmpty()) {
                throw new SyntaxErrorException("Expected dedent to close rule block",
                        tokenManager.getLine(), tokenManager.getColumn());
            }
        }
        else if (tokenManager.Peek(1).isPresent() &&
                tokenManager.Peek(1).get().Type == Token.TokenTypes.INDENT) {
        }

        return Optional.of(rule);
    }

    // EBNF: Expression = VariableReference Op VariableReference
    // Parses a complete expression with left side, operator, and right side
    private Optional<Expression> parseExpression() throws SyntaxErrorException {
        // Parse left side
        Optional<VariableReference> left = parseVariableReference();
        if (left.isEmpty()) {
            return Optional.empty();
        }

        // Parse operator
        Optional<Op> op = parseOp();
        if (op.isEmpty()) {
            throw new SyntaxErrorException("Expected operator in expression",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        // Parse right side
        Optional<VariableReference> right = parseVariableReference();
        if (right.isEmpty()) {
            throw new SyntaxErrorException("Expected right side in expression",
                    tokenManager.getLine(), tokenManager.getColumn());
        }

        Expression expression = new Expression();
        expression.left = left.get();
        expression.op = op.get();
        expression.right = right.get();

        return Optional.of(expression);
    }

    // EBNF: VariableReference = IDENTIFIER VRModifier?
    // Parses a variable reference with optional modifiers
    private Optional<VariableReference> parseVariableReference() throws SyntaxErrorException {
        // Get variable name
        Optional<Token> nameToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
        if (nameToken.isEmpty()) {
            return Optional.empty();
        }

        VariableReference vr = new VariableReference();
        vr.variableName = nameToken.get().Value.get();

        // Check for optional modifier
        Optional<VRModifier> modifier = parseVRModifier();
        vr.vrmodifier = modifier;

        return Optional.of(vr);
    }

    // EBNF: VRModifier = "." IDENTIFIER VRModifier? | ( "[" NUMBER "]") VRModifier?
    // Parses variable reference modifiers
    private Optional<VRModifier> parseVRModifier() throws SyntaxErrorException {
        if (tokenManager.Peek(1).isEmpty()) {
            return Optional.empty();
        }

        Token nextToken = tokenManager.Peek(1).get();

        // Check for dot modifier
        if (nextToken.Type == Token.TokenTypes.DOT) {
            tokenManager.MatchAndRemove(Token.TokenTypes.DOT); // Consume the dot

            Optional<Token> partToken = tokenManager.MatchAndRemove(Token.TokenTypes.IDENTIFIER);
            if (partToken.isEmpty()) {
                throw new SyntaxErrorException("Expected identifier after '.'",
                        tokenManager.getLine(), tokenManager.getColumn());
            }

            VRModifier modifier = new VRModifier();
            modifier.dot = true;
            modifier.part = Optional.of(partToken.get().Value.get());
            modifier.size = "";

            // Check for chained modifiers recursively
            Optional<VRModifier> nextModifier = parseVRModifier();
            modifier.vrmodifier = nextModifier;

            return Optional.of(modifier);
        }
        // Check for brace modifier
        else if (nextToken.Type == Token.TokenTypes.LEFTBRACE) {
            tokenManager.MatchAndRemove(Token.TokenTypes.LEFTBRACE); // Consume the [

            Optional<Token> sizeToken = tokenManager.MatchAndRemove(Token.TokenTypes.NUMBER);
            if (sizeToken.isEmpty()) {
                throw new SyntaxErrorException("Expected number after '['",
                        tokenManager.getLine(), tokenManager.getColumn());
            }

            if (tokenManager.MatchAndRemove(Token.TokenTypes.RIGHTBRACE).isEmpty()) {
                throw new SyntaxErrorException("Expected ']'",
                        tokenManager.getLine(), tokenManager.getColumn());
            }

            VRModifier modifier = new VRModifier();
            modifier.dot = false;
            modifier.part = Optional.empty();
            modifier.size = sizeToken.get().Value.get();

            // Check for chained modifiers recursively
            Optional<VRModifier> nextModifier = parseVRModifier();
            modifier.vrmodifier = nextModifier;

            return Optional.of(modifier);
        }
        else {
            return Optional.empty();
        }
    }

    // EBNF: Op = "=" | "!="
    // Parses an operator
    private Optional<Op> parseOp() {
        Op op = new Op();

        if (tokenManager.MatchAndRemove(Token.TokenTypes.EQUAL).isPresent()) {
            op.type = Op.OpTypes.Equal;
            return Optional.of(op);
        }

        if (tokenManager.MatchAndRemove(Token.TokenTypes.NOTEQUAL).isPresent()) {
            op.type = Op.OpTypes.NotEqual;
            return Optional.of(op);
        }

        return Optional.empty();
    }
}