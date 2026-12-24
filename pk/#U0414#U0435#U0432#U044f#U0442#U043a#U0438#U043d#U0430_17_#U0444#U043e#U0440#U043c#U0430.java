import javax.swing.*;
import java.awt.*;
import java.util.List;

// Эт файл формы
class Form17 {
    static JTextField rackField = new JTextField();
    static JTextField unitsField = new JTextField();
    static JTextField monthsField = new JTextField();
    static JTextField employeeField = new JTextField();
    static JLabel result = new JLabel();
    static JTextArea historyArea = new JTextArea(8, 30);
    static JButton clearButton = new JButton("Очистить");

    static String rack, units, months;

    public static void main(String[] args) {
        Calculation17.initLogger();

        JFrame frame = new JFrame("Начисление за стойку");
        JButton button = new JButton("Рассчитать");

        // Получаем имя пользователя виндовс
        String userName = System.getProperty("user.name");
        if (userName != null) {
            employeeField.setText(userName);
        }

        // Соединяем все
        JPanel panel = new JPanel(new GridLayout(0, 1));
        panel.add(new JLabel("Стойка"));
        panel.add(rackField);
        panel.add(new JLabel("Юниты"));
        panel.add(unitsField);
        panel.add(new JLabel("Месяцы"));
        panel.add(monthsField);
        panel.add(new JLabel("Сотрудник"));
        panel.add(employeeField);
        panel.add(button);
        panel.add(clearButton);
        panel.add(result);

        historyArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(historyArea);

        frame.setLayout(new BorderLayout());
        frame.add(panel, BorderLayout.NORTH);
        frame.add(scrollPane, BorderLayout.CENTER);

        // история из файла при запуске
        showHistory();

        button.addActionListener(e -> {
            start();
            readFields();
            if (!Calculation17.inputAccepted(rack, units, months)) {
                result.setText(Calculation17.showReject());
                stopReject();
                return;
            }
            long total = Calculation17.lineTotal(units, months);
            String resultText = Calculation17.showResult(total);
            result.setText(resultText);
            String line = Calculation17.addHistory(employeeField.getText().trim(), rack, units, months, resultText);
            addHistoryLine(line);
            stop();
        });

        clearButton.addActionListener(e -> {
            Calculation17.clearHistory();
            historyArea.setText("История пуста");
            result.setText("");
        });

        frame.setSize(450, 500);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }

    static void showHistory() {
        List<String> lines = Calculation17.loadHistory();
        if (lines.isEmpty()) historyArea.setText("История пуста");
        else historyArea.setText(String.join("\n", lines) + "\n");
    }

    // Добавляет строку на экран
    static void addHistoryLine(String line) {
        if (historyArea.getText().equals("История пуста")) {
            historyArea.setText("");
        }
        historyArea.append(line + "\n");
    }

    static void start() {
        result.setText("");
    }

    static void readFields() {
        rack = rackField.getText().trim();
        units = unitsField.getText().trim();
        months = monthsField.getText().trim();
    }

    static void stopReject() {
        // конец отказа
    }

    static void stop() {
        // всё
    }
}
