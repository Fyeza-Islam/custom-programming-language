import AST.*;
import java.util.*;

public class Interpreter {
    // Data structures

    // Stores all definitions: name → array of options
    private HashMap<String, String[]> definitions = new HashMap<>();

    // Stores variable names → array of variable instances
    private HashMap<String, VariableInstance[]> globalVariables = new HashMap<>();

    // Stores structure names → array of struct instances
    private HashMap<String, StructInstance[]> globalStructures = new HashMap<>();

    // Builds uniqueness relationships
    private HashMap<String, List<VariableInstance>> variableInstancesByDefinition = new HashMap<>();

    // Rule processing fields
    private List<VariableInstance> allVariables = new ArrayList<>();
    private Rules programRules;

    public void Interpret(Nusha tree) throws Exception {
        loadDefinitions(tree.definitions);      // Load definitions from AST
        createVariables(tree.variables);        // Create variable instances from AST
        buildUniquenessRelationships();         // Build uniqueness relationships
        setInitialValues();                     // Set initial values

        // Process rules and find solutions
        if (tree.rules != null) {
            solveWithRules(tree.rules);   // Solve using backtracking
        } else {
            printAllVariables();    // Print data
        }
    }

    // Main solving method with backtracking
    private void solveWithRules(Rules rules) throws Exception {
        this.programRules = rules;
        collectAllVariables();

        if (solveWithBacktracking(0)) {
            System.out.println("SUCCESS:");
            printAllVariables();
        } else {
            System.out.println("NO SOLUTION FOUND");
        }
    }

    // Create a list of all variables
    private void collectAllVariables() {
        allVariables.clear();

        // Add simple variables
        for (VariableInstance[] varArray : globalVariables.values()) {
            for (VariableInstance vi : varArray) {
                allVariables.add(vi);
            }
        }

        // Add structure variables
        for (StructInstance[] structArray : globalStructures.values()) {
            for (StructInstance struct : structArray) {
                for (VariableInstance vi : struct.fields.values()) {
                    allVariables.add(vi);
                }
            }
        }
    }

    // Backtracking
    private boolean solveWithBacktracking(int depth) {
        // If we've assigned all variables, check if solution is valid
        if (depth >= allVariables.size()) {
            return checkUniqueness() && checkAllRules();
        }

        VariableInstance currentVar = allVariables.get(depth);
        String[] options = definitions.get(currentVar.definition);

        if (options == null || options.length == 0) {
            // No options for this variable, move to next
            return solveWithBacktracking(depth + 1);
        }

        // Try each possible value for this variable
        for (int i = 0; i < options.length; i++) {
            currentVar.currentValue = i;

            // Check constraints
            if (isConsistent(currentVar)) {
                if (solveWithBacktracking(depth + 1)) {
                    return true; // Solution found
                }
            }
        }

        // Reset variable if no solution found
        currentVar.currentValue = -1;
        return false;
    }

    // Check if current assignment is consistent
    private boolean isConsistent(VariableInstance currentVar) {
        // Check uniqueness constraints for this variable
        if (currentVar.isUnique && currentVar.currentValue != -1) {
            for (VariableInstance other : currentVar.uniqueWith) {
                if (other.currentValue != -1 && other.currentValue == currentVar.currentValue) {
                    return false;
                }
            }
        }
        return true;
    }

    // Check uniqueness constraints for all variables
    private boolean checkUniqueness() {
        for (VariableInstance vi : allVariables) {
            if (vi.isUnique && !vi.isValidValue(vi.currentValue)) {
                return false;
            }
        }
        return true;
    }

    // Check all rules
    private boolean checkAllRules() {
        for (Rule rule : programRules.rule) {
            if (!runRule(rule)) {
                return false;
            }
        }
        return true;
    }

    // Process a single rule
    private boolean runRule(Rule rule) {
        // Simple rule: just an expression
        if (rule.thens.isEmpty()) {
            return evaluateExpression(rule.expression);
        }
        // Complex rule: if-then
        else {
            return processIfThenRule(rule);
        }
    }

    // Process if-then rule
    private boolean processIfThenRule(Rule rule) {
        // Find all structure instances that match the IF condition
        List<StructInstance> matchingStructs = findMatchingStructs(rule.expression);

        // For each matching struct, check the THEN clauses
        for (StructInstance struct : matchingStructs) {
            if (!checkThenClauses(rule.thens, struct)) {
                return false;
            }
        }

        return true;
    }

    // Find structures that match the IF condition
    private List<StructInstance> findMatchingStructs(Expression condition) {
        List<StructInstance> matches = new ArrayList<>();

        // Extract the base structure name from the left side
        String structName = condition.left.variableName;
        StructInstance[] structArray = globalStructures.get(structName);

        if (structArray == null) return matches;

        // Test each structure instance against the condition
        for (int index = 0; index < structArray.length; index++) {
            if (testStructAgainstCondition(structArray[index], condition, index)) {
                matches.add(structArray[index]);
            }
        }

        return matches;
    }

    // Test if a specific struct instance satisfies the condition
    private boolean testStructAgainstCondition(StructInstance struct, Expression condition, int structIndex) {
        // Create a context-specific variable reference for this struct instance
        VariableReference contextVarRef = createContextVariableReference(condition.left, structIndex);

        // Create a temporary expression with the context-specific reference
        Expression contextExpression = new Expression();
        contextExpression.left = contextVarRef;
        contextExpression.op = condition.op;
        contextExpression.right = condition.right;

        // Evaluate the expression in this context
        return evaluateExpression(contextExpression);
    }

    // Create a context-specific variable reference for a struct instance
    private VariableReference createContextVariableReference(VariableReference original, int targetIndex) {
        VariableReference contextRef = new VariableReference();
        contextRef.variableName = original.variableName;

        // If the original has no modifiers, add index modifier
        if (!original.vrmodifier.isPresent()) {
            VRModifier indexModifier = new VRModifier();
            indexModifier.dot = false;
            indexModifier.size = String.valueOf(targetIndex);
            indexModifier.part = Optional.empty();
            indexModifier.vrmodifier = Optional.empty();
            contextRef.vrmodifier = Optional.of(indexModifier);
        } else {
            // Insert index modifier at the beginning of the chain
            VRModifier originalModifier = original.vrmodifier.get();
            VRModifier indexModifier = new VRModifier();
            indexModifier.dot = false;
            indexModifier.size = String.valueOf(targetIndex);
            indexModifier.part = Optional.empty();
            indexModifier.vrmodifier = Optional.of(originalModifier);
            contextRef.vrmodifier = Optional.of(indexModifier);
        }

        return contextRef;
    }

    // Check THEN clauses for a specific struct instance
    private boolean checkThenClauses(LinkedList<Expression> thens, StructInstance struct) {
        // Find the struct index
        int structIndex = findStructIndex(struct);
        if (structIndex == -1) return false;

        for (Expression thenExpr : thens) {
            // Create context-specific expression
            Expression contextExpression = new Expression();
            contextExpression.left = createContextVariableReference(thenExpr.left, structIndex);
            contextExpression.op = thenExpr.op;
            contextExpression.right = thenExpr.right;

            if (!evaluateExpression(contextExpression)) {
                return false;
            }
        }
        return true;
    }

    // Find the index of a struct instance in its array
    private int findStructIndex(StructInstance targetStruct) {
        for (Map.Entry<String, StructInstance[]> entry : globalStructures.entrySet()) {
            StructInstance[] structArray = entry.getValue();
            for (int i = 0; i < structArray.length; i++) {
                if (structArray[i] == targetStruct) {
                    return i;
                }
            }
        }
        return -1;
    }

    // Evaluate expression
    private boolean evaluateExpression(Expression expr) {
        if (expr == null) return true;

        VariableInstance leftVar = evaluateVariableReference(expr.left);
        if (leftVar == null || leftVar.currentValue == -1) {
            return false; // Variable not found or not assigned
        }

        // Handle case where right side is a literal value (not a variable reference)
        if (isLiteralValue(expr.right)) {
            return evaluateLiteralExpression(expr, leftVar);
        }

        VariableInstance rightVar = evaluateVariableReference(expr.right);
        if (rightVar == null || rightVar.currentValue == -1) {
            return false; // Variable not found or not assigned
        }

        // Compare the values based on the operator
        if (expr.op.type == Op.OpTypes.Equal) {
            return leftVar.currentValue == rightVar.currentValue;
        } else if (expr.op.type == Op.OpTypes.NotEqual) {
            return leftVar.currentValue != rightVar.currentValue;
        }

        return false;
    }

    // Check if a VariableReference is actually a literal value
    private boolean isLiteralValue(VariableReference varRef) {
        // If it has no modifiers and the name matches a definition option, it's a literal
        if (!varRef.vrmodifier.isPresent()) {
            // Check if this name exists in any definition as an option
            for (String[] options : definitions.values()) {
                for (String option : options) {
                    if (option.equals(varRef.variableName)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // Evaluate expression with literal value on right side
    private boolean evaluateLiteralExpression(Expression expr, VariableInstance leftVar) {
        String literalValue = expr.right.variableName;
        String[] options = definitions.get(leftVar.definition);

        if (options == null) return false;

        // Find the index of the literal value in the options
        int literalIndex = -1;
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(literalValue)) {
                literalIndex = i;
                break;
            }
        }

        if (literalIndex == -1) return false; // Literal not found in options

        // Compare based on operator
        if (expr.op.type == Op.OpTypes.Equal) {
            return leftVar.currentValue == literalIndex;
        } else if (expr.op.type == Op.OpTypes.NotEqual) {
            return leftVar.currentValue != literalIndex;
        }

        return false;
    }

    // Evaluate variable reference
    private VariableInstance evaluateVariableReference(VariableReference varRef) {
        if (varRef == null) return null;

        String varName = varRef.variableName;

        // Check if it's a simple variable
        if (!varRef.vrmodifier.isPresent()) {
            VariableInstance[] varArray = globalVariables.get(varName);
            if (varArray != null && varArray.length > 0) {
                return varArray[0];
            }
            return null;
        }

        // Handle structure access with modifiers
        StructInstance[] structArray = globalStructures.get(varName);
        if (structArray == null) {
            // Maybe it's a simple variable array with index?
            VariableInstance[] varArray = globalVariables.get(varName);
            if (varArray != null) {
                return handleSimpleVariableArrayAccess(varArray, varRef.vrmodifier.get());
            }
            return null;
        }

        // Navigate through the VRModifier chain for structures
        VRModifier currentModifier = varRef.vrmodifier.get();
        Object currentObject = structArray;

        while (currentModifier != null) {
            if (currentModifier.dot) {
                // Field access
                if (currentModifier.part.isPresent()) {
                    String fieldName = currentModifier.part.get();
                    if (currentObject instanceof StructInstance) {
                        StructInstance struct = (StructInstance) currentObject;
                        currentObject = struct.fields.get(fieldName);
                        if (currentObject == null) return null;
                    } else {
                        return null;
                    }
                }
            } else {
                // Array access
                if (currentModifier.size != null) {
                    try {
                        int index = Integer.parseInt(currentModifier.size);
                        if (currentObject instanceof StructInstance[]) {
                            StructInstance[] array = (StructInstance[]) currentObject;
                            if (index >= 0 && index < array.length) {
                                currentObject = array[index];
                            } else {
                                return null; // Index out of bounds
                            }
                        } else if (currentObject instanceof VariableInstance[]) {
                            VariableInstance[] array = (VariableInstance[]) currentObject;
                            if (index >= 0 && index < array.length) {
                                currentObject = array[index];
                            } else {
                                return null; // Index out of bounds
                            }
                        } else {
                            return null; // Can't index non-array
                        }
                    } catch (NumberFormatException e) {
                        return null; // Invalid index
                    }
                }
            }

            // Move to next modifier in chain
            if (currentModifier.vrmodifier != null && currentModifier.vrmodifier.isPresent()) {
                currentModifier = currentModifier.vrmodifier.get();
            } else {
                currentModifier = null;
            }
        }

        return (VariableInstance) currentObject;
    }

    // Handle simple variable array access
    private VariableInstance handleSimpleVariableArrayAccess(VariableInstance[] varArray, VRModifier modifier) {
        if (!modifier.dot && modifier.size != null) {
            try {
                int index = Integer.parseInt(modifier.size);
                if (index >= 0 && index < varArray.length) {
                    // Check if there are more modifiers
                    if (modifier.vrmodifier != null && modifier.vrmodifier.isPresent()) {
                        return null; // Simple variables can't have field access
                    }
                    return varArray[index];
                }
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private void loadDefinitions(Definitions defs) {
        for (Definition def : defs.definition) {
            // Check if it's a choices definition
            if (def.choices != null && def.choices.isPresent()) {
                Choices c = def.choices.get();
                String[] options = c.choice.toArray(new String[0]);
                definitions.put(def.definitionName, options);
            }
            // Check if it's a structure definition
            else if (def.nstruct != null && def.nstruct.isPresent()) {
                NStruct struct = def.nstruct.get();
                String[] fieldInfo = new String[struct.entry.size()];
                int i = 0;
                for (Entry e : struct.entry) {
                    // Handle null unique field - default to false if null
                    boolean isUnique = (e.unique != null) ? e.unique : false;
                    // Store as "unique:type:name" or "type:name"
                    String uniqueFlag = isUnique ? "unique:" : "";
                    fieldInfo[i++] = uniqueFlag + e.type + ":" + e.name;
                }
                definitions.put(def.definitionName, fieldInfo);
            }
        }
    }

    private void createVariables(Variables vars) {
        // Create all variable instances and structures
        for (Variable v : vars.variable) {
            String varName = v.variableName;
            String type = v.type;
            int size = 1;

            // Parse size if present
            if (v.size != null && v.size.isPresent()) {
                size = Integer.parseInt(v.size.get());
            }

            // Check if this is a structure type or a simple definition type
            if (isStructureType(type)) {
                // Handle structure arrays
                StructInstance[] structArray = new StructInstance[size];
                for (int i = 0; i < size; i++) {
                    structArray[i] = buildStructInstance(type, varName + "[" + i + "]");
                }
                globalStructures.put(varName, structArray);
            }
            else {
                // Handle simple variable arrays
                VariableInstance[] varArray = new VariableInstance[size];
                for (int i = 0; i < size; i++) {
                    varArray[i] = new VariableInstance(type);
                    trackVariableInstance(type, varArray[i]);
                }
                globalVariables.put(varName, varArray);
            }
        }
    }

    private boolean isStructureType(String type) {
        String[] fields = definitions.get(type);
        return fields != null && fields.length > 0 && fields[0].contains(":");
    }

    private StructInstance buildStructInstance(String structName, String context) {
        StructInstance struct = new StructInstance();
        String[] fieldDefinitions = definitions.get(structName);

        if (fieldDefinitions != null) {
            for (String fieldDef : fieldDefinitions) {
                // Parse field definition
                String[] parts = fieldDef.split(":");
                boolean isUnique = parts[0].equals("unique");
                String fieldType = isUnique ? parts[1] : parts[0];
                String fieldName = isUnique ? parts[2] : parts[1];

                VariableInstance varInstance = new VariableInstance(fieldType);
                varInstance.isUnique = isUnique;
                varInstance.context = context + "." + fieldName;

                struct.addField(fieldName, varInstance);
                trackVariableInstance(fieldType, varInstance);
            }
        }
        return struct;
    }

    private void trackVariableInstance(String definition, VariableInstance varInstance) {
        variableInstancesByDefinition
                .computeIfAbsent(definition, k -> new ArrayList<>())
                .add(varInstance);
    }

    private void buildUniquenessRelationships() {
        // For each definition type, find all unique variables that need to be unique with each other
        for (String definition : variableInstancesByDefinition.keySet()) {
            List<VariableInstance> instances = variableInstancesByDefinition.get(definition);
            List<VariableInstance> uniqueInstances = new ArrayList<>();

            // Collect all unique variables for this definition
            for (VariableInstance vi : instances) {
                if (vi.isUnique) {
                    uniqueInstances.add(vi);
                }
            }

            // Set up bidirectional uniqueness relationships
            for (int i = 0; i < uniqueInstances.size(); i++) {
                VariableInstance current = uniqueInstances.get(i);
                for (int j = 0; j < uniqueInstances.size(); j++) {
                    if (i != j) {
                        current.addUniqueWith(uniqueInstances.get(j));
                    }
                }
            }
        }
    }

    private void setInitialValues() {
        // Start with all variables unassigned (-1)
        for (String varName : globalVariables.keySet()) {
            VariableInstance[] varArray = globalVariables.get(varName);
            for (VariableInstance vi : varArray) {
                vi.currentValue = -1;
            }
        }

        for (String structName : globalStructures.keySet()) {
            StructInstance[] structArray = globalStructures.get(structName);
            for (StructInstance struct : structArray) {
                for (VariableInstance vi : struct.fields.values()) {
                    vi.currentValue = -1;
                }
            }
        }
    }

    private void printAllVariables() {
        // Print simple variables
        for (String varName : globalVariables.keySet()) {
            VariableInstance[] varArray = globalVariables.get(varName);
            for (int i = 0; i < varArray.length; i++) {
                VariableInstance vi = varArray[i];
                String[] options = definitions.get(vi.definition);
                String value = (vi.currentValue >= 0 && options != null && vi.currentValue < options.length)
                        ? options[vi.currentValue] : "unassigned";
                System.out.println(varName + "[" + i + "] = " + value);
            }
        }

        // Print structures
        for (String structName : globalStructures.keySet()) {
            StructInstance[] structArray = globalStructures.get(structName);
            for (int i = 0; i < structArray.length; i++) {
                StructInstance struct = structArray[i];
                for (String fieldName : struct.fields.keySet()) {
                    VariableInstance vi = struct.fields.get(fieldName);
                    String[] options = definitions.get(vi.definition);
                    String value = (vi.currentValue >= 0 && options != null && vi.currentValue < options.length)
                            ? options[vi.currentValue] : "unassigned";
                    System.out.println(structName + "[" + i + "]." + fieldName + " = " + value);
                }
                if (i < structArray.length - 1) {
                    System.out.println();
                }
            }
        }
    }

    // Represents one variable instance
    private static class VariableInstance {
        String definition;
        int currentValue = -1;
        boolean isUnique = false;
        String context;
        List<VariableInstance> uniqueWith = new ArrayList<>();

        public VariableInstance(String definition) {
            this.definition = definition;
        }

        public void addUniqueWith(VariableInstance other) {
            if (!uniqueWith.contains(other)) {
                uniqueWith.add(other);
            }
        }

        // Method to check if value is valid with uniqueness constraints
        public boolean isValidValue(int value) {
            for (VariableInstance other : uniqueWith) {
                if (other.currentValue == value) {
                    return false;
                }
            }
            return true;
        }
    }

    // Represents one structure instance
    private static class StructInstance {
        HashMap<String, VariableInstance> fields = new HashMap<>();

        public void addField(String name, VariableInstance instance) {
            fields.put(name, instance);
        }
    }
}