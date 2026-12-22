import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.*;

// Эт файл расчета
class Calculation17 {
    static final int PRICE_UNIT = 2500; // эт юнит (цена за месяц)
    static final String HISTORY_FILE = "history.txt";   // файл истории рядом с программой
    static final String JOURNAL_FILE = "journal.log";   // логи здесь будут храниться

    static Logger logger;

    // журнал
    static void initLogger() {
        try {
            logger = Logger.getLogger("Form17");
            logger.setUseParentHandlers(false);
            logger.setLevel(Level.ALL);

            FileHandler fh = new FileHandler(JOURNAL_FILE, true);
            fh.setEncoding("UTF-8");
            fh.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    String level;
                    if (record.getLevel() == Level.SEVERE) level = "ERROR";
                    else if (record.getLevel() == Level.WARNING) level = "WARN";
                    else level = "INFO";
                    return "[" + level + "] " + record.getMessage() + "\n";
                }
            });
            logger.addHandler(fh);
        } catch (IOException ex) {
            // не открылся журнал значит работаем без него лол
        }
    }

    static boolean inputAccepted(String rack, String units, String months) {
        boolean ok;
        try {
            ok = !rack.isEmpty()
                    && Integer.parseInt(units) > 0
                    && Integer.parseInt(months) > 0;
        } catch (NumberFormatException ex) {
            ok = false;
        }
        System.out.println("inputAccepted: " + (ok ? "да" : "нет"));
        return ok;
    }

    static String showReject() {
        String text = "Ввод не принят";
        System.out.println("showReject: " + text);
        if (logger != null) {
            logger.severe(text); // Ввод не принят
        }
        return text;
    }

    static long lineTotal(String units, String months) {
        long total = (long) Integer.parseInt(units) * Integer.parseInt(months) * PRICE_UNIT;
        System.out.println("lineTotal: " + total);
        return total;
    }

    static String showResult(long total) {
        String text = "Начисление за стойку: " + total;
        System.out.println("showResult: " + text);
        return text;
    }

    // Составляет строку истории, пишет ее в файл и в журнал. Строку возвращает форме.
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

        // строка в журнал получается как инфо + та же строка что в истории
        if (logger != null) {
            logger.info(line);
        }

        // строка в файл истории
        try {
            Files.write(new File(HISTORY_FILE).toPath(),
                    (line + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) { }
        return line;
    }

    // Читает историю из файла (форма ее только показывает)
    static List<String> loadHistory() {
        File file = new File(HISTORY_FILE);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try {
            return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return new ArrayList<>();
        }
    }

    static void clearHistory() {
        try {
            Files.write(new File(HISTORY_FILE).toPath(), new byte[0]);
        } catch (IOException ex) { }
        // журнал не стирается полностью а только пишется запись об очистке
        if (logger != null) {
            logger.info("История очищена");
        }
    }
}
