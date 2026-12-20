package com.nametagicon.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Map;

public final class FormattedTextUtil {
    public static final int MAX_TEXT_LENGTH = 128;

    private static final Map<String, String> SHORTCODES = Map.ofEntries(
        Map.entry(":heart:", "\u2764"),
        Map.entry(":star:", "\u2605"),
        Map.entry(":sparkle:", "\u2726"),
        Map.entry(":sword:", "\u2694"),
        Map.entry(":pickaxe:", "\u26CF"),
        Map.entry(":bolt:", "\u26A1"),
        Map.entry(":crown:", "\u265B"),
        Map.entry(":diamond:", "\u2666"),
        Map.entry(":spade:", "\u2660"),
        Map.entry(":club:", "\u2663"),
        Map.entry(":skull:", "\u2620"),
        Map.entry(":check:", "\u2714"),
        Map.entry(":cross:", "\u2716"),
        Map.entry(":flower:", "\u273F"),
        Map.entry(":sun:", "\u2600"),
        Map.entry(":moon:", "\u263D"),
        Map.entry(":snow:", "\u2744"),
        Map.entry(":music:", "\u266A"),
        Map.entry(":smile:", "\u263A"),
        Map.entry(":snowman:", "\u2603"),
        Map.entry(":comet:", "\u2604"),
        Map.entry(":warning:", "\u26A0")
    );

    private FormattedTextUtil() {
    }

    public static String sanitize(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(input.length(), MAX_TEXT_LENGTH));
        for (int i = 0; i < input.length() && sb.length() < MAX_TEXT_LENGTH; i++) {
            char c = input.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String expandShortcodes(String input) {
        if (input == null || input.indexOf(':') < 0) {
            return input == null ? "" : input;
        }
        String result = input;
        for (Map.Entry<String, String> entry : SHORTCODES.entrySet()) {
            if (result.contains(entry.getKey())) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    public static Component parse(String rawInput) {
        String sanitized = sanitize(rawInput);
        if (sanitized.isEmpty()) {
            return Component.empty();
        }
        String text = expandShortcodes(sanitized);

        MutableComponent root = Component.empty();
        StringBuilder segment = new StringBuilder();
        Style currentStyle = Style.EMPTY;

        int i = 0;
        int len = text.length();
        while (i < len) {
            char c = text.charAt(i);
            if ((c == '&' || c == '\u00A7') && i + 1 < len) {
                char next = text.charAt(i + 1);

                // Hex color: &#RRGGBB
                if (next == '#' && i + 7 < len) {
                    String hex = text.substring(i + 2, i + 8);
                    Integer rgb = parseHexRgb(hex);
                    if (rgb != null) {
                        flushSegment(root, segment, currentStyle);
                        currentStyle = Style.EMPTY.withColor(TextColor.fromRgb(rgb));
                        i += 8;
                        continue;
                    }
                }

                // Legacy color/formatting code: &a, &l, &r, etc.
                char code = Character.toLowerCase(next);
                ChatFormatting formatting = ChatFormatting.getByCode(code);
                if (formatting != null) {
                    flushSegment(root, segment, currentStyle);
                    if (formatting == ChatFormatting.RESET) {
                        currentStyle = Style.EMPTY;
                    } else if (isColorCode(code)) {
                        currentStyle = Style.EMPTY.applyFormat(formatting);
                    } else {
                        currentStyle = currentStyle.applyFormat(formatting);
                    }
                    i += 2;
                    continue;
                }
            }

            segment.append(c);
            i++;
        }

        flushSegment(root, segment, currentStyle);
        return root;
    }

    private static void flushSegment(MutableComponent root, StringBuilder segment, Style style) {
        if (segment.isEmpty()) {
            return;
        }
        root.append(Component.literal(segment.toString()).setStyle(style));
        segment.setLength(0);
    }

    private static Integer parseHexRgb(String hex) {
        if (hex.length() != 6) {
            return null;
        }
        int value = 0;
        for (int i = 0; i < 6; i++) {
            int digit = Character.digit(hex.charAt(i), 16);
            if (digit < 0) {
                return null;
            }
            value = (value << 4) | digit;
        }
        return value;
    }

    private static boolean isColorCode(char code) {
        return (code >= '0' && code <= '9') || (code >= 'a' && code <= 'f');
    }
}
