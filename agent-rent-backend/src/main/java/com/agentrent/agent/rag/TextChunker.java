package com.agentrent.agent.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * 知识库文本分段切片工具（段落感知 + 重叠窗口）
 */
public final class TextChunker {

    private static final int DEFAULT_MAX_CHARS = 500;
    private static final int DEFAULT_OVERLAP_CHARS = 80;

    private TextChunker() {
    }

    public static List<String> split(String rawText) {
        return split(rawText, DEFAULT_MAX_CHARS, DEFAULT_OVERLAP_CHARS);
    }

    public static List<String> split(String rawText, int maxChars, int overlapChars) {
        List<String> chunks = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) {
            return chunks;
        }
        String normalized = rawText.replace("\r\n", "\n").replace("\r", "\n").trim();
        String[] paragraphs = normalized.split("\\n{2,}");

        StringBuilder current = new StringBuilder();
        for (String paragraph : paragraphs) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > maxChars) {
                if (!current.isEmpty()) {
                    chunks.add(current.toString().trim());
                    current.setLength(0);
                }
                int start = 0;
                while (start < trimmed.length()) {
                    int end = Math.min(trimmed.length(), start + maxChars);
                    chunks.add(trimmed.substring(start, end).trim());
                    if (end == trimmed.length()) {
                        break;
                    }
                    start = Math.max(start + 1, end - overlapChars);
                }
                continue;
            }

            if (current.length() + trimmed.length() + 2 > maxChars && !current.isEmpty()) {
                String finished = current.toString().trim();
                chunks.add(finished);
                current.setLength(0);
                if (overlapChars > 0 && finished.length() > overlapChars) {
                    current.append(finished.substring(finished.length() - overlapChars)).append("\n\n");
                }
            }
            if (!current.isEmpty()) {
                current.append("\n\n");
            }
            current.append(trimmed);
        }

        if (!current.isEmpty()) {
            chunks.add(current.toString().trim());
        }
        return chunks;
    }
}
