package ru.netology.vacancyparser.client;

// Поиск подстроки без учета регистра.
public final class TextMatch {

    private TextMatch() {
    }

    public static boolean containsIgnoreCase(String value, String part) {
        if (value == null || part == null) {
            return false;
        }
        int length = part.length();
        if (length == 0) {
            return true;
        }
        int last = value.length() - length;
        for (int i = 0; i <= last; i++) {
            if (value.regionMatches(true, i, part, 0, length)) {
                return true;
            }
        }
        return false;
    }
}
