# DFA Simulator

Desktop app to interact with **Deterministic Finite Automata (DFA)**

<p align="center">
  <img src="Screenshot.png" alt="drawing" width="700"/>
</p>

---

## Background

A **Deterministic Finite Automaton** is defined as a 5-tuple:

$$M = (Q, \Sigma, \delta, q_0, F)$$

where:
- $Q$ is a finite set of **states**
- $\Sigma$ is a finite **input alphabet**
- $\delta : Q \times \Sigma \to Q$ is the **transition function** (total and deterministic)
- $q_0 \in Q$ is the **initial state**
- $F \subseteq Q$ is the set of **accepting states**

Given an input string $w \in \Sigma^*$, the extended transition function $\hat{\delta}$ is defined recursively as:

$$\hat{\delta}(q, \varepsilon) = q, \qquad \hat{\delta}(q, wa) = \delta(\hat{\delta}(q, w), a)$$

The automaton **accepts** $w$ if and only if $\hat{\delta}(q_0, w) \in F$. The set of all strings accepted by $M$ is its **regular language**:

$$L(M) = \{ w \in \Sigma^* \mid \hat{\delta}(q_0, w) \in F \}$$

---

## What You Can Do

- Enter transitions `(state, symbol, next state)` in a table, specify the initial state $q_0$, and list one or more comma-separated accepting states $F$.
- Automatically verifies that every state in $Q$ has a unique, well-defined transition for every symbol in $\Sigma$, that $q_0 \in Q$, and that $F \subseteq Q$.
- Watch the state graph update live as you edit.
- Test any string to inspect the full step-by-step derivation and see the final reached state highlighted on the diagram.
- Explore Regular Languages (`examples/`):
  - `evenas.ser` — $\{ w \in \{a\}^* \mid |w|_a \text{ is even} \}$
  - `evenasoddbs.ser` — $\{ w \in \{a, b\}^* \mid |w|_a \text{ is even and } |w|_b \text{ is odd} \}$
  - `notcontainigba.ser` — $\{ w \in \{a, b\}^* \mid w \text{ does not contain } \text{"ba"} \}$
  - `prefixba.ser` — $\{ w \in \{a, b\}^* \mid w \text{ starts with } \text{"ba"} \}$
- Persist custom DFA definitions to `.ser` files and reload them later.

---

## How to Run

**JDK:**
```powershell
javac -cp lib\flatlaf-3.5.4.jar -d out src\main\java\dfa\*.java
java -cp "out;lib\flatlaf-3.5.4.jar" dfa.DfaFrame
```

**Maven:**
```bash
mvn compile exec:java "-Dexec.mainClass=dfa.DfaFrame"
```
