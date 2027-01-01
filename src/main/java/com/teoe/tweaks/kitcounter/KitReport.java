package com.teoe.tweaks.kitcounter;

import meteordevelopment.meteorclient.MeteorClient;
import net.minecraft.world.item.ItemStack;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;

/** Writes the self-contained HTML report produced by {@code .kitCounter stop}. */
public final class KitReport {
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter TITLE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** {@code name} is null when the most common name is the default shulker name. */
    public record Entry(List<ItemStack> layout, String name, int count) {
    }

    private KitReport() {
    }

    /** {@code images} holds one PNG per entry, null where the preview could not be rendered. */
    public static Path write(List<Entry> entries, List<byte[]> images, int chests) throws IOException {
        LocalDateTime now = LocalDateTime.now();
        Path dir = MeteorClient.FOLDER.toPath().resolve("kitcounter");
        Files.createDirectories(dir);
        Path file = dir.resolve("kits_" + FILE_DATE.format(now) + ".html");

        int total = entries.stream().mapToInt(Entry::count).sum();

        StringBuilder html = new StringBuilder(64 * 1024);
        html.append("""
            <!doctype html>
            <html lang="en">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Kit Counter</title>
            <style>
              :root { --bg: #f4f4f5; --card: #ffffff; --text: #18181b; --muted: #71717a; --line: #e4e4e7; }
              @media (prefers-color-scheme: dark) {
                :root { --bg: #18181b; --card: #27272a; --text: #f4f4f5; --muted: #a1a1aa; --line: #3f3f46; }
              }
              body { margin: 0; padding: 24px 16px; background: var(--bg); color: var(--text);
                     font-family: system-ui, -apple-system, "Segoe UI", sans-serif; }
              main { max-width: 760px; margin: 0 auto; }
              h1 { margin: 0 0 4px; font-size: 24px; }
              .summary { margin: 0 0 20px; color: var(--muted); }
              table { width: 100%; border-collapse: collapse; background: var(--card); border-radius: 8px; overflow: hidden; }
              th, td { padding: 10px 14px; text-align: left; border-bottom: 1px solid var(--line); vertical-align: middle; }
              th { font-size: 13px; text-transform: uppercase; letter-spacing: .04em; color: var(--muted); }
              tr:last-child td { border-bottom: none; }
              td.preview img { display: block; width: 352px; max-width: 100%; height: auto; image-rendering: pixelated; }
              td.qty { font-size: 22px; font-weight: 600; text-align: right; white-space: nowrap; }
              th.qty { text-align: right; }
              .none { color: var(--muted); font-style: italic; }
            </style>
            </head>
            <body>
            <main>
            <h1>Kit Counter</h1>
            """);
        html.append("<p class=\"summary\">").append(TITLE_DATE.format(now)).append(" &middot; ")
            .append(total).append(" kits, ").append(entries.size()).append(" types, ")
            .append(chests).append(" chests scanned</p>\n");
        html.append("<table>\n<thead><tr><th>Preview</th><th>Name</th><th class=\"qty\">Quantity</th></tr></thead>\n<tbody>\n");

        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            byte[] image = images.get(i);

            html.append("<tr><td class=\"preview\">");
            if (image != null) {
                html.append("<img alt=\"Kit ").append(i + 1).append("\" src=\"data:image/png;base64,")
                    .append(Base64.getEncoder().encodeToString(image)).append("\">");
            } else {
                html.append("<span class=\"none\">preview not available</span>");
            }
            html.append("</td><td>");
            if (entry.name() == null) html.append("<span class=\"none\">none</span>");
            else html.append(escape(entry.name()));
            html.append("</td><td class=\"qty\">").append(entry.count()).append("</td></tr>\n");
        }

        html.append("</tbody>\n</table>\n</main>\n</body>\n</html>\n");
        Files.writeString(file, html, StandardCharsets.UTF_8);
        return file;
    }

    private static String escape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
