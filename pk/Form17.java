import javax.swing.*;
import java.awt.*;
import java.util.List;

// Главное окно компьютерной версии программы «Начисление за стойку».
class Form17 {
    static JTextField rackField = new JTextField();
    static JTextField unitsField = new JTextField();
    static JTextField monthsField = new JTextField();
    static JTextField employeeField = new JTextField();
    static JLabel result = new JLabel(" ");
    static JTextArea historyArea = new JTextArea(8, 30);
    static JButton clearButton = new JButton("Очистить");
    static JButton transferButton = new JButton("Передать на телефон");

    static String rack, units, months;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Form17::createWindow);
    }

    private static void createWindow() {
        Calculation17.initLogger();

        JFrame frame = new JFrame("Начисление за стойку");
        JButton calculateButton = new JButton("Рассчитать");

        String userName = System.getProperty("user.name");
        if (userName != null) {
            employeeField.setText(userName);
        }

        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(new JLabel("Стойка"));
        panel.add(rackField);
        panel.add(new JLabel("Юниты"));
        panel.add(unitsField);
        panel.add(new JLabel("Месяцы"));
        panel.add(monthsField);
        panel.add(new JLabel("Сотрудник"));
        panel.add(employeeField);
        panel.add(calculateButton);
        panel.add(clearButton);
        panel.add(transferButton);
        panel.add(result);

        historyArea.setEditable(false);
        historyArea.setLineWrap(true);
        historyArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(historyArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("История запросов"));

        frame.setLayout(new BorderLayout(6, 6));
        frame.add(panel, BorderLayout.NORTH);
        frame.add(scrollPane, BorderLayout.CENTER);

        showHistory();

        calculateButton.addActionListener(e -> calculate());
        clearButton.addActionListener(e -> {
            Calculation17.clearHistory();
            historyArea.setText("История пуста");
            result.setText(" ");
        });
        transferButton.addActionListener(e -> QrTransmission17.open(frame));

        frame.setSize(480, 600);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }

    private static void calculate() {
        readFields();
        if (!Calculation17.inputAccepted(rack, units, months)) {
            result.setText(Calculation17.showReject());
            return;
        }
        long total = Calculation17.lineTotal(units, months);
        String resultText = Calculation17.showResult(total);
        result.setText(resultText);
        String line = Calculation17.addHistory(
                employeeField.getText().trim(), rack, units, months, resultText);
        addHistoryLine(line);
    }

    static void showHistory() {
        List<String> lines = Calculation17.loadHistory();
        if (lines.isEmpty()) {
            historyArea.setText("История пуста");
        } else {
            historyArea.setText(String.join("\n", lines) + "\n");
        }
    }

    static void addHistoryLine(String line) {
        if (historyArea.getText().equals("История пуста")) {
            historyArea.setText("");
        }
        historyArea.append(line + "\n");
    }

    static void readFields() {
        rack = rackField.getText().trim();
        units = unitsField.getText().trim();
        months = monthsField.getText().trim();
    }
}
