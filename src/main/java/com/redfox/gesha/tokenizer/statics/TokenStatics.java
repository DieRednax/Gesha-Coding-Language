package com.redfox.gesha.tokenizer.statics;

import java.util.List;

public class TokenStatics {
    public static List<String> getKeywords() {
        return List.of(
                "import",
                "public",
                "private",
                "module",
                "fn",
                "void",
                "int",
                "long",
                "float",
                "double",
                "return",
                "byte",
                "short",
                "bool",
                "char",
                "true",
                "false"
        );
    }

    public static List<Character> getHexCharacters() {
        return List.of(
                'a', 'A',
                'b', 'B',
                'c', 'C',
                'd', 'D',
                'e', 'E',
                'f', 'F'
        );
    }

    public static boolean isNumeric(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        try {
            Double.parseDouble(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static long parseAnyStringToLong(String input) {
        if (input == null) {
            throw new IllegalArgumentException("Input string cannot be null");
        }

        // Clean up whitespace and normalize to lowercase for easier prefix checking
        String cleanInput = input.trim().toLowerCase();
        if (cleanInput.isEmpty()) {
            throw new NumberFormatException("Input string is empty");
        }

        // Track the sign of the number
        boolean isNegative = false;
        if (cleanInput.startsWith("-")) {
            isNegative = true;
            cleanInput = cleanInput.substring(1);
        } else if (cleanInput.startsWith("+")) {
            cleanInput = cleanInput.substring(1);
        }

        long result;

        // Detect format and parse accordingly
        if (cleanInput.startsWith("0x")) {
            // Hexadecimal (Base 16)
            result = Long.parseLong(cleanInput.substring(2), 16);
        } else if (cleanInput.startsWith("0b")) {
            // Binary (Base 2)
            result = Long.parseLong(cleanInput.substring(2), 2);
        } else {
            // Decimal (Base 10)
            result = Long.parseLong(cleanInput, 10);
        }

        // Apply the sign back
        return isNegative ? -result : result;
    }

    public static boolean isLong(String str) {
        if (str == null) {
            return false;
        }
        try {
            Long.parseLong(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isDouble(String str) {
        if (str == null) {
            return false;
        }
        try {
            Double.parseDouble(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static char getCharForString(String charS) {
        if (charS.startsWith("\\u") && charS.length() == 6) {
            int codePoint = Integer.parseInt(charS.substring(2), 16);
            return (char) codePoint;
        }
        return charS.translateEscapes().charAt(0);
    }
}
