import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;

public class Main {

    public static void main(String[] args) throws Exception {
        // читаю все строки из файла
        List<String> lines = Files.readAllLines(Paths.get("input.txt"));

        String report = "=== PARSED TRANSACTIONS ===\n";
        double totalIncome = 0;
        double totalExpense = 0;
        int flagged = 0;   // сколько строк с ошибками
        int number = 0;    // номер строки в отчёте

        for (String line : lines) {
            // пустую строку пропускаю
            if (line.trim().isEmpty()) {
                continue;
            }
            number++;
            String[] words = splitWords(line);
            String amountWord = findAmountWord(words);
            // если числа нет, ставлю пустую строку, чтобы не было null
            String aw = (amountWord == null) ? "" : amountWord;

            // 1) сумма
            String amountText = "???";
            double amount = 0;
            boolean amountOk = false;
            if (amountWord != null) {
                String num = exactnum(amountWord);
                // считаю точки, если больше одной то число сломанное (типа 12.3.4)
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

            // 2) валюта и доход/расход
            String currency = findCurrency(words, aw);
            String type = detectType(words, getSign(aw));

            // 3) описание - беру все слова кроме суммы, валюты и paid/received и тд
            String note = "";
            for (String w : words) {
                String lw = w.toLowerCase();
                if (w.equals(aw) || detectCurrency(w) != null
                        || lw.equals("paid") || lw.equals("received")
                        || lw.equals("spent") || lw.equals("bought")) {
                    continue;
                }
                note = note + w + " ";
            }
            note = note.trim();
            // убираю for в начале, было "for internet bill" стало "internet bill"
            if (note.toLowerCase().startsWith("for ")) {
                note = note.substring(4);
            }
            if (note.isEmpty()) {
                note = "Uncategorized";
            }

            // 4) собираю предупреждения если чего то нет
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
                // substring(3) убирает лишний " & " в начале
                warning = "Missing " + missing.substring(3);
            }
            if (amountWord != null && !amountOk) {
                if (!warning.isEmpty()) {
                    warning = warning + "; ";
                }
                warning = warning + "Corrupted amount '" + amountWord + "'";
            }

            // 5) перевожу в сомы
            String kgsText = "   INVALID    ";
            if (amountOk && currency != null) {
                double rate = 1;   // для сомов курс 1
                if (currency.equals("USD")) {
                    rate = 87;
                } else if (currency.equals("EUR")) {
                    rate = 95;
                } else if (currency.equals("RUB")) {
                    rate = 1.10;
                }
                double kgs = amount * rate;
                kgsText = String.format(Locale.US, "%,10.2f KGS", kgs);

                // в итоги добавляю только строки без ошибок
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

            // 6) собираю строку для отчёта, format нужен чтобы колонки были ровные
            String cur = (currency == null) ? "???" : currency;
            String row = number + ". " + String.format("%-10s", "[" + type + "]")
                    + "| Amount: " + String.format("%7s", amountText) + " " + cur
                    + " (" + kgsText + ") | Note: " + note;
            if (!warning.isEmpty()) {
                row = row + " [Warning: " + warning + "]";
            }
            report = report + row + "\n";
        }

        // итоги в конце отчёта
        report = report + "\n=== FINANCIAL SUMMARY (Base: KGS) ===\n";
        report = report + String.format(Locale.US, "%-15s%,11.2f KGS\n", "Total Income:", totalIncome);
        report = report + String.format(Locale.US, "%-15s%,11.2f KGS\n", "Total Outcome:", totalExpense);
        report = report + String.format(Locale.US, "%-15s%+,11.2f KGS\n", "Net Balance:", totalIncome - totalExpense);
        report = report + "Skipped/Flagged Entries: " + flagged + "\n";

        // записываю в файл и вывожу в консоль
        Files.writeString(Paths.get("output.txt"), report);
        System.out.print(report);
    }

    // делит строку на слова, " +" чтобы несколько пробелов подряд не мешали
    static String[] splitWords(String line) {
        return line.trim().split(" +");
    }

    // есть ли в слове цифра, иду по каждому символу
    static boolean hasDigit(String word) {
        char[] a = word.toCharArray();
        for (int i = 0; i < a.length; i++) {
            if (Character.isDigit(a[i])) {
                return true;
            }
        }
        return false;
    }

    // ищу первое слово где есть цифра, это и есть сумма
    // если такого нет возвращаю null
    static String findAmountWord(String[] words) {
        for (int i = 0; i < words.length; i++) {
            if (hasDigit(words[i])) {
                return words[i];
            }
        }
        return null;
    }

    // смотрю знак в начале: + это доход, - это расход, если нет то пробел
    static char getSign(String word) {
        if (word.startsWith("+")) {
            return '+';
        }
        if (word.startsWith("-")) {
            return '-';
        }
        return ' ';
    }

    // оставляю только цифры точку и запятую, из "-4.50$" будет "4.50"
    static String exactnum(String word) {
        String num = "";
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (Character.isDigit(c) || c == ',' || c == '.') {
                num = num + c;
            }
        }
        num = num.replace(",", ".");   // 4,50 -> 4.50
        // если в конце точка (от "с.") то убираю её
        if (num.endsWith(".")) {
            num = num.substring(0, num.length() - 1);
        }
        return num;
    }

    // какая валюта в слове, если никакой то null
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
        // тут буквы русские!
        if (w.equals("kgs") || w.equals("som") || w.equals("сом") || w.equals("с.")) {
            return "KGS";
        }
        // "с" считаю сомом только если она прилеплена к числу, типа 8500с
        // потому что отдельно "с" это просто предлог
        if (hasDigit(w) && (w.endsWith("с") || w.endsWith("с."))) {
            return "KGS";
        }
        return null;
    }

    // сначала смотрю в слове с суммой (там может быть $),
    // если там нет то ищу по всем словам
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

    // слова которые значат доход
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

    // слова которые значат расход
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

    // доход или расход: сначала по знаку, если знака нет то по словам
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
        // если есть и то и то, непонятно что это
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