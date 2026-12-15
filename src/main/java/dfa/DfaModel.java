package dfa;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;


public class DfaModel {

    public record Transition(String state, String symbol, String nextState) {}

    public record EvalResult(
            boolean valid,
            boolean accepted,
            String trace,
            List<String> path,
            String message
    ) {}

    private final List<Transition> transitions = new ArrayList<>();
    private String initialState = "";
    private String finalStatesRaw = "";

    public List<Transition> getTransitions() {
        return transitions;
    }

    public String getInitialState() {
        return initialState;
    }

    public void setInitialState(String initialState) {
        this.initialState = initialState == null ? "" : initialState.trim();
    }

    public String getFinalStatesRaw() {
        return finalStatesRaw;
    }

    public void setFinalStatesRaw(String finalStatesRaw) {
        this.finalStatesRaw = finalStatesRaw == null ? "" : finalStatesRaw.trim();
    }

    public Set<String> getFinalStates() {
        Set<String> result = new LinkedHashSet<>();
        if (finalStatesRaw.isEmpty()) {
            return result;
        }
        for (String part : finalStatesRaw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public Set<String> getStates() {
        Set<String> states = new LinkedHashSet<>();
        for (Transition t : transitions) {
            if (!t.state().isEmpty()) {
                states.add(t.state());
            }
            if (!t.nextState().isEmpty()) {
                states.add(t.nextState());
            }
        }
        return states;
    }

    public Set<String> getAlphabet() {
        Set<String> alphabet = new LinkedHashSet<>();
        for (Transition t : transitions) {
            if (!t.symbol().isEmpty()) {
                alphabet.add(t.symbol());
            }
        }
        return alphabet;
    }


    public String validate(List<String[]> rawRows) {
        transitions.clear();

        for (int i = 0; i < rawRows.size(); i++) {
            String[] row = rawRows.get(i);
            String s = clean(row[0]);
            String sym = clean(row[1]);
            String next = clean(row[2]);

            if (s.isEmpty() && sym.isEmpty() && next.isEmpty()) {
                continue; // ignore blank rows
            }
            if (s.isEmpty() || sym.isEmpty() || next.isEmpty()) {
                return "Row " + (i + 1) + " is incomplete. Fill all three columns or clear the row.";
            }
            if (sym.length() != 1) {
                return "Row " + (i + 1) + ": input symbol '" + sym + "' must be a single character.";
            }
            transitions.add(new Transition(s, sym, next));
        }

        if (transitions.isEmpty()) {
            return "Transition table is empty.";
        }

        Set<String> states = getStates();
        Set<String> alphabet = getAlphabet();

        // Check determinism and completeness
        Set<String> seenPairs = new LinkedHashSet<>();
        for (Transition t : transitions) {
            String key = t.state() + "\0" + t.symbol();
            if (!seenPairs.add(key)) {
                return "Not a DFA: duplicate transition for state '" + t.state()
                        + "' on symbol '" + t.symbol() + "'.";
            }
        }

        for (String state : states) {
            for (String sym : alphabet) {
                if (!seenPairs.contains(state + "\0" + sym)) {
                    return "Not a complete DFA: missing transition from state '" + state
                            + "' on symbol '" + sym + "'.";
                }
            }
        }

        if (initialState.isEmpty()) {
            return "Initial state is required.";
        }
        if (initialState.contains(",")) {
            return "A DFA can only have one initial state.";
        }
        if (!states.contains(initialState)) {
            return "Initial state '" + initialState + "' is not in the transition table.";
        }

        Set<String> finals = getFinalStates();
        if (finals.isEmpty()) {
            return "At least one final state is required.";
        }
        for (String fs : finals) {
            if (!states.contains(fs)) {
                return "Final state '" + fs + "' is not in the transition table.";
            }
        }

        return null;
    }

    public String nextState(String currentState, String symbol) {
        for (Transition t : transitions) {
            if (t.state().equals(currentState) && t.symbol().equals(symbol)) {
                return t.nextState();
            }
        }
        return null;
    }

    public EvalResult evaluate(String input) {
        String text = input == null ? "" : input;
        Set<String> alphabet = getAlphabet();
        Set<String> finals = getFinalStates();
        List<String> path = new ArrayList<>();
        path.add(initialState);

        if (text.isEmpty()) {
            boolean accepted = finals.contains(initialState);
            String trace = initialState + " (empty input)\n"
                    + initialState + (accepted ? " is final ==> ε is Accepted" : " is not final ==> ε is Rejected");
            return new EvalResult(true, accepted, trace, path,
                    accepted ? "Accepted (empty input)" : "Rejected (empty input)");
        }

        // Verify all characters belong to the alphabet
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            if (!alphabet.contains(ch)) {
                return new EvalResult(false, false, "", path,
                        "Input symbol '" + ch + "' is not in the DFA alphabet " + alphabet + ".");
            }
        }

        StringBuilder trace = new StringBuilder(initialState);
        String current = initialState;

        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            String next = nextState(current, ch);
            if (next == null) {
                return new EvalResult(false, false, trace.toString(), path,
                        "No transition found from '" + current + "' on '" + ch + "'.");
            }
            trace.append(" --").append(ch).append("--> ").append(next);
            current = next;
            path.add(current);
        }

        boolean accepted = finals.contains(current);
        trace.append("\n")
                .append(current)
                .append(accepted ? " is final ==> \"" : " is not final ==> \"")
                .append(text)
                .append(accepted ? "\" is Accepted" : "\" is Rejected");

        return new EvalResult(true, accepted, trace.toString(), path,
                accepted ? "Accepted" : "Rejected");
    }

    /**
     * Loads a DFA from the original .ser format.
     */
    public List<String[]> loadFromSer(File file) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))) {
            Object[][] table = (Object[][]) in.readObject();
            in.readObject(); // spacer
            String init = (String) in.readObject();
            in.readObject(); // spacer
            String fin = (String) in.readObject();

            setInitialState(init);
            setFinalStatesRaw(fin);

            List<String[]> rows = new ArrayList<>();
            transitions.clear();
            for (Object[] row : table) {
                String s = row.length > 0 ? clean(row[0]) : "";
                String sym = row.length > 1 ? clean(row[1]) : "";
                String next = row.length > 2 ? clean(row[2]) : "";
                if (!s.isEmpty() || !sym.isEmpty() || !next.isEmpty()) {
                    rows.add(new String[]{s, sym, next});
                    if (!s.isEmpty() && !sym.isEmpty() && !next.isEmpty()) {
                        transitions.add(new Transition(s, sym, next));
                    }
                }
            }
            return rows;
        }
    }

    /**
     * Saves the DFA in the original .ser format so existing files remain compatible.
     */
    public void saveToSer(File file, List<String[]> rawRows) throws IOException {
        List<String[]> nonEmpty = new ArrayList<>();
        for (String[] row : rawRows) {
            String s = clean(row[0]);
            String sym = clean(row[1]);
            String next = clean(row[2]);
            if (!s.isEmpty() || !sym.isEmpty() || !next.isEmpty()) {
                nonEmpty.add(new String[]{s, sym, next});
            }
        }

        Object[][] table = new Object[nonEmpty.size()][3];
        for (int i = 0; i < nonEmpty.size(); i++) {
            table[i][0] = nonEmpty.get(i)[0];
            table[i][1] = nonEmpty.get(i)[1];
            table[i][2] = nonEmpty.get(i)[2];
        }

        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file))) {
            out.writeObject(table);
            out.writeObject(" ");
            out.writeObject(initialState);
            out.writeObject(" ");
            out.writeObject(finalStatesRaw);
        }
    }

    private static String clean(Object val) {
        return val == null ? "" : val.toString().trim();
    }
}
