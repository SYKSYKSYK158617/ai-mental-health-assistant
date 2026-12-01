package com.at.study.aimentalhealthassistant.util;

import org.springframework.ai.transformer.splitter.TextSplitter;

import java.util.ArrayList;
import java.util.List;

/**
 * 自定义文本切分器：
 * 1. 先按段落（双换行）切分
 * 2. 段落仍超过 maxChunkSize 时按句子进一步切分
 * 3. 过滤空内容
 * SiliconFlow 的 BAAI/bge-large-zh-v1.5 模型 max tokens=512，
 * 每个 chunk 控制在 500 字以内避免 400 错误。
 */
public class CustomTextSplitter extends TextSplitter {

    /** 单个 chunk 最大字符数 */
    private static final int MAX_CHUNK_SIZE = 500;

    @Override
    protected List<String> splitText(String text) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return result;
        }

        // 1. 先按段落（双换行）切分
        String[] paragraphs = text.split("\\s*\\R\\s*\\R\\s*");

        for (String para : paragraphs) {
            String trimmed = para.strip();
            if (trimmed.isEmpty()) {
                continue;
            }

            if (trimmed.length() <= MAX_CHUNK_SIZE) {
                // 段落未超限，直接作为一个 chunk
                result.add(trimmed);
            } else {
                // 2. 段落超限，按句子进一步切分
                result.addAll(splitLongParagraph(trimmed));
            }
        }

        return result;
    }

    /**
     * 对超长段落按句号/问号/感叹号切分，再按 maxChunkSize 合并
     */
    private List<String> splitLongParagraph(String paragraph) {
        List<String> result = new ArrayList<>();
        // 按中文/英文句号、问号、感叹号切分
        String[] sentences = paragraph.split("(?<=[。！？!?\\.\\.\\.])");

        StringBuilder current = new StringBuilder();
        for (String sentence : sentences) {
            String trimmed = sentence.strip();
            if (trimmed.isEmpty()) {
                continue;
            }

            // 单句就超限，硬切
            if (trimmed.length() > MAX_CHUNK_SIZE) {
                // 先把已积累的内容输出
                if (current.length() > 0) {
                    result.add(current.toString());
                    current.setLength(0);
                }
                // 硬切成 maxChunkSize 大小的块
                for (int i = 0; i < trimmed.length(); i += MAX_CHUNK_SIZE) {
                    int end = Math.min(i + MAX_CHUNK_SIZE, trimmed.length());
                    result.add(trimmed.substring(i, end));
                }
            } else if (current.length() + trimmed.length() > MAX_CHUNK_SIZE) {
                // 加上这句就超限，先输出已有内容，再开始新块
                result.add(current.toString());
                current.setLength(0);
                current.append(trimmed);
            } else {
                current.append(trimmed);
            }
        }
        if (current.length() > 0) {
            result.add(current.toString());
        }

        return result;
    }
}
