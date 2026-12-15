package dfa;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

public class DfaFrame extends JFrame {

    private final DfaModel model = new DfaModel();
    private final DefaultTableModel tableModel;
    private final JTable transitionTable;
    private final JTextField initialStateField;
    private final JTextField finalStatesField;
    private final JTextField inputField;
    private final JTextArea outputArea;
    private final JLabel statusBadge;
    private final JLabel fileLabel;
    private final DfaGraphPanel graphPanel;

    private File currentFile;
    private boolean darkMode = true;
    private boolean updatingUi = false;

    public DfaFrame() {
        super("Deterministic Finite Automaton (DFA) Simulator");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(920, 580));
        setSize(1020, 640);
        setLocationRelativeTo(null);

        tableModel = new DefaultTableModel(new String[]{"State", "Input Symbol", "Next State"}, 0) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return String.class;
            }
        };
        transitionTable = new JTable(tableModel);
        transitionTable.setRowHeight(26);
        transitionTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

        initialStateField = new JTextField(12);
        initialStateField.putClientProperty("JTextField.placeholderText", "e.g. q0");

        finalStatesField = new JTextField(16);
        finalStatesField.putClientProperty("JTextField.placeholderText", "e.g. q1, q2");
        finalStatesField.setToolTipText("Separate multiple final states with commas");

        inputField = new JTextField(20);
        inputField.putClientProperty("JTextField.placeholderText", "Enter input string (empty for ε)");

        outputArea = new JTextArea(6, 36);
        outputArea.setEditable(false);
        outputArea.setLineWrap(true);
        outputArea.setWrapStyleWord(true);
        outputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));

        statusBadge = new JLabel("Ready");
        statusBadge.setFont(statusBadge.getFont().deriveFont(Font.BOLD, 12f));

        fileLabel = new JLabel("Unsaved DFA");
        fileLabel.setFont(fileLabel.getFont().deriveFont(Font.ITALIC, 12f));

        graphPanel = new DfaGraphPanel();

        setLayout(new BorderLayout(0, 8));
        add(buildToolbar(), BorderLayout.NORTH);
        add(buildMainContent(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        wireLiveGraphUpdates();
        resetToBlankDfa();
    }

    private JToolBar buildToolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        JButton newBtn = new JButton("New DFA");
        newBtn.addActionListener(e -> resetToBlankDfa());

        JButton loadBtn = new JButton("Load (.ser)");
        loadBtn.addActionListener(e -> onLoad());

        JButton saveBtn = new JButton("Save (.ser)");
        saveBtn.addActionListener(e -> onSave());

        bar.add(newBtn);
        bar.addSeparator(new Dimension(6, 0));
        bar.add(loadBtn);
        bar.addSeparator(new Dimension(6, 0));
        bar.add(saveBtn);

        File[] examples = findExampleFiles();
        if (examples.length > 0) {
            bar.addSeparator(new Dimension(16, 0));
            bar.add(new JLabel("Examples: "));
            JComboBox<String> exampleBox = new JComboBox<>();
            exampleBox.addItem("Select example...");
            for (File f : examples) {
                exampleBox.addItem(f.getName());
            }
            exampleBox.setMaximumSize(new Dimension(200, 30));
            exampleBox.addActionListener(e -> {
                int idx = exampleBox.getSelectedIndex();
                if (idx > 0) {
                    loadDfaFile(examples[idx - 1]);
                }
            });
            bar.add(exampleBox);
        }

        bar.add(javax.swing.Box.createHorizontalGlue());

        JButton themeBtn = new JButton("Light Mode");
        themeBtn.addActionListener(e -> {
            darkMode = !darkMode;
            toggleTheme();
            themeBtn.setText(darkMode ? "Light Mode" : "Dark Mode");
        });
        bar.add(themeBtn);

        return bar;
    }

    private JSplitPane buildMainContent() {
        // Left: Transition Table
        JPanel leftPanel = new JPanel(new BorderLayout(0, 8));
        leftPanel.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 6));

        JLabel tableTitle = new JLabel("Transition Function δ(state, symbol) → next");
        tableTitle.setFont(tableTitle.getFont().deriveFont(Font.BOLD, 13f));
        leftPanel.add(tableTitle, BorderLayout.NORTH);
        leftPanel.add(new JScrollPane(transitionTable), BorderLayout.CENTER);

        JPanel tableActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton addRowBtn = new JButton("+ Add Row");
        addRowBtn.addActionListener(e -> tableModel.addRow(new String[]{"", "", ""}));
        JButton removeRowBtn = new JButton("Remove Selected");
        removeRowBtn.addActionListener(e -> {
            int row = transitionTable.getSelectedRow();
            if (row >= 0) {
                tableModel.removeRow(row);
                refreshGraphPreview(null, null);
            }
        });
        tableActions.add(addRowBtn);
        tableActions.add(removeRowBtn);
        leftPanel.add(tableActions, BorderLayout.SOUTH);

        // Right: Configuration + Live State Diagram + Trace Output
        JPanel rightPanel = new JPanel(new BorderLayout(0, 10));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 12));

        rightPanel.add(buildControlsPanel(), BorderLayout.NORTH);

        JPanel diagramWrapper = new JPanel(new BorderLayout());
        diagramWrapper.setBorder(BorderFactory.createTitledBorder("State Diagram"));
        diagramWrapper.add(graphPanel, BorderLayout.CENTER);

        JPanel outputWrapper = new JPanel(new BorderLayout(0, 4));
        outputWrapper.setBorder(BorderFactory.createTitledBorder("Execution Trace"));
        outputWrapper.add(new JScrollPane(outputArea), BorderLayout.CENTER);

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, diagramWrapper, outputWrapper);
        rightSplit.setResizeWeight(0.62);
        rightSplit.setBorder(null);
        rightPanel.add(rightSplit, BorderLayout.CENTER);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, rightPanel);
        mainSplit.setDividerLocation(340);
        mainSplit.setResizeWeight(0.35);
        mainSplit.setBorder(null);
        return mainSplit;
    }

    private JPanel buildControlsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("States & Input"));

        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 6, 5, 6);
        gc.anchor = GridBagConstraints.WEST;

        gc.gridx = 0; gc.gridy = 0;
        panel.add(new JLabel("Initial State:"), gc);
        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 0.4;
        panel.add(initialStateField, gc);

        gc.gridx = 2; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        panel.add(new JLabel("Final States:"), gc);
        gc.gridx = 3; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 0.6;
        panel.add(finalStatesField, gc);

        gc.gridx = 0; gc.gridy = 1; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        panel.add(new JLabel("Input String:"), gc);
        gc.gridx = 1; gc.gridwidth = 2; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1.0;
        panel.add(inputField, gc);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton testBtn = new JButton("Accepted?");
        testBtn.putClientProperty("JButton.buttonType", "default");
        testBtn.addActionListener(e -> onEvaluate());
        inputField.addActionListener(e -> onEvaluate());

        JButton clearBtn = new JButton("Clear");
        clearBtn.addActionListener(e -> {
            inputField.setText("");
            outputArea.setText("");
            setStatus("Ready", null);
            refreshGraphPreview(null, null);
        });

        btnRow.add(testBtn);
        btnRow.add(clearBtn);

        gc.gridx = 3; gc.gridwidth = 1; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        panel.add(btnRow, gc);

        return panel;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 12));
        bar.add(fileLabel, BorderLayout.WEST);
        bar.add(statusBadge, BorderLayout.EAST);
        return bar;
    }

    private void wireLiveGraphUpdates() {
        tableModel.addTableModelListener(e -> refreshGraphPreview(null, null));
        DocumentListener docListener = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshGraphPreview(null, null); }
            @Override public void removeUpdate(DocumentEvent e) { refreshGraphPreview(null, null); }
            @Override public void changedUpdate(DocumentEvent e) { refreshGraphPreview(null, null); }
        };
        initialStateField.getDocument().addDocumentListener(docListener);
        finalStatesField.getDocument().addDocumentListener(docListener);
    }

    private void resetToBlankDfa() {
        stopEditing();
        updatingUi = true;
        try {
            currentFile = null;
            fileLabel.setText("Unsaved DFA");
            initialStateField.setText("");
            finalStatesField.setText("");
            inputField.setText("");
            outputArea.setText("");
            tableModel.setRowCount(0);
            for (int i = 0; i < 6; i++) {
                tableModel.addRow(new String[]{"", "", ""});
            }
            setStatus("Ready", null);
        } finally {
            updatingUi = false;
        }
        refreshGraphPreview(null, null);
    }

    private void onEvaluate() {
        stopEditing();
        List<String[]> rows = readTableRows();
        model.setInitialState(initialStateField.getText());
        model.setFinalStatesRaw(finalStatesField.getText());

        String validationError = model.validate(rows);
        if (validationError != null) {
            outputArea.setText("Validation Error:\n" + validationError);
            setStatus("Invalid DFA", new Color(0xD29922));
            refreshGraphPreview(null, null);
            return;
        }

        DfaModel.EvalResult result = model.evaluate(inputField.getText());
        if (!result.valid()) {
            outputArea.setText("Input Error:\n" + result.message());
            setStatus("Input Error", new Color(0xD29922));
            refreshGraphPreview(null, null);
            return;
        }

        outputArea.setText(result.trace());
        String lastState = result.path().isEmpty() ? null : result.path().get(result.path().size() - 1);
        setStatus(result.accepted() ? "ACCEPTED" : "REJECTED",
                result.accepted() ? new Color(0x2EA043) : new Color(0xF85149));
        graphPanel.updateGraph(model, lastState, result.accepted());
    }

    private void onLoad() {
        stopEditing();
        JFileChooser chooser = new JFileChooser(defaultDirectory());
        chooser.setFileFilter(new FileNameExtensionFilter("DFA Serialized Files (*.ser)", "ser"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            loadDfaFile(chooser.getSelectedFile());
        }
    }

    private void loadDfaFile(File file) {
        updatingUi = true;
        try {
            List<String[]> rows = model.loadFromSer(file);
            String loadedInit = model.getInitialState();
            String loadedFinal = model.getFinalStatesRaw();

            tableModel.setRowCount(0);
            for (String[] row : rows) {
                tableModel.addRow(row);
            }
            initialStateField.setText(loadedInit);
            finalStatesField.setText(loadedFinal);
            inputField.setText("");
            outputArea.setText("");
            currentFile = file;
            fileLabel.setText("Loaded: " + file.getName());
            setStatus("Loaded", null);
        } catch (IOException | ClassNotFoundException ex) {
            JOptionPane.showMessageDialog(this, "Failed to load DFA file:\n" + ex.getMessage(),
                    "Load Error", JOptionPane.ERROR_MESSAGE);
        } finally {
            updatingUi = false;
        }
        refreshGraphPreview(null, null);
    }

    private void onSave() {
        stopEditing();
        JFileChooser chooser = new JFileChooser(currentFile != null ? currentFile.getParentFile() : defaultDirectory());
        chooser.setFileFilter(new FileNameExtensionFilter("DFA Serialized Files (*.ser)", "ser"));
        if (currentFile != null) {
            chooser.setSelectedFile(currentFile);
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File target = chooser.getSelectedFile();
        if (!target.getName().toLowerCase().endsWith(".ser")) {
            target = new File(target.getParentFile(), target.getName() + ".ser");
        }

        try {
            model.setInitialState(initialStateField.getText());
            model.setFinalStatesRaw(finalStatesField.getText());
            model.saveToSer(target, readTableRows());
            currentFile = target;
            fileLabel.setText("Saved: " + target.getName());
            setStatus("Saved", new Color(0x2EA043));
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to save DFA file:\n" + ex.getMessage(),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshGraphPreview(String highlightedState, Boolean accepted) {
        if (updatingUi) {
            return;
        }
        model.setInitialState(initialStateField.getText());
        model.setFinalStatesRaw(finalStatesField.getText());
        model.getTransitions().clear();
        for (String[] row : readTableRows()) {
            String s = row[0].trim();
            String sym = row[1].trim();
            String next = row[2].trim();
            if (!s.isEmpty() && !sym.isEmpty() && !next.isEmpty()) {
                model.getTransitions().add(new DfaModel.Transition(s, sym, next));
            }
        }
        graphPanel.updateGraph(model, highlightedState, accepted);
    }

    private List<String[]> readTableRows() {
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            String c0 = str(tableModel.getValueAt(i, 0));
            String c1 = str(tableModel.getValueAt(i, 1));
            String c2 = str(tableModel.getValueAt(i, 2));
            rows.add(new String[]{c0, c1, c2});
        }
        return rows;
    }

    private void stopEditing() {
        if (transitionTable.isEditing() && transitionTable.getCellEditor() != null) {
            transitionTable.getCellEditor().stopCellEditing();
        }
    }

    private void setStatus(String text, Color color) {
        statusBadge.setText(text);
        statusBadge.setForeground(color != null ? color : javax.swing.UIManager.getColor("Label.foreground"));
    }

    private void toggleTheme() {
        if (darkMode) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
        }
        FlatLaf.updateUI();
        graphPanel.repaint();
    }

    private static File defaultDirectory() {
        File examples = new File("examples");
        return examples.isDirectory() ? examples : new File(System.getProperty("user.dir"));
    }

    private static File[] findExampleFiles() {
        File examples = new File("examples");
        if (!examples.isDirectory()) {
            return new File[0];
        }
        File[] files = examples.listFiles((dir, name) -> name.toLowerCase().endsWith(".ser"));
        if (files == null) {
            return new File[0];
        }
        Arrays.sort(files);
        return files;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    public static void main(String[] args) {
        FlatDarkLaf.setup();
        SwingUtilities.invokeLater(() -> new DfaFrame().setVisible(true));
    }
}
