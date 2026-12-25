import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

// Расчёт начисления за стойку и работа с файлами истории и журнала.
class Calculation17 {
    static final int PRICE_UNIT = 2500;
    static final String HISTORY_FILE = "history.txt";
    static final String JOURNAL_FILE = "journal.log";

    static Logger logger;

    static void initLogger() {
        try {
            logger = Logger.getLogger("Form17");
            logger.setUseParentHandlers(false);
            logger.setLevel(Level.ALL);
            for (Handler oldHandler : logger.getHandlers()) {
                oldHandler.close();
                logger.removeHandler(oldHandler);
            }

            FileHandler fileHandler = new FileHandler(JOURNAL_FILE, true);
            fileHandler.setEncoding("UTF-8");
            fileHandler.setFormatter(new java.util.logging.Formatter() {
                @Override
                public String format(LogRecord record) {
                    String level;
                    if (record.getLevel() == Level.SEVERE) {
                        level = "ERROR";
                    } else if (record.getLevel() == Level.WARNING) {
                        level = "WARN";
                    } else {
                        level = "INFO";
                    }
                    return "[" + level + "] " + record.getMessage() + System.lineSeparator();
                }
            });
            logger.addHandler(fileHandler);
        } catch (IOException ex) {
            logger = null;
            System.err.println("Не удалось открыть журнал: " + ex.getMessage());
        }
    }

    static boolean inputAccepted(String rack, String units, String months) {
        try {
            return rack != null && !rack.trim().isEmpty()
                    && Integer.parseInt(units) > 0
                    && Integer.parseInt(months) > 0;
        } catch (NumberFormatException | NullPointerException ex) {
            return false;
        }
    }

    static String showReject() {
        String text = "Ввод не принят";
        if (logger != null) {
            logger.severe(text);
            flushLogger();
        }
        return text;
    }

    static long lineTotal(String units, String months) {
        return (long) Integer.parseInt(units) * Integer.parseInt(months) * PRICE_UNIT;
    }

    static String showResult(long total) {
        return "Начисление за стойку: " + total;
    }

    static String addHistory(String employee, String rack, String units, String months, String resultText) {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        List<String> parts = new ArrayList<>();
        parts.add(time);
        if (employee != null && !employee.trim().isEmpty()) {
            parts.add(employee.trim());
        }
        parts.add(rack);
        parts.add(units);
        parts.add(months);
        String line = String.join(", ", parts) + " — " + resultText;

        try {
            Files.write(new File(HISTORY_FILE).toPath(),
                    (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException ex) {
            System.err.println("Не удалось сохранить историю: " + ex.getMessage());
        }

        if (logger != null) {
            logger.info(line);
            flushLogger();
        }
        return line;
    }

    static List<String> loadHistory() {
        return readLines(HISTORY_FILE);
    }

    static List<String> loadJournal() {
        flushLogger();
        return readLines(JOURNAL_FILE);
    }

    private static List<String> readLines(String fileName) {
        File file = new File(fileName);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try {
            return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.err.println("Не удалось прочитать " + fileName + ": " + ex.getMessage());
            return new ArrayList<>();
        }
    }

    static void flushLogger() {
        if (logger != null) {
            for (Handler handler : logger.getHandlers()) {
                handler.flush();
            }
        }
    }

    static void clearHistory() {
        try {
            Files.write(new File(HISTORY_FILE).toPath(), new byte[0],
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ex) {
            System.err.println("Не удалось очистить историю: " + ex.getMessage());
        }
        // Журнал намеренно не очищается.
        if (logger != null) {
            logger.info("История очищена");
            flushLogger();
        }
    }
}
