# Custom Programming Language – Nusha

This repository contains the implementation of a **custom programming language named Nusha**, built using **Java**.  
The project demonstrates the core components of a simple interpreted language, including **lexical analysis, parsing, abstract syntax tree (AST) construction, and interpretation**.

This project was created to better understand how programming languages work internally by building one from scratch.

---

## Language Overview

- **Language Name:** Nusha  
- **Implementation Language:** Java  
- **Type:** Interpreted programming language  
- **Core Concepts:**  
  - Variables and variable references  
  - Expressions and operators  
  - Rules and definitions  
  - Abstract Syntax Tree (AST)  
  - Custom syntax error handling  

## Main Components

### 1. Lexer (Lexical Analysis)

- **Lexer.java**  
  Converts raw source code into a sequence of tokens such as identifiers, keywords, operators, and literals.

- **Token.java**  
  Represents individual tokens produced by the lexer.

- **TokenManager.java**  
  Manages token flow and provides controlled access to tokens for the parser.

---

### 2. Parser (Syntax Analysis)

- **Parser.java**  
  Uses tokens from the `TokenManager` to construct an **Abstract Syntax Tree (AST)** according to the grammar of the Nusha language.

- **TextManager.java**  
  Used by the parser to manage and access the input source text during parsing.

- **SyntaxErrorException.java**  
  Custom exception class used to report syntax errors in a clear and controlled way.

---

### 3. Abstract Syntax Tree (AST)

All AST-related classes are located inside the **AST/** directory.  
Each class represents a structural element of the Nusha language.

#### Expressions and Operations
- Expression.java
- Op.java

#### Variables
- Variable.java
- Variables.java
- VariableReference.java
- VRModifier.java

#### Rules and Definitions
- Rule.java
- Rules.java
- Definition.java
- Definitions.java
- Choices.java

#### Program Structure
- Entry.java
- NStruct.java
- Nusha.java

The AST is the core data structure used by the interpreter to execute programs.

---

### 4. Interpreter

- **Interpreter.java**  
  Traverses the AST and executes the program logic defined by the Nusha language rules.

---

## Execution Flow (High-Level)

1. `Lexer` converts source text into tokens
2. `Parser` builds an Abstract Syntax Tree (AST)
3. `Interpreter` walks the AST and executes the program

---

## Purpose of the Project

This project was developed to:
- Learn how programming languages are designed and implemented
- Gain hands-on experience with parsing and interpreters
- Apply Java to a systems-level software project