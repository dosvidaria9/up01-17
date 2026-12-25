import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

// Последовательная передача истории и журнала на телефон через QR-коды.
class QrTransmission17 {
    private static JFrame window;
    private static JLabel qrLabel;
    private static JLabel captionLabel;
    private static JLabel detailLabel;
    private static JLabel counterLabel;
    private static Timer timer;
    private static List<TransmissionFrame> frames = new ArrayList<>();
    private static int currentIndex;

    private static class TransmissionFrame {
        final String payload;
        final String caption;
        final String details;

        TransmissionFrame(String payload, String caption, String details) {
            this.payload = payload;
            this.caption = caption;
            this.details = details;
        }
    }

    static void open(JFrame owner) {
        if (window != null && window.isDisplayable()) {
            window.setVisible(true);
            window.toFront();
            return;
        }

        Calculation17.flushLogger();
        frames = createFrames();
        currentIndex = 0;

        window = new JFrame("Передача данных на телефон");
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                if (timer != null) {
                    timer.stop();
                    timer = null;
                }
                window = null;
            }
        });
        window.setLayout(new BorderLayout(8, 8));

        JPanel content = new JPanel(new BorderLayout(6, 6));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 10, 12));

        qrLabel = new JLabel("", SwingConstants.CENTER);
        qrLabel.setPreferredSize(new Dimension(620, 620));
        captionLabel = new JLabel(" ", SwingConstants.CENTER);
        captionLabel.setFont(captionLabel.getFont().deriveFont(Font.BOLD, 28f));
        detailLabel = new JLabel(" ", SwingConstants.CENTER);
        detailLabel.setFont(detailLabel.getFont().deriveFont(14f));
        counterLabel = new JLabel(" ", SwingConstants.CENTER);
        counterLabel.setForeground(new Color(90, 90, 90));

        JPanel labels = new JPanel(new GridLayout(3, 1, 2, 2));
        labels.add(captionLabel);
        labels.add(detailLabel);
        labels.add(counterLabel);

        content.add(qrLabel, BorderLayout.CENTER);
        content.add(labels, BorderLayout.SOUTH);

        JButton stopButton = new JButton("Остановить передачу");
        stopButton.addActionListener(e -> stopTransmission());
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER));
        controls.add(stopButton);

        window.add(content, BorderLayout.CENTER);
        window.add(controls, BorderLayout.SOUTH);
        window.setSize(700, 790);
        window.setMinimumSize(new Dimension(600, 690));
        window.setLocationRelativeTo(owner);
        window.setVisible(true);

        showCurrentFrame();
        timer = new Timer(2000, e -> {
            currentIndex = (currentIndex + 1) % frames.size();
            showCurrentFrame();
        });
        timer.start();
    }

    private static List<TransmissionFrame> createFrames() {
        List<String> history = Calculation17.loadHistory();
        List<String> journal = Calculation17.loadJournal();
        int total = history.size() + journal.size();
        List<TransmissionFrame> result = new ArrayList<>();

        result.add(new TransmissionFrame(
                "STOIKA|BEGIN|" + total,
                "Начало",
                "Количество кусков: " + total));

        int number = 1;
        for (String line : history) {
            result.add(makePart(number++, "HISTORY", line, "Запись истории"));
        }
        for (String line : journal) {
            result.add(makePart(number++, "JOURNAL", line, "Строка журнала"));
        }

        result.add(new TransmissionFrame(
                "STOIKA|END",
                "Конец",
                "Передача завершена. Цикл начнётся снова."));
        return result;
    }

    private static TransmissionFrame makePart(int number, String type, String line, String label) {
        String encoded = Base64.getEncoder().encodeToString(line.getBytes(StandardCharsets.UTF_8));
        String payload = "STOIKA|PART|" + number + "|" + type + "|" + encoded;
        return new TransmissionFrame(payload, "Кусок " + number, label + " · часть " + number);
    }

    private static void showCurrentFrame() {
        if (frames.isEmpty() || window == null || !window.isDisplayable()) return;
        TransmissionFrame frame = frames.get(currentIndex);
        try {
            BufferedImage image = QrCode10.createImage(frame.payload, 9, 4);
            qrLabel.setIcon(new ImageIcon(image));
            qrLabel.setText("");
            captionLabel.setText(frame.caption);
            detailLabel.setText(frame.details);
            counterLabel.setText("Этап " + (currentIndex + 1) + " из " + frames.size()
                    + " · смена каждые 2 секунды");
        } catch (IllegalArgumentException ex) {
            stopTransmission();
            JOptionPane.showMessageDialog(window, ex.getMessage(),
                    "Не удалось подготовить QR-код", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void stopTransmission() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
        if (window != null) {
            window.dispose();
            window = null;
        }
    }
}
