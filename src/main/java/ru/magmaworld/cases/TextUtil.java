package ru.magmaworld.cases;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class TextUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    public static Component color(String text) {
        if (text == null || text.isEmpty()) return Component.empty();
        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("&x");
            for (char c : hex.toCharArray()) {
                replacement.append('&').append(c);
            }
            matcher.appendReplacement(buffer, replacement.toString());
        }
        matcher.appendTail(buffer);
        return SERIALIZER.deserialize(buffer.toString()).decoration(TextDecoration.ITALIC, false);
    }

    public static Component colorMultiline(List<String> lines) {
        if (lines == null || lines.isEmpty()) return Component.empty();
        List<Component> parts = lines.stream()
                .flatMap(line -> List.of(line.split("\\R", -1)).stream())
                .map(TextUtil::color)
                .toList();
        return Component.join(JoinConfiguration.newlines(), parts);
    }

    public static List<Component> colorList(List<String> lines) {
        return lines.stream().map(TextUtil::color).collect(Collectors.toList());
    }

    public static String toLegacy(String text) {
        return LegacyComponentSerializer.legacySection().serialize(color(text));
    }
}
