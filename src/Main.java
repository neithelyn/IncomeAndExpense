import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;

public class Main {

    public static void main(String[] args) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get("input11.txt"));

        String report = "=== PARSED TRANSACTIONS ===\n";
        double totalIncome = 0;
        double totalExpense = 0;
        int flagged = 0;
        int number = 0;

        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;                       // пустые строки пропускаем
            }
            number++;
            String[] words = splitWords(line);
            String amountWord = findAmountWord(words);
            String aw = (amountWord == null) ? "" : amountWord;

            // ---- 1. Сумма ----
            String amountText = "???";
            double amount = 0;
            boolean amountOk = false;
            if (amountWord != null) {
                String num = exactnum(amountWord);
                int dots = 0;
                for (int i = 0; i < num.length(); i++) {
                    if (num.charAt(i) == '.') {
                        dots++;
                    }
                }
                if (!num.isEmpty() && dots <= 1 && !num.startsWith(".")) {
                    amount = Double.parseDouble(num);
                    amountOk = true;
                    amountText = String.format(Locale.US, "%.2f", amount);
                }
            }

            // ---- 2. Валюта и тип ----
            String currency = findCurrency(words, aw);
            String type = detectType(words, getSign(aw));

            // ---- 3. Описание (Note) ----
            String note = "";
            for (String w : words) {
                String lw = w.toLowerCase();
                if (w.equals(aw) || detectCurrency(w) != null
                        || lw.equals("paid") || lw.equals("received")
                        || lw.equals("spent") || lw.equals("bought")) {
                    continue;                   // сумму, валюту и глаголы пропускаем
                }
                note = note + w + " ";
            }
            note = note.trim();
            if (note.toLowerCase().startsWith("for ")) {
                note = note.substring(4);
            }
            if (note.isEmpty()) {
                note = "Uncategorized";
            }

            // ---- 4. Предупреждения ----
            String missing = "";
            if (amountWord == null) {
                missing = missing + " & amount";
            }
            if (currency == null) {
                missing = missing + " & currency";
            }
            if (type.equals("UNKNOWN")) {
                missing = missing + " & type";
            }
            String warning = "";
            if (!missing.isEmpty()) {
                warning = "Missing " + missing.substring(3);   // убираем первое " & "
            }
            if (amountWord != null && !amountOk) {
                if (!warning.isEmpty()) {
                    warning = warning + "; ";
                }
                warning = warning + "Corrupted amount '" + amountWord + "'";
            }

            // ---- 5. Перевод в сомы и итоги ----
            String kgsText = "   INVALID    ";
            if (amountOk && currency != null) {
                double rate = 1;                // KGS
                if (currency.equals("USD")) {
                    rate = 87;
                } else if (currency.equals("EUR")) {
                    rate = 95;
                } else if (currency.equals("RUB")) {
                    rate = 1.10;
                }
                double kgs = amount * rate;
                kgsText = String.format(Locale.US, "%,10.2f KGS", kgs);

                if (warning.isEmpty()) {
                    if (type.equals("INCOME")) {
                        totalIncome = totalIncome + kgs;
                    } else {
                        totalExpense = totalExpense + kgs;
                    }
                }
            }
            if (!warning.isEmpty()) {
                flagged++;
            }

            // ---- 6. Строка отчёта ----
            String cur = (currency == null) ? "???" : currency;
            String row = number + ". " + String.format("%-10s", "[" + type + "]")
                    + "| Amount: " + String.format("%7s", amountText) + " " + cur
                    + " (" + kgsText + ") | Note: " + note;
            if (!warning.isEmpty()) {
                row = row + " [Warning: " + warning + "]";
            }
            report = report + row + "\n";
        }

        // ---- Итоги ----
        report = report + "\n=== FINANCIAL SUMMARY (Base: KGS) ===\n";
        report = report + String.format(Locale.US, "%-15s%,11.2f KGS\n", "Total Income:", totalIncome);
        report = report + String.format(Locale.US, "%-15s%,11.2f KGS\n", "Total Outcome:", totalExpense);
        report = report + String.format(Locale.US, "%-15s%+,11.2f KGS\n", "Net Balance:", totalIncome - totalExpense);
        report = report + "Skipped/Flagged Entries: " + flagged + "\n";

        Files.writeString(Paths.get("output.txt"), report);
        System.out.print(report);
    }

    // 1. Делит строку на слова по пробелам
    static String[] splitWords(String line) {
        return line.trim().split(" +");
    }

    // 2. Проверяет, есть ли в слове хотя бы одна цифра
    static boolean hasDigit(String word) {
        char[] a = word.toCharArray();
        for (int i = 0; i < a.length; i++) {
            if (Character.isDigit(a[i])) {
                return true;
            }
        }
        return false;
    }

    // 3. Возвращает слово, в котором есть цифра. Если такого нет — null
    static String findAmountWord(String[] words) {
        for (int i = 0; i < words.length; i++) {
            if (hasDigit(words[i])) {
                return words[i];
            }
        }
        return null;
    }

    // 4. Знак суммы: '+', '-' или ' ' (если знака нет)
    static char getSign(String word) {
        if (word.startsWith("+")) {
            return '+';
        }
        if (word.startsWith("-")) {
            return '-';
        }
        return ' ';
    }

    // 5. Достаёт число из слова: "-4.50$" -> "4.50"
    static String exactnum(String word) {
        String num = "";
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (Character.isDigit(c) || c == ',' || c == '.') {
                num = num + c;
            }
        }
        num = num.replace(",", ".");
        if (num.endsWith(".")) {
            num = num.substring(0, num.length() - 1);
        }
        return num;
    }

    // 6. Определяет валюту в слове. Если валюты нет — null
    static String detectCurrency(String word) {
        String w = word.toLowerCase();

        if (w.contains("$") || w.contains("usd")) {
            return "USD";
        }
        if (w.contains("€") || w.contains("eur")) {
            return "EUR";
        }
        if (w.contains("₽") || w.contains("rub")) {
            return "RUB";
        }
        if (w.equals("kgs") || w.equals("som") || w.equals("сом") || w.equals("с.")) {
            return "KGS";
        }
        if (hasDigit(w) && (w.endsWith("с") || w.endsWith("с."))) {
            return "KGS";
        }
        return null;
    }

    // 7. Ищет валюту: сначала в слове с числом, потом во всех словах строки
    static String findCurrency(String[] words, String amountWord) {
        String currency = detectCurrency(amountWord);
        if (currency != null) {
            return currency;
        }
        for (int i = 0; i < words.length; i++) {
            currency = detectCurrency(words[i]);
            if (currency != null) {
                return currency;
            }
        }
        return null;
    }

    // 8. Является ли слово признаком ДОХОДА
    static boolean isIncomeWord(String word) {
        String[] incomeWords = {"received", "salary", "bonus", "refund", "cashback", "got", "earned", "income"};
        String w = word.toLowerCase();
        for (int i = 0; i < incomeWords.length; i++) {
            if (w.equals(incomeWords[i])) {
                return true;
            }
        }
        return false;
    }

    // 9. Является ли слово признаком РАСХОДА
    static boolean isExpenseWord(String word) {
        String[] expenseWords = {"paid", "spent", "bought", "purchase", "bill", "fee", "withdrawal"};
        String w = word.toLowerCase();
        for (int i = 0; i < expenseWords.length; i++) {
            if (w.equals(expenseWords[i])) {
                return true;
            }
        }
        return false;
    }

    // 10. Определяет тип: INCOME, EXPENSE или UNKNOWN
    static String detectType(String[] words, char sign) {
        if (sign == '+') {
            return "INCOME";
        }
        if (sign == '-') {
            return "EXPENSE";
        }
        boolean income = false;
        boolean expense = false;
        for (int i = 0; i < words.length; i++) {
            if (isIncomeWord(words[i])) {
                income = true;
            }
            if (isExpenseWord(words[i])) {
                expense = true;
            }
        }
        if (income && expense) {
            return "UNKNOWN";
        }
        if (income) {
            return "INCOME";
        }
        if (expense) {
            return "EXPENSE";
        }
        return "UNKNOWN";
    }
}